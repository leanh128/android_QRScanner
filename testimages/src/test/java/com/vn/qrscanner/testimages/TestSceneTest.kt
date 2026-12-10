package com.vn.qrscanner.testimages

import com.google.zxing.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The generated pictures must be real, readable codes, or every test built on them proves nothing. */
class TestSceneTest {

    private fun scene() = TestScene(TestScene.FRAME_WIDTH, TestScene.FRAME_HEIGHT)

    @Test
    fun qrCodeReadsBack() {
        val results = ZxingReader.decodeAll(scene().place(TestCode.qr("https://example.com/a")))
        assertEquals(listOf("https://example.com/a"), results.map { it.text })
        assertEquals(BarcodeFormat.QR_CODE, results.single().barcodeFormat)
    }

    @Test
    fun threeQrCodesReadBack() {
        val scene = scene()
            .place(TestCode.qr("one"), centerX = 250, centerY = 300, moduleSize = 6)
            .place(TestCode.qr("two"), centerX = 700, centerY = 300, moduleSize = 6)
            .place(TestCode.qr("three"), centerX = 480, centerY = 900, moduleSize = 6)
        assertEquals(setOf("one", "two", "three"), ZxingReader.decodeAll(scene).map { it.text }.toSet())
    }

    @Test
    fun barcodesReadBack() {
        val ean = ZxingReader.decodeAll(scene().place(TestCode.ean13("4006381333931"), moduleSize = 4))
        assertEquals("4006381333931", ean.single().text)
        val code128 = ZxingReader.decodeAll(scene().place(TestCode.code128("ABC-123"), moduleSize = 4))
        assertEquals("ABC-123", code128.single().text)
    }

    @Test
    fun noisyCodeStillReads() {
        val results = ZxingReader.decodeAll(scene().place(TestCode.qr("noisy")).noise(40))
        assertEquals("noisy", results.single().text)
    }

    @Test
    fun placedBoxIsCentred() {
        val scene = scene().place(TestCode.qr("box"), centerX = 300, centerY = 400)
        val box = scene.placed.single().second
        assertTrue(box.centerX in 296..304)
        assertTrue(box.centerY in 396..404)
        assertEquals(TestScene.BLACK, scene.get(box.left, box.top)) // finder pattern corner
    }

    @Test
    fun blurredCodeHasNoHardEdges() {
        val scene = scene().place(TestCode.qr("soft")).blur(radius = 6)
        val box = scene.placed.single().second
        val value = scene.get(box.left, box.top)
        assertTrue("corner $value should be grey", value in 30..225)
    }
}
