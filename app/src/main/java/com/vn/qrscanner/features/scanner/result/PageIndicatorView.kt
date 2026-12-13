package com.vn.qrscanner.features.scanner.result

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import com.vn.qrscanner.R
import com.vn.qrscanner.extensions.dpToPx

/**
 * Shows which of several results is on screen: a "Code 2 of 5" pill on top of one bar segment per
 * result. The current segment is solid and wider, earlier ones are tinted, later ones are faint.
 * Draws only; the host calls [setPage] when the pager moves.
 */
class PageIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val label = TextView(context)
    private val segments = LinearLayout(context)
    private val primary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary)
    private val onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface)

    /** Number of bar segments currently shown. */
    val segmentCount: Int get() = segments.childCount

    /** Text of the pill above the bar. */
    val labelText: CharSequence get() = label.text

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        label.apply {
            setTextColor(primary)
            textSize = LABEL_SIZE_SP
            setPadding(PILL_H_PADDING_DP.dpToPx(), PILL_V_PADDING_DP.dpToPx(), PILL_H_PADDING_DP.dpToPx(), PILL_V_PADDING_DP.dpToPx())
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(ColorUtils.setAlphaComponent(primary, PILL_ALPHA), PILL_RADIUS_DP)
        }
        addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        segments.orientation = HORIZONTAL
        addView(
            segments,
            LayoutParams(LayoutParams.MATCH_PARENT, SEGMENT_HEIGHT_DP.dpToPx()).apply { topMargin = BAR_TOP_MARGIN_DP.dpToPx() }
        )
    }

    /** Shows [index] (0-based) out of [total] results. */
    fun setPage(index: Int, total: Int) {
        label.text = context.getString(R.string.result_page_label, index + 1, total)
        if (segments.childCount != total) {
            segments.removeAllViews()
            repeat(total) { segments.addView(View(context)) }
        }
        for (i in 0 until total) {
            val color = when {
                i == index -> primary
                i < index -> ColorUtils.setAlphaComponent(primary, DONE_ALPHA)
                else -> ColorUtils.setAlphaComponent(onSurface, TODO_ALPHA)
            }
            segments.getChildAt(i).apply {
                background = rounded(color, SEGMENT_HEIGHT_DP / 2f)
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, if (i == index) ACTIVE_WEIGHT else 1f).apply {
                    marginStart = SEGMENT_GAP_DP.dpToPx()
                    marginEnd = SEGMENT_GAP_DP.dpToPx()
                }
            }
        }
    }

    private fun rounded(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusDp.dpToPx().toFloat()
    }

    private companion object {
        const val LABEL_SIZE_SP = 14f
        const val PILL_H_PADDING_DP = 14
        const val PILL_V_PADDING_DP = 5
        const val PILL_RADIUS_DP = 16f
        /** 12% primary tint behind the label. */
        const val PILL_ALPHA = 31
        const val SEGMENT_HEIGHT_DP = 5
        const val SEGMENT_GAP_DP = 2
        const val BAR_TOP_MARGIN_DP = 10
        /** The current segment is this many times wider than the others. */
        const val ACTIVE_WEIGHT = 2.5f
        /** 45% primary for pages already seen. */
        const val DONE_ALPHA = 115
        /** 18% on-surface for pages still ahead. */
        const val TODO_ALPHA = 46
    }
}
