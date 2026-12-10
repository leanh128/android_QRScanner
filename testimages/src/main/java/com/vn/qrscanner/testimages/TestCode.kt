package com.vn.qrscanner.testimages

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

/**
 * A code to draw into a [TestScene]: its [content] encoded as [format], one matrix cell per
 * module (no quiet zone: the scene paints one). 1D formats are a single row, stretched to a bar
 * height when painted.
 */
class TestCode(val content: String, val format: BarcodeFormat = BarcodeFormat.QR_CODE) {

    val matrix: BitMatrix = MultiFormatWriter().encode(
        content, format, 0, 0, mapOf(EncodeHintType.MARGIN to 0)
    )

    val isLinear: Boolean get() = matrix.height == 1

    /** White modules around the code that readers need to find it. */
    val quietZoneModules: Int get() = if (isLinear) LINEAR_QUIET_ZONE else MATRIX_QUIET_ZONE

    companion object {
        private const val MATRIX_QUIET_ZONE = 4
        private const val LINEAR_QUIET_ZONE = 10

        fun qr(content: String) = TestCode(content, BarcodeFormat.QR_CODE)
        fun ean13(content: String) = TestCode(content, BarcodeFormat.EAN_13)
        fun code128(content: String) = TestCode(content, BarcodeFormat.CODE_128)
        fun dataMatrix(content: String) = TestCode(content, BarcodeFormat.DATA_MATRIX)
    }
}
