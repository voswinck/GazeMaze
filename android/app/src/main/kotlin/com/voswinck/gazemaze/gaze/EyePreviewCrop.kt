package com.voswinck.gazemaze.gaze

import com.voswinck.gazemaze.Vec2
import kotlin.math.roundToInt

/** A square camera crop, kept inside the upright frame even near its edges. */
data class EyePreviewCrop(val left: Int, val top: Int, val side: Int) {
    companion object {
        fun aroundEyes(
            imageWidth: Int,
            imageHeight: Int,
            firstCorner: Vec2,
            secondCorner: Vec2
        ): EyePreviewCrop {
            val middle = (firstCorner + secondCorner) / 2f
            val side = ((secondCorner - firstCorner).length * 1.35f)
                .roundToInt()
                .coerceIn(1, minOf(imageWidth, imageHeight))
            return EyePreviewCrop(
                left = (middle.x - side / 2f).roundToInt().coerceIn(0, imageWidth - side),
                top = (middle.y - side / 2f).roundToInt().coerceIn(0, imageHeight - side),
                side = side
            )
        }
    }
}
