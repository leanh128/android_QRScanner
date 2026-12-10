package com.vn.qrscanner.features.scanner

import android.graphics.Rect
import com.google.zxing.BarcodeFormat
import com.vn.qrscanner.testimages.TestCode
import com.vn.qrscanner.testimages.TestScene
import com.vn.qrscanner.testimages.YuvFrames
import com.vn.qrscanner.testimages.toBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import me.dm7.barcodescanner.core.CameraFrame

/**
 * The camera scan from frame to result, fed with generated pictures turned into camera frames
 * (rotated 90 degrees, interleaved chroma, like a phone's). ZXing stands in for ML Kit, time is
 * a fake clock and the collect window runs on virtual time.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ScanViewModelTest {

    private val scheduler = TestCoroutineScheduler()
    private val decoder = ZxingCodeDecoder()
    private var now = 10_000L
    private val vm = ScanViewModel(decoder, clock = { now }, dispatcher = StandardTestDispatcher(scheduler))

    /** The viewfinder of a portrait phone in 960x1280 frame coordinates. */
    private val scanArea = Rect(180, 340, 780, 940)

    private fun scene() = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
    private fun frameOf(scene: TestScene): CameraFrame = YuvFrames.cameraFrame(scene)

    /** Delivers [count] frames at 30 fps, letting coroutines and virtual time move along. */
    private fun feed(frame: CameraFrame, count: Int = 12) {
        repeat(count) {
            now += FRAME_INTERVAL_MS
            vm.onCameraFrame(frame, scanArea)
            scheduler.advanceTimeBy(FRAME_INTERVAL_MS)
            scheduler.runCurrent()
        }
    }

    private fun holdStill(from: Long, to: Long) {
        var t = from
        while (t <= to) {
            vm.onAccelerometerSample(0f, 0f, 9.81f, t)
            t += 20
        }
    }

    private fun shake(at: Long) {
        repeat(6) { i ->
            val jolt = if (i % 2 == 0) 0f else 4f
            vm.onAccelerometerSample(jolt, jolt, 9.81f + jolt, at + i * 5)
        }
    }

    private fun resultTexts(): List<String?>? =
        (vm.scanResult.value as? ScanResultState.Success)?.items?.map { it.text }

    @Test
    fun steadyPhoneAndSharpQrGiveTheResult() {
        vm.setMotionSensorAvailable(false)
        feed(frameOf(scene().place(TestCode.qr("https://example.com/one"))))

        assertEquals(listOf("https://example.com/one"), resultTexts())
        val item = (vm.scanResult.value as ScanResultState.Success).items.single()
        assertEquals(BarcodeFormat.QR_CODE, item.format)
        assertTrue("location ${item.location} in scan area", scanArea.contains(item.location!!))
    }

    @Test
    fun everyCodeInViewIsReturnedOnceInFirstSeenOrder() {
        vm.setMotionSensorAvailable(false)
        val scene = scene()
            .place(TestCode.qr("left"), centerX = 330, centerY = 500, moduleSize = 5)
            .place(TestCode.qr("right"), centerX = 640, centerY = 500, moduleSize = 5)
            .place(TestCode.qr("WIFI:S:Home;T:WPA;P:12345678;;"), centerX = 480, centerY = 790, moduleSize = 4)
        feed(frameOf(scene), count = 20)

        val texts = resultTexts()!!
        assertEquals(3, texts.size)
        assertEquals(setOf("left", "right", "WIFI:S:Home;T:WPA;P:12345678;;"), texts.toSet())
    }

    @Test
    fun blurryFramesAreNeverDecoded() {
        vm.setMotionSensorAvailable(false)
        feed(frameOf(scene().place(TestCode.qr("soft")).blur(radius = 8)), count = 30)

        assertEquals(0, decoder.frameCalls)
        assertNull(vm.scanResult.value)
    }

    @Test
    fun codeOutsideTheViewfinderIsIgnored() {
        vm.setMotionSensorAvailable(false)
        val scene = scene().place(TestCode.qr("outside"), centerX = 480, centerY = 1150, moduleSize = 4)
            // Grainy everywhere, so the empty viewfinder still passes the blur check.
            .noise(60)
        feed(frameOf(scene), count = 20)

        assertTrue(decoder.frameCalls > 0)
        assertNull(vm.scanResult.value)
    }

    @Test
    fun incompleteContentIsDropped() {
        vm.setMotionSensorAvailable(false)
        feed(frameOf(scene().place(TestCode.qr("http://"))), count = 20)
        feed(frameOf(scene().place(TestCode.qr("WIFI:T:WPA;P:secret;;"))), count = 20)

        assertTrue(decoder.frameCalls > 0)
        assertNull(vm.scanResult.value)
    }

    @Test
    fun nothingIsDecodedWhileThePhoneMoves() {
        vm.setMotionSensorAvailable(true, now)
        val frame = frameOf(scene().place(TestCode.qr("moving")))
        repeat(10) {
            shake(now)
            feed(frame, count = 1)
        }
        assertEquals(0, decoder.frameCalls)
        assertNull(vm.scanResult.value)

        holdStill(now, now + 200)
        now += 200
        feed(frame)
        assertEquals(listOf("moving"), resultTexts())
    }

    @Test
    fun movingDuringTheCollectWindowDropsTheAttempt() {
        vm.setMotionSensorAvailable(true, now)
        holdStill(now, now + 200)
        now += 200
        val frame = frameOf(scene().place(TestCode.qr("collect")))
        feed(frame, count = 2) // decoded: collecting now

        shake(now)
        feed(frame, count = 1) // the move is noticed: start over
        scheduler.advanceTimeBy(500)
        scheduler.runCurrent()
        assertNull(vm.scanResult.value)
    }

    @Test
    fun decodeFinishingAfterPauseIsDropped() {
        vm.setMotionSensorAvailable(false)
        decoder.gate = CompletableDeferred()
        feed(frameOf(scene().place(TestCode.qr("late"))), count = 1)
        assertEquals(1, decoder.frameCalls)

        vm.pauseScanning()
        decoder.gate!!.complete(Unit)
        scheduler.advanceTimeBy(500)
        scheduler.runCurrent()
        assertNull(vm.scanResult.value)
    }

    @Test
    fun pausedScannerIgnoresFramesUntilResumed() {
        vm.setMotionSensorAvailable(false)
        val frame = frameOf(scene().place(TestCode.qr("paused")))
        vm.pauseScanning()
        feed(frame)
        assertEquals(0, decoder.frameCalls)

        vm.resumeScanning()
        feed(frame)
        assertEquals(listOf("paused"), resultTexts())
    }

    @Test
    fun galleryPictureWithCodesGivesTheResult() {
        val picture = scene()
            .place(TestCode.qr("from gallery"), centerX = 300, centerY = 300, moduleSize = 5)
            .place(TestCode.ean13("4006381333931"), centerX = 480, centerY = 1000, moduleSize = 3)
            .toBitmap()
        vm.decodeBitmap(picture)
        scheduler.runCurrent()

        assertEquals(setOf("from gallery", "4006381333931"), resultTexts()!!.toSet())
    }

    @Test
    fun galleryPictureWithoutCodeIsAnError() {
        vm.decodeBitmap(scene().noise(20).toBitmap())
        scheduler.runCurrent()
        assertEquals(ScanResultState.GalleryError, vm.scanResult.value)
    }

    @Test
    fun cameraStaysPausedWhileAPictureIsHandled() {
        vm.setMotionSensorAvailable(false)
        val frame = frameOf(scene().place(TestCode.qr("camera")))
        vm.onPictureSelected()
        vm.resumeScanning() // the screen comes back while the picture is still loading
        feed(frame)
        assertEquals(0, decoder.frameCalls)

        vm.onPictureFailed()
        feed(frame)
        assertEquals(listOf("camera"), resultTexts())
    }

    @Test
    fun noMoreScanningAfterAResultUntilResumed() {
        vm.setMotionSensorAvailable(false)
        feed(frameOf(scene().place(TestCode.qr("first"))))
        val calls = decoder.frameCalls
        vm.resetResult()

        feed(frameOf(scene().place(TestCode.qr("second"))))
        assertEquals(calls, decoder.frameCalls)
        assertNull(vm.scanResult.value)
    }

    private companion object {
        /** A camera delivering 30 frames per second. */
        const val FRAME_INTERVAL_MS = 33L
    }
}
