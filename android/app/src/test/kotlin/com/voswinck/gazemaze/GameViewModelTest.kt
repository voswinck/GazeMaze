package com.voswinck.gazemaze

import com.voswinck.gazemaze.gaze.CalibrationTarget
import com.voswinck.gazemaze.gaze.GazeSample
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameViewModelTest {
    private val frameNanos = 16_666_667L
    private var clock = 1_000_000_000L

    private val lookingAt = mapOf(
        CalibrationTarget.Centre to GazeSample(0f, 0.05f, 0.3f),
        CalibrationTarget.Left to GazeSample(-0.06f, 0.05f, 0.3f),
        CalibrationTarget.Right to GazeSample(0.06f, 0.05f, 0.3f),
        CalibrationTarget.Up to GazeSample(0f, 0f, 0.32f),
        CalibrationTarget.Down to GazeSample(0f, 0.12f, 0.24f),
        CalibrationTarget.Blink to GazeSample(0f, 0.05f, 0.3f)
    )

    /** Runs the game for [seconds], feeding one camera measurement per display frame. */
    private fun GameViewModel.play(seconds: Float, gaze: () -> GazeSample? = { null }) {
        repeat((seconds * 60).roundToInt()) {
            clock += frameNanos
            onGaze(gaze(), clock)
            onFrame(clock)
        }
    }

    private fun calibratedGame(): GameViewModel {
        val game = GameViewModel()
        game.setCameraEnabled(true)
        game.play(0.1f) { lookingAt.getValue(CalibrationTarget.Centre) }
        game.startCalibration()
        game.play(14f) {
            lookingAt.getValue(game.uiState.value.calibration?.target ?: CalibrationTarget.Centre)
        }
        return game
    }

    private fun calibratedAtGate(): GameViewModel {
        val game = calibratedGame()
        repeat(3) { game.nextLevel() }
        game.play(0.5f) { lookingAt.getValue(CalibrationTarget.Down) }
        assertTrue(game.uiState.value.jumpReady)
        return game
    }

    @Test
    fun draggingOnTheBoardRollsTheBallAndStartsTheClock() {
        val game = GameViewModel()
        val start = game.frame.value.ball

        game.play(0.5f)
        assertEquals(start, game.frame.value.ball)
        assertEquals(0, game.uiState.value.elapsedTenths)

        game.setTouchTilt(Vec2(0f, 1f))
        game.play(0.55f)

        assertTrue(game.frame.value.ball.y > start.y + 0.2f)
        assertEquals(ControlSource.Touch, game.uiState.value.controlSource)
        assertEquals(5, game.uiState.value.elapsedTenths)
    }

    @Test
    fun runTimeAccumulatesAcrossLevelsAndRestarts() {
        val game = GameViewModel()
        game.setTouchTilt(Vec2(1f, 0f))
        game.play(0.55f)
        assertEquals(5, game.uiState.value.runElapsedTenths)

        game.nextLevel()
        assertEquals(0, game.uiState.value.elapsedTenths)
        assertEquals(5, game.uiState.value.runElapsedTenths)

        game.setTouchTilt(Vec2(1f, 0f))
        game.play(0.35f)
        assertEquals(8, game.uiState.value.runElapsedTenths)

        game.restartLevel()
        assertEquals(0, game.uiState.value.elapsedTenths)
        assertEquals(8, game.uiState.value.runElapsedTenths)
    }

    @Test
    fun skippingAlevelDisqualifiesTheCurrentRun() {
        val game = GameViewModel()

        game.skipLevel()

        assertEquals(2, game.uiState.value.levelNumber)
        assertFalse(game.uiState.value.isLeaderboardEligible)

        game.startNewRun()

        assertEquals(1, game.uiState.value.levelNumber)
        assertTrue(game.uiState.value.isLeaderboardEligible)
        assertEquals(0, game.uiState.value.runElapsedTenths)
    }

    @Test
    fun eyesCannotSteerBeforeCalibration() {
        val game = GameViewModel()
        game.setCameraEnabled(true)
        val start = game.frame.value.ball

        game.play(1f) { lookingAt.getValue(CalibrationTarget.Down) }

        assertEquals(TrackingStatus.Tracking, game.uiState.value.tracking)
        assertFalse(game.uiState.value.isCalibrated)
        assertEquals(start, game.frame.value.ball)
    }

    @Test
    fun lookingDownAfterCalibrationRollsTheBallDown() {
        val game = calibratedGame()
        val start = game.frame.value.ball
        assertTrue(game.uiState.value.isCalibrated)
        assertNull(game.uiState.value.calibration)

        game.play(1f) { lookingAt.getValue(CalibrationTarget.Centre) }
        assertEquals(start, game.frame.value.ball)

        game.play(1f) { lookingAt.getValue(CalibrationTarget.Down) }

        assertTrue(game.frame.value.ball.y > start.y + 0.3f)
        assertEquals(start.x, game.frame.value.ball.x, 1e-3f)
        assertEquals(ControlSource.Eyes, game.uiState.value.controlSource)
    }

    @Test
    fun blinksAndBriefTrackingGapsDoNotInterruptCalibration() {
        val game = GameViewModel()
        game.setCameraEnabled(true)
        game.play(0.1f) { lookingAt.getValue(CalibrationTarget.Centre) }
        game.startCalibration()

        var frame = 0
        game.play(14f) {
            val calibration = game.uiState.value.calibration
            assertTrue(calibration?.eyesVisible ?: true)
            when (frame++ % 120) {
                // A slow blink hides the irises for 0.45 s.
                in 0 until 27 -> GazeSample(0.3f, 0.3f, 0.03f)
                // The face mesh loses the face for half a second.
                in 60 until 90 -> null
                else -> lookingAt.getValue(calibration?.target ?: CalibrationTarget.Centre)
            }
        }

        assertNull(game.uiState.value.calibration)
        assertTrue(game.uiState.value.isCalibrated)
        game.play(0.5f) { lookingAt.getValue(CalibrationTarget.Right) }
        assertTrue(game.frame.value.tilt.x > 0.5f)
    }

    @Test
    fun recalibratingWorksAfterTheLidGapShrinks() {
        val game = calibratedGame()
        // A new posture keeps the lids lower than the blink threshold measured before.
        fun slouching(target: CalibrationTarget) =
            lookingAt.getValue(target).let { GazeSample(it.x, it.y, 0.12f) }

        game.startCalibration()
        game.play(14f) {
            slouching(game.uiState.value.calibration?.target ?: CalibrationTarget.Centre)
        }

        assertNull(game.uiState.value.calibration)
        game.play(0.5f) { slouching(CalibrationTarget.Right) }
        assertTrue(game.frame.value.tilt.x > 0.5f)
    }

    @Test
    fun trackerFailureEndsCalibrationInsteadOfWaitingForEyes() {
        val game = GameViewModel()
        game.setCameraEnabled(true)
        game.play(0.1f) { lookingAt.getValue(CalibrationTarget.Centre) }
        game.startCalibration()
        game.play(0.5f) { lookingAt.getValue(CalibrationTarget.Left) }

        game.onTrackerFailure()
        game.play(0.1f)

        assertNull(game.uiState.value.calibration)
        assertEquals(TrackingStatus.Unavailable, game.uiState.value.tracking)
    }

    @Test
    fun closedEyesAndLostFacesStopSteering() {
        val game = calibratedGame()
        game.play(0.5f) { lookingAt.getValue(CalibrationTarget.Down) }
        assertTrue(game.frame.value.tilt.y > 0.5f)

        game.play(1f) { GazeSample(0f, 0.3f, eyeOpenness = 0.03f) }
        assertEquals(Vec2.Zero, game.frame.value.tilt)

        game.play(0.5f) { lookingAt.getValue(CalibrationTarget.Down) }
        game.play(1f) { null }
        assertEquals(Vec2.Zero, game.frame.value.tilt)
        assertEquals(TrackingStatus.NoFace, game.uiState.value.tracking)
    }

    @Test
    fun reachingTheGoalCompletesTheLevelAndNextLevelLoadsTheFollowingMaze() {
        val game = GameViewModel()
        val maze = game.uiState.value.maze
        val route = listOf(Vec2(0.5f, 2.5f), Vec2(1.5f, 2.5f), Vec2(1.5f, 0.5f), maze.goal)
        var next = 0

        repeat(60 * 60) {
            if (game.uiState.value.isComplete) {
                return@repeat
            }
            val toWaypoint = route[next] - game.frame.value.ball
            if (toWaypoint.length < 0.2f && next < route.lastIndex) {
                next++
            }
            game.setTouchTilt(toWaypoint * 2f)
            game.play(1f / 60f)
        }
        assertTrue(game.uiState.value.isComplete)

        val solvedAt = game.uiState.value.elapsedTenths
        game.play(1f)
        assertEquals(solvedAt, game.uiState.value.elapsedTenths)

        game.nextLevel()

        assertEquals(2, game.uiState.value.levelNumber)
        assertFalse(game.uiState.value.isComplete)
        assertEquals(game.uiState.value.maze.start, game.frame.value.ball)
        assertEquals(0, game.uiState.value.elapsedTenths)
    }

    @Test
    fun deliberateBlinkJumpsThenRestartClearsTheFlight() {
        val game = calibratedAtGate()
        game.play(0.3f) { GazeSample(0f, 0f, 0.02f) }
        assertFalse(game.uiState.value.isJumping)
        game.play(0.05f) { lookingAt.getValue(CalibrationTarget.Centre) }
        assertTrue(game.uiState.value.isJumping)
        assertTrue(game.frame.value.jumpProgress!! > 0f)

        game.restartLevel()

        assertFalse(game.uiState.value.isJumping)
        assertNull(game.frame.value.jumpProgress)
        assertEquals(game.uiState.value.maze.start, game.frame.value.ball)
    }

    @Test
    fun cameraGestureAfterTheVsyncTimestampIsNotLostAndLandsBeyondTheWall() {
        val game = calibratedAtGate()
        repeat(6) {
            clock += 50_000_000L
            game.onGaze(GazeSample(0f, 0f, 0.02f), clock)
        }
        clock += 50_000_000L
        game.onGaze(lookingAt.getValue(CalibrationTarget.Centre), clock + 8_000_000L)
        game.onFrame(clock)
        assertTrue(game.uiState.value.isJumping)

        game.play(0.65f) { lookingAt.getValue(CalibrationTarget.Centre) }

        assertFalse(game.uiState.value.isJumping)
        assertTrue(game.frame.value.ball.y > 1.3f)
    }

    @Test
    fun jumpsRequireCameraAndCalibrationEvenWhenSteeringByTouch() {
        val uncalibrated = GameViewModel()
        uncalibrated.setCameraEnabled(true)
        repeat(3) { uncalibrated.nextLevel() }
        val disabledCamera = calibratedAtGate()
        disabledCamera.setCameraEnabled(false)

        for (game in listOf(uncalibrated, disabledCamera)) {
            game.setTouchTilt(Vec2(0f, 1f))
            game.play(0.5f) { lookingAt.getValue(CalibrationTarget.Centre) }
            game.play(0.3f) { GazeSample(0f, 0f, 0.02f) }
            game.play(0.1f) { lookingAt.getValue(CalibrationTarget.Centre) }
            assertFalse(game.uiState.value.isJumping)
            assertFalse(game.uiState.value.jumpReady)
            assertTrue(game.frame.value.ball.y < 0.681f)
        }
    }

    @Test
    fun debugBuildCanUseAnEmulatedBlinkToJumpWithoutCameraCalibration() {
        val game = GameViewModel()
        repeat(3) { game.skipLevel() }
        game.setTouchTilt(Vec2(0f, 1f))
        game.play(0.5f)
        assertTrue(game.uiState.value.jumpReady)

        game.emulateBlink(clock)
        game.play(1f / 60f)

        assertTrue(game.uiState.value.isJumping)
    }

    @Test
    fun calibrationCannotTriggerAJumpoverTheNearbyWall() {
        val game = calibratedAtGate()
        game.startCalibration()
        game.play(0.3f) { GazeSample(0f, 0f, 0.02f) }
        game.play(0.1f) { lookingAt.getValue(CalibrationTarget.Centre) }

        assertFalse(game.uiState.value.isJumping)
        assertFalse(game.uiState.value.jumpReady)
        assertTrue(game.frame.value.ball.y < 1f)
    }

    @Test
    fun requiredBlinkLevelCanBeCompletedButOnlyAfterTheFinalLanding() {
        val game = calibratedAtGate()
        val centred = lookingAt.getValue(CalibrationTarget.Centre)
        val closed = GazeSample(0f, 0f, 0.02f)
        game.play(0.3f) { closed }
        game.play(0.7f) { centred }
        assertTrue(game.frame.value.ball.y > 1f)

        repeat(600) {
            game.setTouchTilt((Vec2(2.5f, 2.5f) - game.frame.value.ball) * 2f)
            game.play(1f / 60f) { centred }
        }
        game.setTouchTilt(Vec2(0f, 1f))
        game.play(0.2f) { centred }
        assertTrue(game.uiState.value.jumpReady)
        game.play(0.3f) { closed }
        game.play(1f / 60f) { centred }
        game.setTouchTilt(null)
        assertTrue(game.uiState.value.isJumping)
        repeat(40) {
            if (game.uiState.value.isJumping) assertFalse(game.uiState.value.isComplete)
            game.play(1f / 60f) { centred }
        }
        assertTrue(game.uiState.value.isComplete)
        assertFalse(game.uiState.value.isJumping)
    }
}
