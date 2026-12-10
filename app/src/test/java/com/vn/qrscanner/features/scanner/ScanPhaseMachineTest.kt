package com.vn.qrscanner.features.scanner

import com.vn.qrscanner.features.scanner.ScanPhaseMachine.Companion.DECODE_INTERVAL_MS
import com.vn.qrscanner.features.scanner.ScanPhaseMachine.Companion.MAX_STORED_FRAMES
import com.vn.qrscanner.features.scanner.ScanPhaseMachine.Companion.STORE_INTERVAL_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanPhaseMachineTest {

    private var startOvers = 0
    private val machine = ScanPhaseMachine<String>(onStartOver = { startOvers++ })

    private fun stillSamples(from: Long, to: Long) {
        var t = from
        while (t <= to) {
            machine.onAccelerometerSample(0f, 0f, 9.81f, t)
            t += SAMPLE_INTERVAL_MS
        }
    }

    private fun shake(from: Long) {
        repeat(6) { i ->
            val jolt = if (i % 2 == 0) 0f else 4f
            machine.onAccelerometerSample(jolt, jolt, 9.81f + jolt, from + i * SAMPLE_INTERVAL_MS)
        }
    }

    private fun withoutSensor() = machine.setMotionSensorAvailable(false, 0)

    /** Decodes a frame at [now] and reports a valid code: the machine is collecting afterwards. */
    private fun collectAt(now: Long): Int {
        val action = machine.nextAction(now, isDecodeRunning = false) as FrameAction.Decode
        machine.onFrameUsed(action, now)
        assertTrue(machine.startCollecting(action.session))
        return action.session
    }

    @Test
    fun waitsUntilThePhoneIsStill() {
        machine.setMotionSensorAvailable(true, 0)
        stillSamples(0, 40)
        assertEquals(FrameAction.Skip, machine.nextAction(40, false))
        assertEquals(ScanPhase.WAITING_FOR_STABLE, machine.phase)

        stillSamples(60, 140)
        assertEquals(FrameAction.Decode(machine.session), machine.nextAction(140, false))
        assertEquals(ScanPhase.SCANNING, machine.phase)
    }

    @Test
    fun withoutSensorEveryFrameCountsAsStable() {
        withoutSensor()
        assertTrue(machine.nextAction(1_000, false) is FrameAction.Decode)
    }

    @Test
    fun silentSensorCountsAsStableAfterTimeout() {
        machine.setMotionSensorAvailable(true, 0)
        assertEquals(FrameAction.Skip, machine.nextAction(500, false))
        assertTrue(machine.nextAction(MotionStabilityDetector.SILENT_TIMEOUT_MS, false) is FrameAction.Decode)
    }

    @Test
    fun decodesAtMostOncePerInterval() {
        withoutSensor()
        val first = machine.nextAction(1_000, false)
        machine.onFrameUsed(first, 1_000)
        assertEquals(FrameAction.Skip, machine.nextAction(1_000 + DECODE_INTERVAL_MS - 1, false))
        assertTrue(machine.nextAction(1_000 + DECODE_INTERVAL_MS, false) is FrameAction.Decode)
    }

    @Test
    fun busyDecoderSkipsFrames() {
        withoutSensor()
        assertEquals(FrameAction.Skip, machine.nextAction(1_000, isDecodeRunning = true))
    }

    @Test
    fun unusedFrameDoesNotDelayTheNextDecode() {
        // A frame picked for decoding but thrown away as blurry must not hold the next one back.
        withoutSensor()
        assertTrue(machine.nextAction(1_000, false) is FrameAction.Decode)
        assertTrue(machine.nextAction(1_010, false) is FrameAction.Decode)
    }

    @Test
    fun collectingStoresFramesAtIntervalUpToTheCap() {
        withoutSensor()
        val session = collectAt(1_000)
        assertEquals(ScanPhase.COLLECTING, machine.phase)

        var now = 1_001L
        var stored = 0
        while (now < 2_000) {
            val action = machine.nextAction(now, false)
            if (action is FrameAction.Store) {
                machine.onFrameUsed(action, now)
                assertTrue(machine.store(session, "frame $stored"))
                stored++
                assertEquals(FrameAction.Skip, machine.nextAction(now + STORE_INTERVAL_MS - 1, false))
            }
            now += STORE_INTERVAL_MS
        }
        assertEquals(MAX_STORED_FRAMES, stored)
        assertEquals(MAX_STORED_FRAMES, machine.storedFrameCount)
    }

    @Test
    fun movingWhileCollectingStartsOver() {
        machine.setMotionSensorAvailable(true, 0)
        stillSamples(0, 200)
        val session = collectAt(200)
        machine.store(session, "frame")

        shake(220)
        assertEquals(FrameAction.Skip, machine.nextAction(340, false))
        assertEquals(ScanPhase.WAITING_FOR_STABLE, machine.phase)
        assertEquals(session + 1, machine.session)
        assertEquals(0, machine.storedFrameCount)
        assertEquals(1, startOvers)
    }

    @Test
    fun movingWhileScanningStartsOver() {
        machine.setMotionSensorAvailable(true, 0)
        stillSamples(0, 200)
        assertTrue(machine.nextAction(200, false) is FrameAction.Decode)
        shake(220)
        assertEquals(FrameAction.Skip, machine.nextAction(340, false))
        assertEquals(ScanPhase.WAITING_FOR_STABLE, machine.phase)
    }

    @Test
    fun afterStartingOverThePhoneMustSettleAgain() {
        machine.setMotionSensorAvailable(true, 0)
        stillSamples(0, 200)
        assertTrue(machine.nextAction(200, false) is FrameAction.Decode)
        machine.startOver { "test" }
        assertEquals(FrameAction.Skip, machine.nextAction(220, false))
        stillSamples(240, 400)
        assertTrue(machine.nextAction(400, false) is FrameAction.Decode)
    }

    @Test
    fun workFromAnAbandonedSessionIsRefused() {
        withoutSensor()
        val old = (machine.nextAction(1_000, false) as FrameAction.Decode).session
        machine.pause()
        machine.resume()
        assertFalse(machine.startCollecting(old))
        assertFalse(machine.store(old, "late"))
        assertNull(machine.startProcessing(old))
    }

    @Test
    fun processingHandsOverTheStoredFramesOnce() {
        withoutSensor()
        val session = collectAt(1_000)
        machine.store(session, "a")
        machine.onFrameUsed(FrameAction.Store(session), 1_001)
        machine.store(session, "b")

        assertEquals(listOf("a", "b"), machine.startProcessing(session))
        assertEquals(ScanPhase.PROCESSING, machine.phase)
        assertEquals(FrameAction.Skip, machine.nextAction(1_100, false))
        assertNull(machine.startProcessing(session))
    }

    @Test
    fun pausedSkipsEverythingUntilResumed() {
        withoutSensor()
        machine.pause()
        assertEquals(FrameAction.Skip, machine.nextAction(1_000, false))
        assertTrue(machine.resume())
        assertTrue(machine.nextAction(1_100, false) is FrameAction.Decode)
    }

    @Test
    fun publishedResultPausesScanning() {
        withoutSensor()
        machine.onResultPublished()
        assertEquals(FrameAction.Skip, machine.nextAction(1_000, false))
    }

    @Test
    fun pictureInProgressBlocksResume() {
        withoutSensor()
        machine.onPictureSelected()
        assertFalse(machine.resume())
        assertTrue(machine.isPaused)
        assertEquals(FrameAction.Skip, machine.nextAction(1_000, false))

        machine.onPictureDone()
        assertTrue(machine.resume())
        assertTrue(machine.nextAction(1_100, false) is FrameAction.Decode)
    }

    private companion object {
        /** SENSOR_DELAY_GAME delivers a sample about every 20 ms. */
        const val SAMPLE_INTERVAL_MS = 20L
    }
}
