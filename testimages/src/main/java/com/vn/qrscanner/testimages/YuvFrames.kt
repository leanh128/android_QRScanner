package com.vn.qrscanner.testimages

import me.dm7.barcodescanner.core.CameraFrame
import me.dm7.barcodescanner.core.FrameImage
import me.dm7.barcodescanner.core.FramePlane
import java.nio.ByteBuffer

/**
 * Turns [TestScene]s into what a camera delivers: YUV_420_888 planes in the sensor's orientation
 * (the scene turned back by the rotation the frame reports), with row padding and interleaved
 * chroma like real devices, wrapped in a [CameraFrame].
 */
object YuvFrames {

    /** Neutral chroma: a grey picture. */
    private const val NEUTRAL_CHROMA: Byte = 128.toByte()

    /**
     * A camera frame showing [scene] upright once turned by [rotationDegrees] (90 = a portrait
     * phone with a landscape sensor, the usual case). [rowPadding] extra bytes end every row;
     * [chromaPixelStride] 2 interleaves U and V in one buffer (most phones), 1 keeps them apart.
     */
    fun cameraFrame(
        scene: TestScene,
        rotationDegrees: Int = 90,
        rowPadding: Int = 0,
        chromaPixelStride: Int = 2
    ): CameraFrame = CameraFrame(frameImage(scene, rotationDegrees, rowPadding, chromaPixelStride))

    fun frameImage(
        scene: TestScene,
        rotationDegrees: Int = 90,
        rowPadding: Int = 0,
        chromaPixelStride: Int = 2
    ): FrameImage {
        val sensor = toSensor(scene.luma, scene.width, scene.height, rotationDegrees)
        val chromaSize = (sensor.width / 2) * (sensor.height / 2)
        val u = ByteArray(chromaSize) { NEUTRAL_CHROMA }
        val v = ByteArray(chromaSize) { NEUTRAL_CHROMA }
        return frameImage(sensor.luma, sensor.width, sensor.height, u, v, rotationDegrees, rowPadding, chromaPixelStride)
    }

    /**
     * A frame from raw sensor-oriented planes: [luma] is [width] x [height], [u] and [v] are
     * half that in both directions, row by row without padding.
     */
    fun frameImage(
        luma: ByteArray,
        width: Int,
        height: Int,
        u: ByteArray,
        v: ByteArray,
        rotationDegrees: Int,
        rowPadding: Int = 0,
        chromaPixelStride: Int = 2
    ): FrameImage {
        val yStride = width + rowPadding
        val yPlane = FramePlane(ByteBuffer.wrap(padRows(luma, width, height, yStride)), yStride, 1)
        val (uPlane, vPlane) = chromaPlanes(u, v, width / 2, height / 2, rowPadding, chromaPixelStride)
        return FrameImage(width, height, rotationDegrees, listOf(yPlane, uPlane, vPlane))
    }

    /** [scene] as plain NV21 bytes (upright, neutral chroma), as `CameraFrame.toNv21` returns them. */
    fun nv21(scene: TestScene): ByteArray {
        val ySize = scene.width * scene.height
        return ByteArray(ySize * 3 / 2) { i -> if (i < ySize) scene.luma[i] else NEUTRAL_CHROMA }
    }

    /** Sensor-oriented brightness and its size. */
    class SensorImage(val luma: ByteArray, val width: Int, val height: Int)

    /**
     * The upright picture stored as the sensor holds it: the frame turned clockwise by
     * [rotationDegrees] is upright again (the same mapping as `CameraFrame.toSensorRect`).
     */
    fun toSensor(upright: ByteArray, width: Int, height: Int, rotationDegrees: Int): SensorImage {
        val turned = rotationDegrees % 180 != 0
        val sensorWidth = if (turned) height else width
        val sensorHeight = if (turned) width else height
        val sensor = ByteArray(upright.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val (sx, sy) = when (rotationDegrees) {
                    90 -> y to sensorHeight - 1 - x
                    180 -> sensorWidth - 1 - x to sensorHeight - 1 - y
                    270 -> sensorWidth - 1 - y to x
                    else -> x to y
                }
                sensor[sy * sensorWidth + sx] = upright[y * width + x]
            }
        }
        return SensorImage(sensor, sensorWidth, sensorHeight)
    }

    private fun padRows(data: ByteArray, width: Int, height: Int, stride: Int): ByteArray {
        if (stride == width) return data.copyOf()
        val padded = ByteArray(stride * height)
        for (y in 0 until height) System.arraycopy(data, y * width, padded, y * stride, width)
        return padded
    }

    /**
     * With pixel stride 2 the U and V planes share one buffer of alternating U, V bytes, the V
     * plane starting one byte later, as on most phones; the last pair is cut short, as there.
     */
    private fun chromaPlanes(
        u: ByteArray,
        v: ByteArray,
        width: Int,
        height: Int,
        rowPadding: Int,
        pixelStride: Int
    ): Pair<FramePlane, FramePlane> {
        if (pixelStride == 1) {
            val stride = width + rowPadding
            return FramePlane(ByteBuffer.wrap(padRows(u, width, height, stride)), stride, 1) to
                FramePlane(ByteBuffer.wrap(padRows(v, width, height, stride)), stride, 1)
        }
        val stride = width * 2 + rowPadding
        val interleaved = ByteArray(stride * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                interleaved[y * stride + x * 2] = u[y * width + x]
                interleaved[y * stride + x * 2 + 1] = v[y * width + x]
            }
        }
        val length = interleaved.size - 1
        val uBuffer = ByteBuffer.wrap(interleaved, 0, length).slice()
        val vBuffer = ByteBuffer.wrap(interleaved, 1, length).slice()
        return FramePlane(uBuffer, stride, 2) to FramePlane(vBuffer, stride, 2)
    }
}
