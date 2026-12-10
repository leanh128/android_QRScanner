package com.vn.qrscanner.features.scanner

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.Result
import com.vn.qrscanner.utils.ScannerBitmapUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import me.dm7.barcodescanner.core.CameraFrame

sealed class ScanResultState {
    /** Cleaned, de-duplicated codes, in the order they were first seen. Never empty. */
    data class Success(val items: List<ScannedItem>) : ScanResultState()
    object GalleryError : ScanResultState()
}

/**
 * Runs camera and gallery scanning: the phase decisions are in [ScanPhaseMachine]; this class
 * adds threads, decoding and publishing. In the scanning and collecting phases a frame is only
 * used if the scan area in it is at least [MIN_SHARPNESS] sharp; blurry frames are ignored.
 *
 * [decoder], [clock] (elapsedRealtime milliseconds) and [dispatcher] (decoding and the collect
 * window) are replaceable so tests can feed generated frames with a fake clock and virtual time.
 */
class ScanViewModel(
    private val decoder: CodeDecoder = MlKitCodeDecoder,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _scanResult = MutableStateFlow<ScanResultState?>(null)
    val scanResult: StateFlow<ScanResultState?> = _scanResult

    private class StoredFrame(val data: ByteArray, val width: Int, val height: Int, val framingRect: Rect?)

    // Frames arrive on the camera thread, pause/resume on the main thread, and decode results on
    // background coroutines: every field below is only touched while holding this lock.
    private val lock = Any()
    private val machine = ScanPhaseMachine<StoredFrame>(
        onStartOver = ::dropAttempt,
        log = if (ScanLog.enabled) { message -> Log.d(ScanLog.TAG, message) } else null,
        frameLog = if (ScanLog.enabled) { message -> Log.v(ScanLog.FRAME_TAG, message) } else null
    )
    private val collector = ScanCollector()
    private var decodeJob: Job? = null
    private var collectJob: Job? = null

    /** Called with every accelerometer sample (any thread); [timeMs] is on the elapsedRealtime clock. */
    fun onAccelerometerSample(x: Float, y: Float, z: Float, timeMs: Long) {
        synchronized(lock) { machine.onAccelerometerSample(x, y, z, timeMs) }
    }

    /**
     * Tells whether the device has an accelerometer to judge stability with; call when its
     * listener is registered at [nowMs] (elapsedRealtime). A sensor that then delivers nothing
     * is treated like no sensor (see [MotionStabilityDetector.isSilent]).
     */
    fun setMotionSensorAvailable(available: Boolean, nowMs: Long = clock()) {
        synchronized(lock) { machine.setMotionSensorAvailable(available, nowMs) }
    }

    /** Called on the camera thread for every frame; [frame] is only valid during this call. */
    fun onCameraFrame(frame: CameraFrame, framingRect: Rect?) {
        if (synchronized(lock) { machine.isPaused || machine.phase == ScanPhase.PROCESSING }) return

        val now = clock()
        val action = synchronized(lock) { machine.nextAction(now, decodeJob?.isActive == true) }
        if (action == FrameAction.Skip) return

        // Cheap compared to the copy below, and a blurry frame is not worth decoding.
        val sharpnessStart = System.nanoTime()
        val sharpness = frame.sharpness(framingRect)
        if (sharpness < MIN_SHARPNESS) {
            ScanLog.frame { "Blurry frame ignored: sharpness=${ScanLog.f(sharpness)} (${ScanLog.ms(sharpnessStart)})" }
            return
        }
        ScanLog.frame { "Sharp frame: sharpness=${ScanLog.f(sharpness)} (${ScanLog.ms(sharpnessStart)})" }
        synchronized(lock) { machine.onFrameUsed(action, now) }

        // The full copy is the expensive part: only frames we actually use pay for it.
        val copyStart = System.nanoTime()
        val data = try {
            frame.toNv21()
        } catch (e: Exception) {
            Log.w(ScanLog.TAG, "Failed to read camera frame", e)
            synchronized(lock) {
                if (machine.phase == ScanPhase.COLLECTING) machine.startOver { "frame read failed" }
            }
            return
        }
        ScanLog.d { "Frame ${frame.width}x${frame.height} copied in ${ScanLog.ms(copyStart)} for $action" }
        val stored = StoredFrame(data, frame.width, frame.height, framingRect)
        synchronized(lock) {
            when (action) {
                is FrameAction.Decode ->
                    if (action.session == machine.session) decodeJob = launchDecode(stored, action.session)
                is FrameAction.Store -> machine.store(action.session, stored)
                FrameAction.Skip -> Unit
            }
        }
    }

    private fun launchDecode(frame: StoredFrame, decodeSession: Int): Job =
        viewModelScope.launch(dispatcher) {
            val items = decodeRaw(frame, "Scan decode") { true }
            // Only a frame with a usable code opens a collect window.
            if (ScanCleaner.removeInvalid(items).isEmpty()) return@launch
            synchronized(lock) {
                if (!machine.startCollecting(decodeSession)) {
                    ScanLog.d { "Dropped scan decode result: scanning started over meanwhile" }
                    return@launch
                }
                collector.clear()
                items.forEach(collector::add)
                ScanLog.d { "Found ${items.size} code(s): collecting frames for ${ScanPhaseMachine.COLLECT_WINDOW_MS}ms" }
                collectJob = viewModelScope.launch(dispatcher) {
                    delay(ScanPhaseMachine.COLLECT_WINDOW_MS)
                    processStoredFrames(decodeSession)
                }
            }
        }

    private suspend fun processStoredFrames(collectSession: Int) {
        val frames = synchronized(lock) { machine.startProcessing(collectSession) } ?: return
        ScanLog.d { "Collect window over: decoding ${frames.size} stored frame(s)" }
        val processStart = System.nanoTime()

        // Frames are decoded in parallel. A late add after a cancel is harmless: the collector is
        // cleared when the next collect window starts.
        coroutineScope {
            frames.map { frame ->
                async {
                    // Only build a preview when it is a new code or clearer than the one we hold.
                    decodeRaw(frame, "Stored frame decode") { result ->
                        collector.wouldImprove(
                            result.text,
                            ScannerBitmapUtils.previewArea(frame.width, frame.height, result)
                        )
                    }.forEach(collector::add)
                }
            }.awaitAll()
        }

        synchronized(lock) {
            if (collectSession != machine.session) return
            collectJob = null
            val items = collector.drain()
            ScanLog.d {
                "Processed ${frames.size} frame(s) in ${ScanLog.ms(processStart)}: " +
                    "${items.size} code(s) ${items.map { describe(it.text, it.format) }}"
            }
            if (items.isEmpty()) {
                machine.startOver { "no valid code after cleaning" }
            } else {
                machine.onResultPublished()
                _scanResult.value = ScanResultState.Success(items)
            }
        }
    }

    /**
     * Decodes [frame] and returns everything it read, raw: text, format and location of each code,
     * valid or not. Only valid ones get a preview, and only if [wantsPreview] accepts them.
     */
    private suspend fun decodeRaw(
        frame: StoredFrame,
        label: String,
        wantsPreview: (Result) -> Boolean
    ): List<ScannedItem> {
        val decodeStart = System.nanoTime()
        val results = try {
            decoder.decodeFrame(frame.data, frame.width, frame.height, frame.framingRect)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(ScanLog.TAG, "$label failed", e)
            emptyList()
        }
        ScanLog.d {
            "$label in ${ScanLog.ms(decodeStart)}: ${results.size} found " +
                results.map { describe(it.text, it.barcodeFormat) }
        }
        return results.map { result ->
            val text = result.text?.trim()
            val isValid = text != null && ScanCleaner.isValid(text, result.barcodeFormat)
            val preview = if (isValid && wantsPreview(result)) {
                ScannerBitmapUtils.cropResultPreview(frame.data, frame.width, frame.height, result)
            } else {
                null
            }
            ScannedItem(result.text, preview, result.barcodeFormat, ScannerBitmapUtils.resultBounds(result))
        }
    }

    /** Called by [ScanPhaseMachine] (lock held) when an attempt is dropped: stop its work. */
    private fun dropAttempt() {
        decodeJob?.cancel()
        decodeJob = null
        collectJob?.cancel()
        collectJob = null
        collector.clear()
    }

    /**
     * A picture was chosen in the gallery and is being loaded and decoded. Camera scanning stays
     * paused (even if the screen resumes meanwhile) until [decodeBitmap] publishes its outcome
     * or [onPictureFailed] is called, so the camera cannot race the picture to the result.
     */
    fun onPictureSelected() {
        synchronized(lock) { machine.onPictureSelected() }
    }

    /** The chosen picture could not be loaded: back to the camera. */
    fun onPictureFailed() {
        synchronized(lock) { machine.onPictureDone() }
        resumeScanning()
    }

    fun decodeBitmap(bitmap: Bitmap) {
        onPictureSelected()
        viewModelScope.launch(dispatcher) {
            val results = try {
                decoder.decodePicture(bitmap)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            val items = ScanCleaner.clean(
                results.map { result ->
                    ScannedItem(result.text, ScannerBitmapUtils.cropBitmap(bitmap, result), result.barcodeFormat)
                }
            )
            synchronized(lock) { machine.onPictureDone() }
            _scanResult.value = if (items.isEmpty()) ScanResultState.GalleryError else ScanResultState.Success(items)
        }
    }

    fun pauseScanning() {
        synchronized(lock) { machine.pause() }
    }

    /**
     * Starts camera scanning afresh: the phone has to settle before anything is decoded. Does
     * nothing while a gallery picture is still being handled ([onPictureSelected]).
     */
    fun resumeScanning() {
        synchronized(lock) { machine.resume() }
    }

    private fun describe(text: String?, format: BarcodeFormat?): String =
        "$format:" + (text?.let { if (it.length > 40) it.take(40) + "…" else it } ?: "null")

    fun resetResult() {
        _scanResult.value = null
    }

    companion object {
        /**
         * Smallest [CameraFrame.sharpness] of the scan area for a frame to be used. A code held
         * in focus scores in the hundreds or more and a clearly blurry view scores a few tens, so
         * this lets through slightly soft frames that a code can still be read from. Not tuned on
         * devices: watch the `QrScanFrame` log and adjust.
         */
        const val MIN_SHARPNESS = 50f
    }
}
