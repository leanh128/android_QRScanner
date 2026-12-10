package com.vn.qrscanner.utils

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.zxing.BarcodeFormat
import com.google.zxing.Result
import com.google.zxing.ResultPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ScannerBitmapUtilsTest {

    private fun result(vararg points: Pair<Float, Float>?) = Result(
        "text", null,
        if (points.isEmpty()) null else points.map { ResultPoint(it!!.first, it.second) }.toTypedArray(),
        BarcodeFormat.QR_CODE
    )

    private val square = result(100f to 200f, 300f to 200f, 300f to 400f, 100f to 400f)

    @Test
    fun boundsSpanAllPoints() {
        assertEquals(Rect(100, 200, 300, 400), ScannerBitmapUtils.resultBounds(square))
        assertNull(ScannerBitmapUtils.resultBounds(result()))
    }

    @Test
    fun previewIsWiderThanTheCodeAndSixteenByNine() {
        // 200 px wide code -> 300 x 168 crop around its centre.
        assertEquals(300 * 168, ScannerBitmapUtils.previewArea(1000, 1000, square))
    }

    @Test
    fun previewIsClampedToTheFrame() {
        val nearEdge = result(0f to 0f, 200f to 0f, 200f to 200f, 0f to 200f)
        // Centre (100, 100), crop 300 x 168 -> the part left of x = 0 is cut: 250 x 168.
        assertEquals(250 * 168, ScannerBitmapUtils.previewArea(1000, 1000, nearEdge))
    }

    @Test
    fun cropOfAPictureHasThePreviewSize() {
        val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        val crop = ScannerBitmapUtils.cropBitmap(bitmap, square)
        assertNotNull(crop)
        assertEquals(300, crop!!.width)
        assertEquals(168, crop.height)
    }

    @Test
    fun withoutPointsTheCentreIsCropped() {
        val bitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        val crop = ScannerBitmapUtils.cropBitmap(bitmap, result())
        assertEquals(200, crop!!.width)
        assertEquals(200, crop.height)
    }
}
