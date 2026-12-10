package com.vn.qrscanner.testimages

import android.graphics.Bitmap

/** The scene as an opaque grey ARGB bitmap, like a photo picked from the gallery. */
fun TestScene.toBitmap(): Bitmap {
    val pixels = IntArray(width * height) { i ->
        val v = luma[i].toInt() and 0xFF
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}
