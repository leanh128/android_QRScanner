package com.vn.qrscanner.features.scanner

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.vn.qrscanner.extensions.dpToPx

/**
 * Covers the camera view with a still picture of the last preview and outlines the codes that
 * were read in it: each box starts larger than its code and shrinks onto it while fading in (thin yellow outline, no fill), in
 * [BOX_ANIMATION_MS]. Draws only; [ScanActivity] decides when to show and clear it.
 */
class CodeBoxesOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var frozen: Bitmap? = null
    private var boxes: List<RectF> = emptyList()
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private val scratch = RectF()
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STROKE_DP.dpToPx().toFloat()
        color = BOX_COLOR
    }

    /** Shows [snapshot] (the preview as it was on screen) and animates a box onto each of [boxes]. */
    fun show(snapshot: Bitmap, boxes: List<RectF>) {
        clear()
        frozen = snapshot
        this.boxes = boxes
        visibility = VISIBLE
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = BOX_ANIMATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        invalidate()
    }

    /** Stops the animation and releases the snapshot. */
    fun clear() {
        animator?.cancel()
        animator = null
        frozen = null
        boxes = emptyList()
        progress = 0f
        visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        frozen?.let { canvas.drawBitmap(it, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), null) }
        val radius = RADIUS_DP.dpToPx().toFloat()
        val pad = PADDING_DP.dpToPx().toFloat()
        for (box in boxes) {
            rectAt(box, progress, pad, scratch)
            stroke.alpha = (progress * 255).toInt()
            canvas.drawRoundRect(scratch, radius, radius, stroke)
        }
    }

    companion object {
        /** Length of the box animation. */
        const val BOX_ANIMATION_MS = 200L

        /** A box starts at this many times the size of the code and shrinks to 1. */
        const val START_SCALE = 1.6f

        private const val STROKE_DP = 2
        private const val RADIUS_DP = 10
        private const val PADDING_DP = 6

        /** Yellow, readable on any camera picture. */
        private const val BOX_COLOR = 0xFFFFEB3B.toInt()

        /**
         * The box for [target] at animation [progress] (0 = start, 1 = on the code), grown by
         * [padding] so the outline surrounds the code instead of cutting through it, written to
         * [out]. Scales about the centre of the code.
         */
        internal fun rectAt(target: RectF, progress: Float, padding: Float, out: RectF) {
            val scale = START_SCALE + (1f - START_SCALE) * progress.coerceIn(0f, 1f)
            val halfW = (target.width() / 2f + padding) * scale
            val halfH = (target.height() / 2f + padding) * scale
            out.set(target.centerX() - halfW, target.centerY() - halfH, target.centerX() + halfW, target.centerY() + halfH)
        }
    }
}
