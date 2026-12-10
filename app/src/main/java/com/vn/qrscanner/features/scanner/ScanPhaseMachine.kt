package com.vn.qrscanner.features.scanner

/**
 * Camera scanning goes through these phases:
 * - [WAITING_FOR_STABLE]: nothing is decoded until the phone is held still.
 * - [SCANNING]: frames are decoded one at a time, at most [ScanPhaseMachine.DECODE_INTERVAL_MS] apart.
 * - [COLLECTING]: a frame held a valid code; for a short window the next frames are only stored.
 *   Moving the phone cancels and starts over.
 * - [PROCESSING]: the stored frames are being decoded and the result published.
 */
enum class ScanPhase { WAITING_FOR_STABLE, SCANNING, COLLECTING, PROCESSING }

/** What to do with a camera frame. [session] lets late work from an abandoned attempt be ignored. */
sealed interface FrameAction {
    object Skip : FrameAction
    data class Decode(val session: Int) : FrameAction
    data class Store(val session: Int) : FrameAction
}

/**
 * The decisions of camera scanning, without threads, time sources or decoding: which phase we
 * are in, whether a frame arriving now is decoded, stored or skipped, when an attempt starts
 * over, and pause/resume. Time is passed in; [F] is whatever a stored frame is.
 *
 * Not thread-safe: [ScanViewModel] calls it with its lock held. [onStartOver] runs (in the same
 * call) whenever an attempt is dropped, so the caller can cancel that attempt's work. [log] gets
 * phase changes and [frameLog] one line per frame; both are null when logging is off, so no text
 * is built.
 */
