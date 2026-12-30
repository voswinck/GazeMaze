package com.voswinck.gazemaze.gaze

import com.voswinck.gazemaze.Vec2

/**
 * Where the irises sit inside the eye openings, averaged over both eyes.
 *
 * [x] and [y] are offsets from the middle of the eye in units of eye width, measured in the
 * image the landmarks came from (+x right, +y down). [eyeOpenness] is the lid gap in the same
 * unit and drops towards zero during a blink. [minEyeOpenness] and [maxEyeOpenness] preserve
 * the individual lid gaps so a wink cannot be mistaken for closing both eyes.
 */
data class GazeSample(
    val x: Float,
    val y: Float,
    val eyeOpenness: Float,
    val minEyeOpenness: Float = eyeOpenness,
    val maxEyeOpenness: Float = eyeOpenness
)

/** Turns MediaPipe face-mesh landmarks into a head-relative gaze measurement. */
object GazeEstimator {
    /** The face mesh only carries iris points when it has this many landmarks. */
    const val LANDMARK_COUNT = 478

    private class EyeLandmarks(
        val imageLeftCorner: Int,
        val imageRightCorner: Int,
        val upperLid: Int,
        val lowerLid: Int,
        val irisCentre: Int
    )

    // MediaPipe names eyes from the subject's point of view, so the "right" eye is the one
    // nearer the left edge of an unmirrored image.
    private val eyes = listOf(
        EyeLandmarks(33, 133, 159, 145, 468),
        EyeLandmarks(362, 263, 386, 374, 473)
    )

    /**
     * [landmarkAt] must return landmark positions in pixels (or any unit with square pixels),
     * so that distances along x and y are comparable.
     */
    fun estimate(landmarkAt: (Int) -> Vec2): GazeSample? {
        var x = 0f
        var y = 0f
        var openness = 0f
        var minimumOpenness = Float.POSITIVE_INFINITY
        var maximumOpenness = Float.NEGATIVE_INFINITY
        for (eye in eyes) {
            val leftCorner = landmarkAt(eye.imageLeftCorner)
            val axis = landmarkAt(eye.imageRightCorner) - leftCorner
            val width = axis.length
            if (width < 1e-6f) {
                return null
            }
            val along = axis / width
            val down = Vec2(-along.y, along.x)
            val middle = leftCorner + axis / 2f
            val iris = landmarkAt(eye.irisCentre) - middle
            x += (iris dot along) / width
            y += (iris dot down) / width
            val gap = ((landmarkAt(eye.lowerLid) - landmarkAt(eye.upperLid)) dot down) / width
            openness += gap
            minimumOpenness = minOf(minimumOpenness, gap)
            maximumOpenness = maxOf(maximumOpenness, gap)
        }
        return GazeSample(
            x / eyes.size, y / eyes.size, openness / eyes.size,
            minimumOpenness, maximumOpenness
        )
    }
}
