package me.dm7.barcodescanner.core

/**
 * Maps between coordinates of an upright camera frame ([frameWidth] x [frameHeight]) and the view
 * that shows it ([viewWidth] x [viewHeight]).
 *
 * The preview fills the view and is centred (`FILL_CENTER`), so one side of the frame is cropped:
 * the frame is scaled by one factor, not by view size / frame size on each axis, and the cropped
 * part is not on screen. [mirrored] is for the front camera, whose preview is shown flipped
 * horizontally while its frames are not. Plain Kotlin so it can be unit tested.
 */
class PreviewTransform(
    frameWidth: Int,
    frameHeight: Int,
    private val viewWidth: Int,
    viewHeight: Int,
    private val mirrored: Boolean = false
) {
    private val scale = maxOf(viewWidth / frameWidth.toFloat(), viewHeight / frameHeight.toFloat())
    private val offsetX = (frameWidth * scale - viewWidth) / 2f
    private val offsetY = (frameHeight * scale - viewHeight) / 2f

    /** View x of frame column [x]. */
    fun toViewX(x: Float): Float {
        val viewX = x * scale - offsetX
        return if (mirrored) viewWidth - viewX else viewX
    }

    /** View y of frame row [y]. */
    fun toViewY(y: Float): Float = y * scale - offsetY

    /** Frame column under view x [viewX] (unmirrored: used for the symmetric viewfinder). */
    fun toFrameX(viewX: Float): Float = (viewX + offsetX) / scale

    /** Frame row under view y [viewY]. */
    fun toFrameY(viewY: Float): Float = (viewY + offsetY) / scale

    companion object {
        /** Null while either the frame or the view has no size yet. */
        fun orNull(frameWidth: Int, frameHeight: Int, viewWidth: Int, viewHeight: Int, mirrored: Boolean = false) =
            if (frameWidth <= 0 || frameHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) null
            else PreviewTransform(frameWidth, frameHeight, viewWidth, viewHeight, mirrored)
    }
}