class ScanPhaseMachine<F>(
    private val stability: MotionStabilityDetector = MotionStabilityDetector(),
    private val onStartOver: () -> Unit = {},
    private val log: ((String) -> Unit)? = null,
    private val frameLog: ((String) -> Unit)? = null
) {
    var phase = ScanPhase.WAITING_FOR_STABLE
        private set

    /** Bumped whenever scanning starts over, so work from an abandoned attempt is ignored. */
    var session = 0
        private set

    var isPaused = false
        private set

    /** A gallery picture is being loaded or decoded: camera scanning must not restart meanwhile. */
    var isPictureInProgress = false
        private set

    private val storedFrames = ArrayList<F>()
    private var lastDecodeTime = Long.MIN_VALUE / 2
    private var lastStoreTime = Long.MIN_VALUE / 2

    /** Without an accelerometer there is nothing to wait for: the camera counts as stable. */
    private var hasMotionSensor = true

    /** When the accelerometer listener was registered, to notice a silent sensor. */
    private var sensorListeningSince = 0L

    val storedFrameCount: Int get() = storedFrames.size

    fun onAccelerometerSample(x: Float, y: Float, z: Float, timeMs: Long) = stability.update(x, y, z, timeMs)

    /** See [ScanViewModel.setMotionSensorAvailable]. */
    fun setMotionSensorAvailable(available: Boolean, nowMs: Long) {
        hasMotionSensor = available
        sensorListeningSince = nowMs
    }

    /** No sensor, a silent one, or a phone held still long enough. */
    fun isStable(now: Long): Boolean =
        !hasMotionSensor || stability.isSilent(now, sensorListeningSince) || stability.isStable(now)

    /**
     * Decides what to do with a frame that arrived at [now]; [isDecodeRunning] tells whether the
     * previous decode is still busy (it is not cancelled: one nearly done should not be thrown away).
     */
    fun nextAction(now: Long, isDecodeRunning: Boolean): FrameAction {
        if (isPaused) return FrameAction.Skip
        val isStable = isStable(now)
        val phaseBefore = phase
        val action = when (phase) {
            ScanPhase.WAITING_FOR_STABLE -> if (isStable) {
                phase = ScanPhase.SCANNING
                log?.invoke("Phone stable (still ${stability.stillForMs(now)}ms): start decoding")
                decodeIfDue(now, isDecodeRunning)
            } else {
                FrameAction.Skip
            }
            ScanPhase.SCANNING -> if (isStable) {
                decodeIfDue(now, isDecodeRunning)
            } else {
                startOver { "phone moved while scanning (change ${ScanLog.f(stability.smoothedChange)})" }
                FrameAction.Skip
            }
            ScanPhase.COLLECTING -> when {
                !isStable -> {
                    startOver { "phone moved while collecting (change ${ScanLog.f(stability.smoothedChange)})" }
                    FrameAction.Skip
                }
                now - lastStoreTime < STORE_INTERVAL_MS || storedFrames.size >= MAX_STORED_FRAMES -> FrameAction.Skip
                else -> FrameAction.Store(session)
            }
            ScanPhase.PROCESSING -> FrameAction.Skip
        }
        frameLog?.invoke(
            "$phaseBefore change=${ScanLog.f(stability.lastChange)} " +
                "smoothed=${ScanLog.f(stability.smoothedChange)} " +
                "still=${stability.stillForMs(now)}ms -> ${action.javaClass.simpleName}"
        )
        return action
    }

    private fun decodeIfDue(now: Long, isDecodeRunning: Boolean): FrameAction =
        if (isDecodeRunning || now - lastDecodeTime < DECODE_INTERVAL_MS) {
            FrameAction.Skip
        } else {
            FrameAction.Decode(session)
        }

    /** A frame picked by [nextAction] passed the blur check at [now] and is being used. */
    fun onFrameUsed(action: FrameAction, now: Long) {
        when (action) {
            is FrameAction.Decode -> lastDecodeTime = now
            is FrameAction.Store -> lastStoreTime = now
            FrameAction.Skip -> Unit
        }
    }

    /** Whether work started in [session] is still wanted while [phase] is current. */
    fun isCurrent(session: Int, phase: ScanPhase): Boolean = session == this.session && phase == this.phase

    /** Keeps [frame] for the collect window if [session] is still collecting. */
    fun store(session: Int, frame: F): Boolean {
        if (!isCurrent(session, ScanPhase.COLLECTING)) return false
        storedFrames.add(frame)
        log?.invoke("Stored frame ${storedFrames.size}/$MAX_STORED_FRAMES")
        return true
    }

    /**
     * A decode from [decodeSession] found a valid code: start the collect window, unless scanning
     * started over or was paused meanwhile. Returns whether it started.
     */
    fun startCollecting(decodeSession: Int): Boolean {
        if (!isCurrent(decodeSession, ScanPhase.SCANNING) || isPaused) return false
        phase = ScanPhase.COLLECTING
        storedFrames.clear()
        lastStoreTime = Long.MIN_VALUE / 2
        return true
    }

    /** The collect window of [collectSession] is over: returns its frames, or null if abandoned. */
    fun startProcessing(collectSession: Int): List<F>? {
        if (!isCurrent(collectSession, ScanPhase.COLLECTING)) return null
        phase = ScanPhase.PROCESSING
        return storedFrames.toList().also { storedFrames.clear() }
    }

    /** A result was published: no more camera scanning until [resume]. */
    fun onResultPublished() {
        isPaused = true
    }

    /**
     * Drops everything from the current attempt and waits for the phone to settle again.
     * [reason] is only logged. Calls [onStartOver] so the caller cancels the attempt's jobs.
     */
    fun startOver(reason: () -> String) {
        if (phase != ScanPhase.WAITING_FOR_STABLE) log?.invoke("Start over from $phase: ${reason()}")
        session++
        phase = ScanPhase.WAITING_FOR_STABLE
        storedFrames.clear()
        stability.reset()
        onStartOver()
    }

    fun pause() {
        isPaused = true
        startOver { "scanning paused" }
    }

    /** Starts afresh; returns false (and does nothing) while a gallery picture is in progress. */
    fun resume(): Boolean {
        if (isPictureInProgress) return false
        isPaused = false
        startOver { "scanning resumed" }
        return true
    }

    fun onPictureSelected() {
        isPictureInProgress = true
        isPaused = true
        startOver { "picture selected" }
    }

    fun onPictureDone() {
        isPictureInProgress = false
    }

    companion object {
        /** At most 20 frames per second are decoded. */
        const val DECODE_INTERVAL_MS = 50L

        /** After a code is found, frames are stored for this long. */
        const val COLLECT_WINDOW_MS = 100L

        /** Frames are stored about as fast as the camera delivers them (30 fps). */
        const val STORE_INTERVAL_MS = 30L

        /** One collect window at [STORE_INTERVAL_MS] needs no more; caps memory on big frames. */
        const val MAX_STORED_FRAMES = (COLLECT_WINDOW_MS / STORE_INTERVAL_MS).toInt() + 1
    }
}
