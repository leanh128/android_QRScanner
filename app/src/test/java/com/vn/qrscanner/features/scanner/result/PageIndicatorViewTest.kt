package com.vn.qrscanner.features.scanner.result

import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.view.ContextThemeWrapper
import org.robolectric.RuntimeEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PageIndicatorViewTest {

    private fun view() = PageIndicatorView(
        ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight_NoActionBar)
    )

    private fun weightOf(v: PageIndicatorView, i: Int): Float {
        val segments = v.getChildAt(1) as ViewGroup
        return (segments.getChildAt(i).layoutParams as LinearLayout.LayoutParams).weight
    }

    @Test
    fun `shows one segment per result and a one-based label`() {
        val v = view()
        v.setPage(index = 1, total = 4)
        assertEquals(4, v.segmentCount)
        assertEquals("2 of 4", v.labelText.toString())
    }

    @Test
    fun `only the current segment is wider`() {
        val v = view()
        v.setPage(index = 2, total = 3)
        assertTrue(weightOf(v, 2) > weightOf(v, 0))
        assertEquals(weightOf(v, 0), weightOf(v, 1), 0f)
    }

    @Test
    fun `changing the total rebuilds the segments`() {
        val v = view()
        v.setPage(0, 5)
        v.setPage(0, 2)
        assertEquals(2, v.segmentCount)
    }
}
