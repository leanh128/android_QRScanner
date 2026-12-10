package me.dm7.barcodescanner.core

import android.graphics.Rect
import com.vn.qrscanner.testimages.TestCode
import com.vn.qrscanner.testimages.TestScene
import com.vn.qrscanner.testimages.YuvFrames
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Frames built from generated pictures, laid out the way cameras deliver them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CameraFrameTest {

    private val rotations = listOf(0, 90, 180, 270)

    private fun randomScene(width: Int = 64, height: Int = 48, seed: Int = 7) =
        TestScene(width, height, background = 128).noise(127, seed)

    private fun qrScene() = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT).place(TestCode.qr("sharp"))

    /** The scanner's viewfinder: a centred square, as `CameraView.getFramingRectInPreview` gives. */
    private val scanArea = Rect(180, 340, 780, 940)

    @Test
    fun uprightSizeSwapsForQuarterTurns() {
        val scene = randomScene()
        for (rotation in rotations) {
            val frame = YuvFrames.cameraFrame(scene, rotation)
            assertEquals("width at $rotation", 64, frame.width)
            assertEquals("height at $rotation", 48, frame.height)
        }
    }

    @Test
    fun toNv21GivesTheUprightPictureForEveryLayout() {
        val scene = randomScene()
        val expected = YuvFrames.nv21(scene)
        for (rotation in rotations) {
            for (padding in listOf(0, 16)) {
                for (pixelStride in listOf(1, 2)) {
                    val frame = YuvFrames.cameraFrame(scene, rotation, padding, pixelStride)
                    assertArrayEquals(
                        "rotation $rotation, padding $padding, pixel stride $pixelStride",
                        expected, frame.toNv21()
                    )
                }
            }
        }
    }

    @Test
    fun toNv21PutsVBeforeUAndTurnsChromaWithTheFrame() {
        val width = 8
        val height = 4
        val luma = ByteArray(width * height) { it.toByte() }
        val u = ByteArray(width * height / 4) { (100 + it).toByte() }
        val v = ByteArray(width * height / 4) { (200 + it).toByte() }
        val sensorNv21 = luma + ByteArray(u.size * 2) { i -> if (i % 2 == 0) v[i / 2] else u[i / 2] }

        for (pixelStride in listOf(1, 2)) {
            val upright = YuvFrames.frameImage(luma, width, height, u, v, 0, chromaPixelStride = pixelStride)
            assertArrayEquals("stride $pixelStride", sensorNv21, CameraFrame(upright).toNv21())
            val turned = YuvFrames.frameImage(luma, width, height, u, v, 90, chromaPixelStride = pixelStride)
            assertArrayEquals(
                "stride $pixelStride turned", Nv21Rotation.by90(sensorNv21, width, height),
                CameraFrame(turned).toNv21()
            )
        }
    }

    @Test
    fun flatPictureHasNoSharpness() {
        val flat = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
        assertEquals(0f, YuvFrames.cameraFrame(flat).sharpness(scanArea), 0f)
    }

    @Test
    fun sharpCodeScoresFarAboveBlurredOne() {
        val sharp = YuvFrames.cameraFrame(qrScene()).sharpness(scanArea)
        val blurred = YuvFrames.cameraFrame(qrScene().blur(radius = 8)).sharpness(scanArea)
        assertTrue("sharp $sharp vs blurred $blurred", sharp > blurred * 20)
        // The scanner's MIN_SHARPNESS (ScanViewModel) is 50: these scenes must fall on either side.
        assertTrue("sharp $sharp", sharp > SCANNER_MIN_SHARPNESS * 10)
        assertTrue("blurred $blurred", blurred < SCANNER_MIN_SHARPNESS)
    }

    @Test
    fun onlyTheAreaCounts() {
        val scene = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            .place(TestCode.qr("corner"), centerX = 200, centerY = 200, moduleSize = 4)
        val frame = YuvFrames.cameraFrame(scene)
        val emptyArea = Rect(400, 700, 900, 1200)
        assertEquals(0f, frame.sharpness(emptyArea), 0f)
        assertTrue(frame.sharpness(Rect(80, 80, 320, 320)) > SCANNER_MIN_SHARPNESS)
    }

    @Test
    fun areaIsFoundWhateverTheSensorRotation() {
        // The code sits off-centre, so a wrong area mapping would read the empty part.
        val scene = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)
            .place(TestCode.qr("off centre"), centerX = 300, centerY = 400, moduleSize = 5)
        val area = Rect(150, 250, 450, 550)
        val scores = rotations.map { YuvFrames.cameraFrame(scene, it).sharpness(area) }
        val upright = scores.first()
        assertTrue("upright $upright", upright > SCANNER_MIN_SHARPNESS)
        scores.forEachIndexed { i, score ->
            assertTrue("rotation ${rotations[i]}: $score vs $upright", abs(score - upright) < upright * 0.5f)
        }
    }

    @Test
    fun wholeFrameIsUsedWithoutArea() {
        val frame = YuvFrames.cameraFrame(qrScene())
        assertTrue(frame.sharpness(null) > SCANNER_MIN_SHARPNESS)
    }

    private companion object {
        /** Mirrors `ScanViewModel.MIN_SHARPNESS` in :app (not visible from this module). */
        const val SCANNER_MIN_SHARPNESS = 50f
    }
}
