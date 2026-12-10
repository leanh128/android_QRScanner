package com.vn.qrscanner.features.scanner

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vn.qrscanner.features.scanner.ScanTestSupport.waitUntil
import com.vn.qrscanner.features.scanner.ScanTestSupport.whileFeeding
import com.vn.qrscanner.testimages.TestCode
import com.vn.qrscanner.testimages.TestScene
import com.vn.qrscanner.testimages.YuvFrames
import com.vn.qrscanner.testimages.toBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The scan pipeline as the app runs it (real ML Kit, real clock, background decoding) fed with
 * generated camera frames instead of a camera.
 */
@RunWith(AndroidJUnit4::class)
class ScanPipelineTest {

    private val scanArea = Rect(180, 340, 780, 940)

    private fun scene() = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)

    private fun scanner() = ScanViewModel().apply { setMotionSensorAvailable(false) }

    private fun ScanViewModel.texts(): List<String?>? =
        (scanResult.value as? ScanResultState.Success)?.items?.map { it.text }

    @Test
    fun sharpQrFramesGiveTheResult() {
        val vm = scanner()
        val frame = YuvFrames.cameraFrame(scene().place(TestCode.qr("https://example.com/pipeline")))
        whileFeeding(frame, { vm.onCameraFrame(it, scanArea) }) {
            assertTrue(waitUntil { vm.scanResult.value != null })
        }
        assertEquals(listOf("https://example.com/pipeline"), vm.texts())
        val item = (vm.scanResult.value as ScanResultState.Success).items.single()
        assertTrue("preview cropped", item.preview != null)
    }

    @Test
    fun severalCodesInViewAreAllReturned() {
        val vm = scanner()
        val scene = scene()
            .place(TestCode.qr("WIFI:S:Office;T:WPA;P:correct-horse;;"), centerX = 330, centerY = 500, moduleSize = 4)
            .place(TestCode.qr("https://example.com/menu"), centerX = 640, centerY = 500, moduleSize = 4)
            .place(TestCode.ean13("4006381333931"), centerX = 480, centerY = 800, moduleSize = 3, barHeight = 120)
        whileFeeding(YuvFrames.cameraFrame(scene), { vm.onCameraFrame(it, scanArea) }) {
            assertTrue(waitUntil { vm.scanResult.value != null })
        }
        assertEquals(
            setOf("WIFI:S:Office;T:WPA;P:correct-horse;;", "https://example.com/menu", "4006381333931"),
            vm.texts()!!.toSet()
        )
    }

    @Test
    fun blurryFramesGiveNothing() {
        val vm = scanner()
        val frame = YuvFrames.cameraFrame(scene().place(TestCode.qr("blurred")).blur(radius = 8))
        whileFeeding(frame, { vm.onCameraFrame(it, scanArea) }) {
            assertTrue(!waitUntil(timeoutMs = 2_000) { vm.scanResult.value != null })
        }
        assertNull(vm.scanResult.value)
    }

    @Test
    fun galleryPictureGivesEveryCode() {
        val vm = scanner()
        val picture = scene()
            .place(TestCode.qr("picture one"), centerX = 300, centerY = 300, moduleSize = 6)
            .place(TestCode.qr("picture two"), centerX = 660, centerY = 1000, moduleSize = 6)
        vm.decodeBitmap(picture.toBitmap())
        assertTrue(waitUntil { vm.scanResult.value != null })
        assertEquals(setOf("picture one", "picture two"), vm.texts()!!.toSet())
    }

    @Test
    fun galleryPictureWithoutCodeIsAnError() {
        val vm = scanner()
        vm.decodeBitmap(scene().noise(30).toBitmap())
        // Nothing found means every fallback runs (ML Kit, ZXing multi, ZXing in 4 rotations,
        // each also inverted): over 10 s on an emulator.
        assertTrue(waitUntil(timeoutMs = 60_000) { vm.scanResult.value != null })
        assertEquals(ScanResultState.GalleryError, vm.scanResult.value)
    }
}
