package com.vn.qrscanner.features.generator

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.vn.qrscanner.BuildConfig
import java.io.File

/**
 * The latest generated code as a JPEG in the app's own files, replaced on every generation,
 * handed to the share sheet through the app's FileProvider.
 */
object QrShareFile {
    private const val SHARE_DIR = "share"
    private const val FILE_NAME = "qr_code.jpg"
    private const val JPEG_QUALITY = 100

    fun file(context: Context): File = File(context.getExternalFilesDir(null), "$SHARE_DIR/$FILE_NAME")

    /** Replaces the shared file with [bitmap]. */
    fun write(context: Context, bitmap: Bitmap) {
        val target = file(context)
        target.parentFile?.mkdirs()
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
    }

    fun uri(context: Context): Uri =
        FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.file_provider", file(context))
}
