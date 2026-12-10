package com.vn.qrscanner.testimages

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.multi.qrcode.QRCodeMultiReader

/**
 * Reads every code in an NV21 frame with ZXing, on the plain JVM. Unit tests use it in place of
 * ML Kit (which only runs on a device), so generated frames are really decoded. Result points
 * are in frame coordinates.
 */
object ZxingReader {

    private val hints = mapOf(DecodeHintType.TRY_HARDER to true)

    fun decodeAll(nv21: ByteArray, width: Int, height: Int): List<Result> {
        val source = PlanarYUVLuminanceSource(nv21, width, height, 0, 0, width, height, false)
        return decodeAll(source)
    }

    fun decodeAll(scene: TestScene): List<Result> = decodeAll(YuvFrames.nv21(scene), scene.width, scene.height)

    private fun decodeAll(source: LuminanceSource): List<Result> {
        // The QR multi reader finds several QR codes reliably; the generic one finds other formats.
        val qr = attempt { QRCodeMultiReader().decodeMultiple(bitmap(source), hints) }
        val others = attempt {
            GenericMultipleBarcodeReader(MultiFormatReader()).decodeMultiple(bitmap(source), hints)
        }
        val seen = HashSet<String>()
        return (qr + others).filter { seen.add("${it.barcodeFormat}:${it.text}") }
    }

    private fun bitmap(source: LuminanceSource) = BinaryBitmap(HybridBinarizer(source))

    private fun attempt(read: () -> Array<Result>): List<Result> =
        try {
            read().toList()
        } catch (e: com.google.zxing.NotFoundException) {
            emptyList()
        }
}
