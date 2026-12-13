package com.vn.qrscanner.features.scanner

import android.graphics.RectF
import me.dm7.barcodescanner.core.PreviewTransform

/** Turns where codes were in the camera frame into rectangles on screen. */
object CodeBoxMapper {

    /**
     * One rectangle per item that has a [ScannedItem.location], in view pixels of a
     * [viewWidth] x [viewHeight] camera view; [mirrored] for the front camera. Items from
     * pictures have no location and get no box.
     */
    fun boxes(items: List<ScannedItem>, viewWidth: Int, viewHeight: Int, mirrored: Boolean): List<RectF> =
        items.mapNotNull { item ->
            val location = item.location ?: return@mapNotNull null
            val transform = PreviewTransform.orNull(item.frameWidth, item.frameHeight, viewWidth, viewHeight, mirrored)
                ?: return@mapNotNull null
            val x1 = transform.toViewX(location.left.toFloat())
            val x2 = transform.toViewX(location.right.toFloat())
            RectF(minOf(x1, x2), transform.toViewY(location.top.toFloat()), maxOf(x1, x2), transform.toViewY(location.bottom.toFloat()))
        }
}
