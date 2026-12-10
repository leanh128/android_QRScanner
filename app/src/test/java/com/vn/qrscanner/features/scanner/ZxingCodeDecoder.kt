package com.vn.qrscanner.features.scanner

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.zxing.Result
import com.vn.qrscanner.testimages.ZxingReader
import kotlinx.coroutines.CompletableDeferred

/**
 * [CodeDecoder] for unit tests: ZXing on the JVM instead of ML Kit, with the same scan-area rule
 * as the app (a code counts when the centre of its points is inside the area). Counts calls, and
 * can hold decodes until [gate] completes, to test work that finishes late.
 */
class ZxingCodeDecoder : CodeDecoder {

    @Volatile
    var frameCalls = 0
        private set

    var gate: CompletableDeferred<Unit>? = null

    override suspend fun decodeFrame(nv21: ByteArray, width: Int, height: Int, scanArea: Rect?): List<Result> {
        frameCalls++
        gate?.await()
        return ZxingReader.decodeAll(nv21, width, height).filter { it.isCentredIn(scanArea) }
    }

    override suspend fun decodePicture(bitmap: Bitmap): List<Result> {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val nv21 = ByteArray(pixels.size * 3 / 2) { 128.toByte() }
        pixels.forEachIndexed { i, argb ->
            nv21[i] = (((argb shr 16 and 0xFF) + (argb shr 8 and 0xFF) + (argb and 0xFF)) / 3).toByte()
        }
        return ZxingReader.decodeAll(nv21, bitmap.width, bitmap.height)
    }

    private fun Result.isCentredIn(area: Rect?): Boolean {
        if (area == null) return true
        val points = resultPoints ?: return false
        val x = (points.minOf { it.x } + points.maxOf { it.x }) / 2
        val y = (points.minOf { it.y } + points.maxOf { it.y }) / 2
        return area.contains(x.toInt(), y.toInt())
    }
}
