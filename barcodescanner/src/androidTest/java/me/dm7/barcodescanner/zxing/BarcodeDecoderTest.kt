package me.dm7.barcodescanner.zxing

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.zxing.BarcodeFormat
import com.vn.qrscanner.testimages.TestCode
import com.vn.qrscanner.testimages.TestScene
import com.vn.qrscanner.testimages.YuvFrames
import com.vn.qrscanner.testimages.toBitmap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real ML Kit (on a device or emulator) reading generated pictures, through the same calls the
 * scanner makes: camera frames as NV21 with a scan area, gallery pictures as bitmaps.
 */
@RunWith(AndroidJUnit4::class)
class BarcodeDecoderTest {

    /** The viewfinder of a portrait phone in 960x1280 frame coordinates. */
    private val scanArea = Rect(180, 340, 780, 940)

    private fun scene() = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)

    /** Goes through a camera-like frame (sensor rotation, padded rows, interleaved chroma). */
    private fun decodeAsCameraFrame(scene: TestScene, area: Rect? = scanArea) = runBlocking {
        val frame = YuvFrames.cameraFrame(scene, rotationDegrees = 90, rowPadding = 64, chromaPixelStride = 2)
        BarcodeDecoder.decodeAll(frame.toNv21(), frame.width, frame.height, area)
    }

    @Test
    fun readsAQrCodeFromACameraFrame() {
        val results = decodeAsCameraFrame(scene().place(TestCode.qr("https://example.com/live")))
        assertEquals(listOf("https://example.com/live"), results.map { it.text })
        assertEquals(BarcodeFormat.QR_CODE, results.single().barcodeFormat)
        assertEquals("corner points", 4, results.single().resultPoints.size)
    }

    @Test
    fun readsSeveralCodesInOneFrame() {
        // ML Kit can miss a single small code in some spots of a synthetic frame (seen at 5 px
        // per module); these sizes and places are read reliably.
        val scene = scene()
            .place(TestCode.qr("one"), centerX = 300, centerY = 500, moduleSize = 5)
            .place(TestCode.qr("two"), centerX = 480, centerY = 500, moduleSize = 5)
            .place(TestCode.qr("three"), centerX = 660, centerY = 500, moduleSize = 5)
            .place(TestCode.dataMatrix("four"), centerX = 480, centerY = 780, moduleSize = 8)
        assertEquals(setOf("one", "two", "three", "four"), decodeAsCameraFrame(scene).map { it.text }.toSet())
    }

    @Test
    fun readsANineCodeSheet() {
        val scene = scene()
        var n = 0
        for (y in listOf(300, 640, 980)) for (x in listOf(200, 480, 760)) {
            scene.place(TestCode.qr("code ${n++}"), centerX = x, centerY = y, moduleSize = 4)
        }
        assertEquals((0 until 9).map { "code $it" }.toSet(), decodeAsCameraFrame(scene, area = null).map { it.text }.toSet())
    }

    @Test
    fun readsBarcodesWithTheirFormat() {
        val ean = decodeAsCameraFrame(scene().place(TestCode.ean13("4006381333931"), moduleSize = 4))
        assertEquals("4006381333931", ean.single().text)
        assertEquals(BarcodeFormat.EAN_13, ean.single().barcodeFormat)

        val code128 = decodeAsCameraFrame(scene().place(TestCode.code128("SHIP-2026-0042"), moduleSize = 3))
        assertEquals("SHIP-2026-0042", code128.single().text)
        assertEquals(BarcodeFormat.CODE_128, code128.single().barcodeFormat)
    }

    @Test
    fun codeCentredOutsideTheScanAreaIsDropped() {
        val scene = scene().place(TestCode.qr("outside"), centerX = 480, centerY = 1120, moduleSize = 8)
        assertTrue(decodeAsCameraFrame(scene).isEmpty())
        assertEquals(listOf("outside"), decodeAsCameraFrame(scene, area = null).map { it.text })
    }

    @Test
    fun cornerPointsAreInUprightFrameCoordinates() {
        val scene = scene().place(TestCode.qr("where"), centerX = 400, centerY = 600, moduleSize = 6)
        val box = scene.placed.single().second
        val points = decodeAsCameraFrame(scene).single().resultPoints
        val x = points.map { it.x }.average()
        val y = points.map { it.y }.average()
        assertTrue("centre x $x near ${box.centerX}", kotlin.math.abs(x - box.centerX) < 10)
        assertTrue("centre y $y near ${box.centerY}", kotlin.math.abs(y - box.centerY) < 10)
    }

    @Test
    fun readsEveryCodeInALargePicture() = runBlocking {
        // Bigger than MAX_DIMENSION, so the picture is scaled down and points scaled back up.
        val picture = TestScene(2400, 1800)
            .place(TestCode.qr("left"), centerX = 600, centerY = 900, moduleSize = 16)
            .place(TestCode.qr("right"), centerX = 1800, centerY = 900, moduleSize = 16)
        val results = BarcodeDecoder.decodeBitmapAll(picture.toBitmap())
        assertEquals(setOf("left", "right"), results.map { it.text }.toSet())
        results.forEach { result ->
            val expected = picture.placed.first { it.first.content == result.text }.second
            val x = result.resultPoints.map { it.x }.average()
            assertTrue("${result.text}: x $x near ${expected.centerX}", kotlin.math.abs(x - expected.centerX) < 30)
        }
    }

    @Test
    fun readsALightOnDarkCodeInAPicture() = runBlocking {
        val picture = scene().place(TestCode.qr("inverted")).invert().toBitmap()
        assertEquals(listOf("inverted"), BarcodeDecoder.decodeBitmapAll(picture).map { it.text })
    }

    @Test
    fun pictureWithoutCodeGivesNothing() = runBlocking {
        assertTrue(BarcodeDecoder.decodeBitmapAll(scene().noise(30).toBitmap()).isEmpty())
    }
}
