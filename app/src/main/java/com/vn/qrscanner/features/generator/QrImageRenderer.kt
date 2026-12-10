package com.vn.qrscanner.features.generator

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import java.nio.charset.StandardCharsets

/** Draws the generator's QR codes: text -> a black-on-white square of [sizePx] pixels. */
class QrImageRenderer(private val sizePx: Int = SIZE_PX) {

    /** The code's modules scaled to [sizePx], or null if [content] cannot be put in a QR code. */
    fun encode(content: String): BitMatrix? =
        try {
            QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hintsFor(content))
        } catch (e: WriterException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }

    /** [content] as a bitmap, or null if it cannot be encoded (too long). */
    fun render(content: String): Bitmap? {
        val matrix = encode(content) ?: return null
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            if (matrix.get(i % matrix.width, i / matrix.width)) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }

    /**
     * ZXing writes ISO-8859-1 unless told otherwise, which turns Vietnamese or Japanese letters
     * into "?". Such text is written as UTF-8 (with an ECI marker scanners understand); Latin-1
     * text keeps the default, so its codes stay as small and widely readable as before.
     */
    private fun hintsFor(content: String): Map<EncodeHintType, Any> =
        if (StandardCharsets.ISO_8859_1.newEncoder().canEncode(content)) {
            mapOf(EncodeHintType.MARGIN to QUIET_ZONE_MODULES)
        } else {
            mapOf(EncodeHintType.MARGIN to QUIET_ZONE_MODULES, EncodeHintType.CHARACTER_SET to StandardCharsets.UTF_8.name())
        }

    companion object {
        /** Big enough to stay crisp when shown at 300 dp and shared. */
        const val SIZE_PX = 400

        /** One quiet module around the code: enough for scanners, keeps the code large on screen. */
        private const val QUIET_ZONE_MODULES = 1
    }
}
