package com.vn.qrscanner.testimages

import kotlin.random.Random

/** Where a code was painted in a [TestScene], quiet zone excluded (pixels, right/bottom exclusive). */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}

/**
 * An upright grey-scale picture (one byte of brightness per pixel) of what the camera would see:
 * codes placed on a background, optionally noisy, blurred or inverted. Turn it into camera frames
 * with [YuvFrames] or into a Bitmap with `toBitmap()`.
 */
class TestScene(val width: Int, val height: Int, background: Int = DEFAULT_BACKGROUND) {

    /** Brightness, row by row. */
    val luma = ByteArray(width * height) { background.toByte() }

    private val _placed = ArrayList<Pair<TestCode, Box>>()

    /** The codes painted so far with their boxes, in painting order. */
    val placed: List<Pair<TestCode, Box>> get() = _placed

    /**
     * Paints [code] centred on ([centerX], [centerY]), [moduleSize] pixels per module, black on a
     * white quiet zone. 1D codes are [barHeight] pixels tall.
     */
    fun place(
        code: TestCode,
        centerX: Int = width / 2,
        centerY: Int = height / 2,
        moduleSize: Int = DEFAULT_MODULE_SIZE,
        barHeight: Int = DEFAULT_BAR_HEIGHT
    ): TestScene {
        val matrix = code.matrix
        val codeWidth = matrix.width * moduleSize
        val codeHeight = if (code.isLinear) barHeight else matrix.height * moduleSize
        val left = centerX - codeWidth / 2
        val top = centerY - codeHeight / 2
        val quiet = code.quietZoneModules * moduleSize
        fill(left - quiet, top - quiet, left + codeWidth + quiet, top + codeHeight + quiet, WHITE)
        for (y in 0 until codeHeight) {
            val row = if (code.isLinear) 0 else y / moduleSize
            for (x in 0 until codeWidth) {
                if (matrix.get(x / moduleSize, row)) set(left + x, top + y, BLACK)
            }
        }
        _placed += code to Box(left, top, left + codeWidth, top + codeHeight)
        return this
    }

    /** Adds random brightness noise of up to +-[amplitude], like a dim sensor. */
    fun noise(amplitude: Int, seed: Int = 1): TestScene {
        val random = Random(seed)
        for (i in luma.indices) {
            val value = (luma[i].toInt() and 0xFF) + random.nextInt(-amplitude, amplitude + 1)
            luma[i] = value.coerceIn(0, 255).toByte()
        }
        return this
    }

    /** Box blur of [radius] pixels, three passes (close to a Gaussian): an out-of-focus view. */
    fun blur(radius: Int): TestScene {
        repeat(BLUR_PASSES) {
            blurRows(radius)
            blurColumns(radius)
        }
        return this
    }

    /** Light codes on a dark background (some screens and printed labels). */
    fun invert(): TestScene {
        for (i in luma.indices) luma[i] = (255 - (luma[i].toInt() and 0xFF)).toByte()
        return this
    }

    fun get(x: Int, y: Int): Int = luma[y * width + x].toInt() and 0xFF

    private fun set(x: Int, y: Int, value: Int) {
        if (x in 0 until width && y in 0 until height) luma[y * width + x] = value.toByte()
    }

    private fun fill(left: Int, top: Int, right: Int, bottom: Int, value: Int) {
        for (y in maxOf(0, top) until minOf(height, bottom)) {
            for (x in maxOf(0, left) until minOf(width, right)) luma[y * width + x] = value.toByte()
        }
    }

    private fun blurRows(radius: Int) {
        val row = IntArray(width)
        for (y in 0 until height) {
            for (x in 0 until width) row[x] = get(x, y)
            for (x in 0 until width) luma[y * width + x] = average(row, x, radius).toByte()
        }
    }

    private fun blurColumns(radius: Int) {
        val column = IntArray(height)
        for (x in 0 until width) {
            for (y in 0 until height) column[y] = get(x, y)
            for (y in 0 until height) luma[y * width + x] = average(column, y, radius).toByte()
        }
    }

    private fun average(values: IntArray, at: Int, radius: Int): Int {
        val from = maxOf(0, at - radius)
        val to = minOf(values.size - 1, at + radius)
        var sum = 0
        for (i in from..to) sum += values[i]
        return sum / (to - from + 1)
    }

    companion object {
        const val BLACK = 0
        const val WHITE = 255
        const val DEFAULT_BACKGROUND = 170
        const val DEFAULT_MODULE_SIZE = 8
        const val DEFAULT_BAR_HEIGHT = 160
        private const val BLUR_PASSES = 3

        /** Upright size of the scanner's analysis frames (CameraX 1280x960 turned to portrait). */
        const val FRAME_WIDTH = 960
        const val FRAME_HEIGHT = 1280
    }
}
