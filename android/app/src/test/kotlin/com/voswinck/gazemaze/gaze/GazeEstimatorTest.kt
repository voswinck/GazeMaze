package com.voswinck.gazemaze.gaze

import com.voswinck.gazemaze.Vec2
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GazeEstimatorTest {
    private val eyeWidth = 40f

    /** Two level eyes, 40 px wide with an 12 px lid gap, with both irises moved by [iris]. */
    private fun face(iris: Vec2 = Vec2.Zero): Map<Int, Vec2> {
        fun eye(centre: Vec2, indices: List<Int>) = mapOf(
            indices[0] to centre + Vec2(-eyeWidth / 2f, 0f),
            indices[1] to centre + Vec2(eyeWidth / 2f, 0f),
            indices[2] to centre + Vec2(0f, -6f),
            indices[3] to centre + Vec2(0f, 6f),
            indices[4] to centre + iris
        )
        return eye(Vec2(200f, 240f), listOf(33, 133, 159, 145, 468)) +
            eye(Vec2(300f, 240f), listOf(362, 263, 386, 374, 473))
    }

    private fun estimate(landmarks: Map<Int, Vec2>) =
        GazeEstimator.estimate { landmarks.getValue(it) }

    @Test
    fun centredIrisesLookStraightAhead() {
        val gaze = estimate(face())!!

        assertEquals(0f, gaze.x, 1e-5f)
        assertEquals(0f, gaze.y, 1e-5f)
        assertEquals(12f / eyeWidth, gaze.eyeOpenness, 1e-5f)
    }

    @Test
    fun irisOffsetIsReportedInEyeWidths() {
        val gaze = estimate(face(iris = Vec2(4f, -2f)))!!

        assertEquals(0.1f, gaze.x, 1e-5f)
        assertEquals(-0.05f, gaze.y, 1e-5f)
    }

    @Test
    fun tiltingTheHeadDoesNotChangeTheGaze() {
        val angle = Math.toRadians(25.0)
        val tilted = face(iris = Vec2(4f, -2f)).mapValues { (_, point) ->
            Vec2(
                (point.x * cos(angle) - point.y * sin(angle)).toFloat(),
                (point.x * sin(angle) + point.y * cos(angle)).toFloat()
            )
        }

        val gaze = estimate(tilted)!!

        assertEquals(0.1f, gaze.x, 1e-4f)
        assertEquals(-0.05f, gaze.y, 1e-4f)
        assertEquals(12f / eyeWidth, gaze.eyeOpenness, 1e-4f)
    }

    @Test
    fun collapsedEyeGivesNoMeasurement() {
        val collapsed = face() + mapOf(133 to Vec2(180f, 240f))

        assertNull(estimate(collapsed))
    }

    @Test
    fun aWinkKeepsTheTwoLidGapsDistinct() {
        val wink = face() + mapOf(159 to Vec2(200f, 240f), 145 to Vec2(200f, 240f))
        val gaze = estimate(wink)!!

        assertEquals(0f, gaze.minEyeOpenness, 1e-5f)
        assertEquals(0.3f, gaze.maxEyeOpenness, 1e-5f)
        assertEquals(0.15f, gaze.eyeOpenness, 1e-5f)
    }
}
