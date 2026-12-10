package com.vn.qrscanner.features.generator

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.vn.qrscanner.testimages.ZxingReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every generated image must scan back to exactly the text that was typed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QrImageRendererTest {

    private val renderer = QrImageRenderer()

    private fun readBack(bitmap: Bitmap): List<String> {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val nv21 = ByteArray(pixels.size * 3 / 2) { 128.toByte() }
        pixels.forEachIndexed { i, argb -> nv21[i] = (argb and 0xFF).toByte() }
        return ZxingReader.decodeAll(nv21, bitmap.width, bitmap.height)
            .filter { it.barcodeFormat == BarcodeFormat.QR_CODE }
            .map { it.text }
    }

    private fun assertRoundTrip(content: String) {
        val image = renderer.render(content)!!
        assertEquals(QrImageRenderer.SIZE_PX, image.width)
        assertEquals(QrImageRenderer.SIZE_PX, image.height)
        assertEquals(listOf(content), readBack(image))
    }

    @Test
    fun plainText() = assertRoundTrip("Hello QR Scanner")

    @Test
    fun link() = assertRoundTrip("https://example.com/path?q=1&lang=en")

    @Test
    fun wifiNetwork() = assertRoundTrip("WIFI:S:Home Net;T:WPA;P:pa;ss\\;word;;")

    @Test
    fun multiLineText() = assertRoundTrip("line one\nline two\ttabbed")

    @Test
    fun latin1Accents() = assertRoundTrip("Grüße, café, señor")

    @Test
    fun vietnameseText() = assertRoundTrip("Xin chào Việt Nam, tiếng Việt có dấu")

    @Test
    fun japaneseText() = assertRoundTrip("日本語のテキスト")

    @Test
    fun longText() = assertRoundTrip("0123456789abcdef".repeat(40))

    @Test
    fun textTooLongForAQrCodeGivesNothing() {
        assertNull(renderer.render("x".repeat(5_000)))
    }
}
