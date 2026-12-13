package com.ba.protector

import kotlin.math.roundToInt

internal data class PhotoFrameSize(val width: Int, val height: Int) {
    companion object {
        fun fit(imageWidth: Int, imageHeight: Int, maxWidth: Int, maxHeight: Int): PhotoFrameSize {
            require(imageWidth > 0 && imageHeight > 0 && maxWidth > 0 && maxHeight > 0)
            val scale = minOf(maxWidth.toDouble() / imageWidth, maxHeight.toDouble() / imageHeight)
            return PhotoFrameSize(
                (imageWidth * scale).roundToInt().coerceIn(1, maxWidth),
                (imageHeight * scale).roundToInt().coerceIn(1, maxHeight),
            )
        }
    }
}
