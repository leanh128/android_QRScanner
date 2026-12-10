package me.dm7.barcodescanner.core

import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer

/** One plane of a [FrameImage]: the bytes, the distance between rows and between pixels. */
class FramePlane(val buffer: ByteBuffer, val rowStride: Int, val pixelStride: Int)

/**
 * A YUV_420_888 image in the sensor's orientation, as [CameraFrame] reads it. The camera's
 * frames come from [ImageProxy.toFrameImage]; tests build one from generated pixels, so the
 * whole frame path (sharpness, NV21 copy, rotation, decoding) runs without a camera.
 *
 * @property width width in the sensor's orientation (before [rotationDegrees] is applied)
 * @property height height in the sensor's orientation
 * @property rotationDegrees clockwise turn (0, 90, 180, 270) that makes the image upright
 * @property planes Y, U and V, in that order; U and V are half the size in both directions
 */
class FrameImage(
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val planes: List<FramePlane>
) {
    init {
        require(planes.size == PLANE_COUNT) { "YUV_420_888 needs $PLANE_COUNT planes, got ${planes.size}" }
        require(rotationDegrees % 90 == 0) { "rotation must be a multiple of 90, got $rotationDegrees" }
    }

    private companion object {
        const val PLANE_COUNT = 3
    }
}

/** This camera image as a [FrameImage]; shares its buffers, so it is only valid as long as this image. */
fun ImageProxy.toFrameImage(): FrameImage = FrameImage(
    width = width,
    height = height,
    rotationDegrees = imageInfo.rotationDegrees,
    planes = planes.map { FramePlane(it.buffer, it.rowStride, it.pixelStride) }
)
