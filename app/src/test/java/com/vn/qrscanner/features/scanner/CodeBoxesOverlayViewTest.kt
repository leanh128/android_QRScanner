package com.vn.qrscanner.features.scanner

import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CodeBoxesOverlayViewTest {

    private val target = RectF(100f, 200f, 200f, 260f) // centre (150, 230), 100x60
    private val out = RectF()

    @Test
    fun `at the end the box is the code plus padding`() {
        CodeBoxesOverlayView.rectAt(target, 1f, 6f, out)
        assertEquals(RectF(94f, 194f, 206f, 266f), out)
    }

    @Test
    fun `at the start the box is START_SCALE times larger about the same centre`() {
        CodeBoxesOverlayView.rectAt(target, 0f, 0f, out)
        assertEquals(150f, out.centerX(), 0.01f)
        assertEquals(230f, out.centerY(), 0.01f)
        assertEquals(100f * CodeBoxesOverlayView.START_SCALE, out.width(), 0.01f)
    }

    @Test
    fun `progress outside 0 to 1 is clamped`() {
        CodeBoxesOverlayView.rectAt(target, 5f, 0f, out)
        assertEquals(100f, out.width(), 0.01f)
    }
}
