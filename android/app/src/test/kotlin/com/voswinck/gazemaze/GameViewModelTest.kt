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
        CalibrationTarget.Down to GazeSample(0f, 0.12f, 0.24f)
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
        game.play(12f) {
            lookingAt.getValue(game.uiState.value.calibration?.target ?: CalibrationTarget.Centre)
        }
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
}
