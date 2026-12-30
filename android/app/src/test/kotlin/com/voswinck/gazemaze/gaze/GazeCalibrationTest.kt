package com.voswinck.gazemaze.gaze

import com.voswinck.gazemaze.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GazeCalibrationTest {
    private fun sample(x: Float, y: Float, openness: Float = 0.3f) = GazeSample(x, y, openness)

    private val centre = sample(0.01f, 0.05f)
    private val left = sample(-0.05f, 0.05f)
    private val right = sample(0.09f, 0.05f)
    private val up = sample(0.01f, 0.01f)
    private val down = sample(0.01f, 0.15f, openness = 0.2f)
    private val targets = mapOf(
        CalibrationTarget.Centre to centre,
        CalibrationTarget.Left to left,
        CalibrationTarget.Right to right,
        CalibrationTarget.Up to up,
        CalibrationTarget.Down to down,
        CalibrationTarget.Blink to centre
    )

    @Test
    fun calibratedTargetsMapToFullDeflection() {
        val calibration = GazeCalibration.fromTargets(centre, left, right, up, down)

        assertEquals(Vec2(0f, 0f), calibration.normalize(centre))
        assertEquals(-1f, calibration.normalize(left).x, 1e-5f)
        assertEquals(1f, calibration.normalize(right).x, 1e-5f)
        assertEquals(-1f, calibration.normalize(up).y, 1e-5f)
        assertEquals(1f, calibration.normalize(down).y, 1e-5f)
        // Each side has its own range: down spans 0.10 raw units, up only 0.04.
        assertEquals(0.5f, calibration.normalize(sample(0.01f, 0.10f)).y, 1e-5f)
        assertEquals(-0.5f, calibration.normalize(sample(0.01f, 0.03f)).y, 1e-5f)
    }

    @Test
    fun gazeBeyondTheCalibratedRangeIsClamped() {
        val calibration = GazeCalibration.fromTargets(centre, left, right, up, down)

        assertEquals(Vec2(1f, -1f), calibration.normalize(sample(0.5f, -0.5f)))
    }

    @Test
    fun unmirroredCameraImageStillSteersTheRightWay() {
        val calibration = GazeCalibration.fromTargets(
            centre,
            left = right,
            right = left,
            up = up,
            down = down
        )

        assertEquals(1f, calibration.normalize(left).x, 1e-5f)
        assertEquals(-1f, calibration.normalize(right).x, 1e-5f)
    }

    @Test
    fun barelyMovingEyesDoNotTurnJitterIntoFullTilt() {
        val still = GazeCalibration.fromTargets(centre, centre, centre, centre, centre)
        val jitter = sample(centre.x + 0.005f, centre.y - 0.005f)

        val steering = still.normalize(jitter)

        assertEquals(0.005f / GazeCalibration.MIN_RANGE, steering.x, 1e-4f)
        assertEquals(-0.005f / GazeCalibration.MIN_RANGE, steering.y, 1e-4f)
    }

    @Test
    fun blinkThresholdFollowsTheLidGapMeasuredLookingDown() {
        val calibration = GazeCalibration.fromTargets(centre, left, right, up, down)

        assertEquals(0.12f, calibration.blinkOpenness, 1e-5f)
    }

    @Test
    fun measuredBlinkSetsTheThresholdBetweenClosedAndDownGaze() {
        val session = CalibrationSession()
        var calibration: GazeCalibration? = null
        var frame = 0
        while (calibration == null && frame < 600) {
            val blinking = session.target == CalibrationTarget.Blink && frame % 30 < 8
            val measured = if (blinking) {
                sample(0.01f, 0.05f, openness = 0.04f)
            } else {
                targets.getValue(session.target)
            }
            calibration = session.advance(1f / 30f, true, measured)
            frame++
        }

        // Halfway between the closed gap (0.04) and the down-gaze gap (0.2).
        assertEquals(0.12f, calibration!!.blinkOpenness, 1e-5f)
        // A barely closing lid is capped, so eyes reopened while looking down still count.
        val shallow = GazeCalibration.fromTargets(centre, left, right, up, down, 0.16f)
        assertEquals(0.14f, shallow.blinkOpenness, 1e-5f)
    }

    @Test
    fun sessionMeasuresEveryTargetAndIgnoresTimeWithoutEyes() {
        val session = CalibrationSession()

        repeat(300) { assertNull(session.advance(1f / 30f, eyesVisible = false, null)) }
        assertEquals(CalibrationTarget.entries.first(), session.target)
        assertEquals(0f, session.progress, 0f)

        var calibration: GazeCalibration? = null
        val seen = mutableListOf<CalibrationTarget>()
        var frames = 0
        while (calibration == null && frames++ < 600) {
            if (seen.lastOrNull() != session.target) {
                seen += session.target
            }
            calibration = session.advance(1f / 30f, true, targets.getValue(session.target))
        }

        assertEquals(CalibrationTarget.entries, seen)
        assertNotNull(calibration)
        assertEquals(-1f, calibration!!.normalize(left).x, 1e-5f)
        assertEquals(1f, calibration.normalize(down).y, 1e-5f)
    }

    @Test
    fun blinkingAtATargetDoesNotShiftItsMeasurement() {
        val session = CalibrationSession()
        var calibration: GazeCalibration? = null
        var frame = 0
        while (calibration == null && frame < 600) {
            val resting = targets.getValue(session.target)
            val measured = if (session.target == CalibrationTarget.Up && frame % 5 < 2) {
                // Closed lids push the iris landmarks far from where the eyes rest.
                sample(0.3f, 0.3f, openness = 0.04f)
            } else {
                resting.copy(y = resting.y + (frame % 3 - 1) * 0.01f)
            }
            calibration = session.advance(1f / 30f, true, measured)
            frame++
        }

        // Up was measured 0.04 above the centre, so halfway there is half a deflection.
        assertEquals(-0.5f, calibration!!.normalize(sample(0.01f, 0.03f)).y, 1e-4f)
    }
}
