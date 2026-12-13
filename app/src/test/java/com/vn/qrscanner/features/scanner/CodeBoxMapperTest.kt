package com.vn.qrscanner.features.scanner

import android.graphics.Rect
import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CodeBoxMapperTest {

    private fun item(location: Rect?, w: Int = 960, h: Int = 1280) = ScannedItem("a1", null, null, location, w, h)

    @Test
    fun `maps a box from frame to view pixels`() {
        // Frame 960x1280 on a 1080x2160 view: scale 1.6875, 270 px cropped on each side.
        val box = CodeBoxMapper.boxes(listOf(item(Rect(400, 600, 560, 680))), 1080, 2160, false).single()
        assertEquals(405f, box.left, 0.01f)
        assertEquals(1012.5f, box.top, 0.01f)
        assertEquals(675f, box.right, 0.01f)
        assertEquals(1147.5f, box.bottom, 0.01f)
    }

    @Test
    fun `mirrored front camera keeps left less than right`() {
        val box = CodeBoxMapper.boxes(listOf(item(Rect(400, 600, 560, 680))), 1080, 2160, true).single()
        assertEquals(1080f - 675f, box.left, 0.01f)
        assertEquals(1080f - 405f, box.right, 0.01f)
        assertTrue(box.left < box.right)
    }

    @Test
    fun `items without a location or frame size get no box`() {
        val items = listOf(item(null), item(Rect(0, 0, 10, 10), w = 0, h = 0))
        assertEquals(emptyList<RectF>(), CodeBoxMapper.boxes(items, 1080, 2160, false))
    }
}
