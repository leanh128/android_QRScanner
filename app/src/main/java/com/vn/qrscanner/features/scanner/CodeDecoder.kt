package com.vn.qrscanner.features.scanner

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.zxing.Result
import me.dm7.barcodescanner.zxing.BarcodeDecoder

/**
 * Reads codes for [ScanViewModel]. The app uses [MlKitCodeDecoder]; unit tests, where ML Kit
 * cannot run, pass a ZXing-backed one so generated frames are still really decoded.
 */
interface CodeDecoder {
    /**
     * Every code in an upright NV21 camera frame whose centre lies inside [scanArea] (all of them
     * when it is null), with corner points in frame coordinates.
     */
    suspend fun decodeFrame(nv21: ByteArray, width: Int, height: Int, scanArea: Rect?): List<Result>

    /** Every code anywhere in a picture, with points in [bitmap]'s coordinates when known. */
    suspend fun decodePicture(bitmap: Bitmap): List<Result>
}

/** ML Kit for camera frames; ML Kit then ZXing for pictures (see [BarcodeDecoder]). */
object MlKitCodeDecoder : CodeDecoder {
    init {
        if (ScanLog.enabled) BarcodeDecoder.debugLog = { message -> ScanLog.d { message } }
    }

    override suspend fun decodeFrame(nv21: ByteArray, width: Int, height: Int, scanArea: Rect?) =
        BarcodeDecoder.decodeAll(nv21, width, height, scanArea)

    override suspend fun decodePicture(bitmap: Bitmap) = BarcodeDecoder.decodeBitmapAll(bitmap)
}
