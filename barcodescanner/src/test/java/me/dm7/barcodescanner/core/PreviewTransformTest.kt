package me.dm7.barcodescanner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewTransformTest {

    // 960x1280 portrait frame shown on a 1080x2160 view: scale 1.6875 (height-bound), sides cropped.
    private val t = PreviewTransform(960, 1280, 1080, 2160)

    @Test
    fun `frame centre is view centre`() {
        assertEquals(540f, t.toViewX(480f), 0.01f)
        assertEquals(1080f, t.toViewY(640f), 0.01f)
    }

    @Test
    fun `scales by the larger factor and crops the sides`() {
        // 1280 * 1.6875 = 2160 high -> exactly the view; width 960 * 1.6875 = 1620, 270 px cropped each side.
        assertEquals(-270f, t.toViewX(0f), 0.01f)
        assertEquals(1350f, t.toViewX(960f), 0.01f)
        assertEquals(0f, t.toViewY(0f), 0.01f)
    }

    @Test
    fun `view to frame is the inverse`() {
        assertEquals(123f, t.toFrameX(t.toViewX(123f)), 0.01f)
        assertEquals(456f, t.toFrameY(t.toViewY(456f)), 0.01f)
    }

    @Test
    fun `mirroring flips x only`() {
        val m = PreviewTransform(960, 1280, 1080, 2160, mirrored = true)
        assertEquals(1080f - t.toViewX(100f), m.toViewX(100f), 0.01f)
        assertEquals(t.toViewY(100f), m.toViewY(100f), 0.01f)
    }

    @Test
    fun `no transform without sizes`() {
        assertNull(PreviewTransform.orNull(0, 1280, 1080, 2160))
        assertNull(PreviewTransform.orNull(960, 1280, 0, 2160))
    }
}
