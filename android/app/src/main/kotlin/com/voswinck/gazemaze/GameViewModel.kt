package com.voswinck.gazemaze

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voswinck.gazemaze.BuildConfig
import com.voswinck.gazemaze.game.BallPhysics
import com.voswinck.gazemaze.game.BallState
import com.voswinck.gazemaze.game.Levels
import com.voswinck.gazemaze.game.Maze
import com.voswinck.gazemaze.game.Wall
import com.voswinck.gazemaze.gaze.BlinkDetector
import com.voswinck.gazemaze.gaze.CalibrationSession
import com.voswinck.gazemaze.gaze.CalibrationTarget
import com.voswinck.gazemaze.gaze.GazeCalibration
import com.voswinck.gazemaze.gaze.GazeSample
import com.voswinck.gazemaze.gaze.GazeSmoother
import com.voswinck.gazemaze.leaderboard.HighScore
import com.voswinck.gazemaze.leaderboard.HighScoreRepository
import com.voswinck.gazemaze.leaderboard.LeaderboardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TrackingStatus { CameraOff, Starting, NoFace, Tracking, Unavailable }

enum class ControlSource { None, Touch, Eyes }

enum class LeaderboardStatus { Idle, Loading, Ready, Submitting, Submitted, Error }

data class CalibrationUiState(
    val target: CalibrationTarget,
    val targetNumber: Int,
    val targetCount: Int,
    val progress: Float,
    val eyesVisible: Boolean
)

data class GameUiState(
    val levelNumber: Int,
    val levelCount: Int,
    val maze: Maze,
    val tracking: TrackingStatus = TrackingStatus.CameraOff,
    val isCalibrated: Boolean = false,
    val calibration: CalibrationUiState? = null,
    val controlSource: ControlSource = ControlSource.None,
    val elapsedTenths: Int = 0,
    val runElapsedTenths: Int = 0,
    val isRunComplete: Boolean = false,
    val isLeaderboardEligible: Boolean = true,
    val isComplete: Boolean = false,
    val jumpReady: Boolean = false,
    val isJumping: Boolean = false,
    val leaderboard: List<HighScore> = emptyList(),
    val leaderboardStatus: LeaderboardStatus = LeaderboardStatus.Idle,
    val leaderboardError: String? = null
)

/** The part of the game that changes on every display frame. */
data class BoardFrame(
    val ball: Vec2,
    val tilt: Vec2 = Vec2.Zero,
    val jumpProgress: Float? = null,
    val jumpReadyWall: Wall? = null
)

class GameViewModel(
    private val leaderboardRepository: LeaderboardRepository = HighScoreRepository()
) : ViewModel() {
    private class TimedGaze(val sample: GazeSample?, val timeNanos: Long)

    private var levelIndex = 0
    private var ball = BallState(Levels.all[levelIndex].start)
    private var elapsedSeconds = 0f
    private var runElapsedSeconds = 0f
    private var isLeaderboardEligible = true
    private var timerRunning = false
    private var lastFrameNanos = 0L

    private var touchTilt: Vec2? = null
    private var cameraEnabled = false
    private var calibration: GazeCalibration? = null
    private var calibrationSession: CalibrationSession? = null
    private val smoother = GazeSmoother()
    private var steadyGaze: GazeSample? = null
    private var steadyGazeNanos = 0L
    private var faceSeenNanos: Long? = null
    private var processedGaze: TimedGaze? = null
    private val blinkDetector = BlinkDetector()
    private var processedBlinkNanos = 0L
    private var processedEmulatedBlinkNanos = 0L
    private var jumpAim = Vec2.Zero
    private var jumpAimNanos = 0L

    @Volatile
    private var blinkThreshold = GazeCalibration.DEFAULT_BLINK_OPENNESS

    @Volatile
    private var latestBlinkNanos = 0L

    @Volatile
    private var latestEmulatedBlinkNanos = 0L

    // Written by the camera thread, read by the frame loop.
    @Volatile
    private var latestGaze: TimedGaze? = null

    @Volatile
    private var trackerFailed = false

    private val _uiState = MutableStateFlow(
        GameUiState(
            levelNumber = 1,
            levelCount = Levels.all.size,
            maze = Levels.all[levelIndex]
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _frame = MutableStateFlow(BoardFrame(ball.position))
    val frame: StateFlow<BoardFrame> = _frame.asStateFlow()

    /** Called for every analysed camera frame; safe to call from any thread. */
    fun onGaze(sample: GazeSample?, timeNanos: Long = System.nanoTime()) {
        if (blinkDetector.update(sample, timeNanos, blinkThreshold)) {
            latestBlinkNanos = timeNanos
        }
        latestGaze = TimedGaze(sample, timeNanos)
    }

    fun onTrackerFailure() {
        trackerFailed = true
        blinkDetector.reset()
    }

    fun setCameraEnabled(enabled: Boolean) {
        if (cameraEnabled != enabled) {
            blinkDetector.reset()
            processedBlinkNanos = latestBlinkNanos
            jumpAim = Vec2.Zero
        }
        cameraEnabled = enabled
        if (enabled) {
            trackerFailed = false
        } else {
            latestGaze = null
        }
    }

    /** [tilt] is the finger's drag as a fraction of a full deflection, or null on release. */
    fun setTouchTilt(tilt: Vec2?) {
        touchTilt = tilt?.clampLength(1f)
    }

    fun emulateBlink(timeNanos: Long = System.nanoTime()) {
        if (BuildConfig.DEBUG) {
            latestEmulatedBlinkNanos = timeNanos
        }
    }

    fun startCalibration() {
        if (_uiState.value.tracking == TrackingStatus.Tracking) {
            calibrationSession = CalibrationSession()
            jumpAim = Vec2.Zero
            blinkDetector.reset()
            processedBlinkNanos = latestBlinkNanos
        }
    }

    fun cancelCalibration() {
        calibrationSession = null
        blinkDetector.reset()
        processedBlinkNanos = latestBlinkNanos
        jumpAim = Vec2.Zero
    }

    fun restartLevel() = loadLevel(levelIndex)

    fun nextLevel() {
        if (levelIndex == Levels.all.lastIndex) {
            startNewRun()
        } else {
            loadLevel(levelIndex + 1)
        }
    }

    fun skipLevel() {
        if (levelIndex == Levels.all.lastIndex) {
            startNewRun()
        } else {
            isLeaderboardEligible = false
            loadLevel(levelIndex + 1)
            _uiState.update { it.copy(isLeaderboardEligible = false) }
        }
    }

    fun startNewRun() {
        runElapsedSeconds = 0f
        isLeaderboardEligible = true
        loadLevel(0)
        _uiState.update {
            it.copy(
                runElapsedTenths = 0,
                isLeaderboardEligible = true,
                leaderboard = emptyList(),
                leaderboardStatus = LeaderboardStatus.Idle,
                leaderboardError = null
            )
        }
    }

    fun loadLeaderboard() {
        if (!_uiState.value.isRunComplete ||
            _uiState.value.leaderboardStatus in setOf(
                LeaderboardStatus.Loading,
                LeaderboardStatus.Submitting
            )
        ) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    leaderboardStatus = LeaderboardStatus.Loading,
                    leaderboardError = null
                )
            }
            try {
                _uiState.update {
                    it.copy(
                        leaderboard = leaderboardRepository.scores(),
                        leaderboardStatus = LeaderboardStatus.Ready
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _uiState.update {
                    it.copy(
                        leaderboardStatus = LeaderboardStatus.Error,
                        leaderboardError = failure.message ?: "Could not load the leaderboard."
                    )
                }
            }
        }
    }

    fun submitScore(name: String) {
        val state = _uiState.value
        val cleanName = name.trim().take(24)
        if (!state.isRunComplete || !state.isLeaderboardEligible ||
            state.leaderboardStatus == LeaderboardStatus.Submitting ||
            cleanName.isEmpty()
        ) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    leaderboardStatus = LeaderboardStatus.Submitting,
                    leaderboardError = null
                )
            }
            try {
                val scores = leaderboardRepository.submit(cleanName, state.runElapsedTenths)
                _uiState.update {
                    it.copy(
                        leaderboard = scores,
                        leaderboardStatus = LeaderboardStatus.Submitted,
                        leaderboardError = null
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _uiState.update {
                    it.copy(
                        leaderboardStatus = LeaderboardStatus.Error,
                        leaderboardError = failure.message ?: "Could not submit the score."
                    )
                }
            }
        }
    }

    /** Advances the game to [frameNanos], a timestamp on the [System.nanoTime] clock. */
    fun onFrame(frameNanos: Long) {
        val seconds = if (lastFrameNanos == 0L) 0f else (frameNanos - lastFrameNanos) / 1e9f
        lastFrameNanos = frameNanos

        val gaze = latestGaze
        val newSample = takeNewSample(gaze, frameNanos)
        val tracking = trackingStatus(gaze, frameNanos)
        // Staring at a dot invites blinks and the face mesh drops frames, so only a lasting
        // absence interrupts calibration. Lid gaps are judged once a target is measured.
        val eyesInView = faceSeenNanos?.let { frameNanos - it <= CALIBRATION_HOLD_NANOS } ?: false

        if (calibrationSession != null &&
            (tracking == TrackingStatus.Unavailable || tracking == TrackingStatus.CameraOff)
        ) {
            // No measurement can arrive any more; the tracking panel explains why.
            cancelCalibration()
        }
        val session = calibrationSession
        if (session != null) {
            session.advance(seconds, eyesInView, newSample)?.let { finished ->
                calibration = finished
                blinkThreshold = finished.blinkOpenness
                calibrationSession = null
                blinkDetector.reset()
                processedBlinkNanos = latestBlinkNanos
            }
        }
        val calibrating = calibrationSession != null
        val complete = _uiState.value.isComplete

        val touch = touchTilt
        val eyeTilt = calibration?.let { mapping -> steadyGaze?.let(mapping::normalize) }
        val (tilt, source) = when {
            calibrating || complete -> Vec2.Zero to ControlSource.None
            touch != null -> touch.withDeadZone(TOUCH_DEAD_ZONE) to ControlSource.Touch
            eyeTilt != null -> eyeTilt.withDeadZone(GAZE_DEAD_ZONE) to ControlSource.Eyes
            else -> Vec2.Zero to ControlSource.None
        }

        var reachedGoal = false
        val blinkTime = latestBlinkNanos
        // A delivered camera callback can be slightly newer than this frame's VSync timestamp.
        val blinked = blinkTime > processedBlinkNanos &&
            frameNanos - blinkTime in -250_000_000L..250_000_000L
        processedBlinkNanos = blinkTime
        val emulatedBlinkTime = latestEmulatedBlinkNanos
        val emulatedBlinked = emulatedBlinkTime > processedEmulatedBlinkNanos &&
            frameNanos - emulatedBlinkTime in -250_000_000L..250_000_000L
        processedEmulatedBlinkNanos = emulatedBlinkTime
        val cameraJumpAllowed = cameraEnabled && tracking == TrackingStatus.Tracking &&
            calibration != null && !calibrating && !complete
        val jumpAllowed = cameraJumpAllowed || (BuildConfig.DEBUG && emulatedBlinked)
        if (!blinked && tilt != Vec2.Zero && !calibrating && ball.jump == null) {
            jumpAim = tilt
            jumpAimNanos = frameNanos
        }
        val aim = if (frameNanos - jumpAimNanos <= 1_200_000_000L) jumpAim else Vec2.Zero
        if (!calibrating && !complete) {
            if ((blinked || emulatedBlinked) && jumpAllowed) {
                BallPhysics.startJump(_uiState.value.maze, ball, aim)?.let {
                    ball = it
                    timerRunning = true
                }
            }
            if (tilt != Vec2.Zero) {
                timerRunning = true
            }
            if (timerRunning) {
                elapsedSeconds += seconds
                runElapsedSeconds += seconds
            }
            ball = BallPhysics.step(_uiState.value.maze, ball, tilt, seconds)
            reachedGoal = ball.jump == null &&
                BallPhysics.isAtGoal(_uiState.value.maze, ball.position)
        }

        val jumpPreviewAllowed = cameraJumpAllowed || BuildConfig.DEBUG
        val readyWall = if (jumpPreviewAllowed && !blinkDetector.isCoolingDown(frameNanos)) {
            BallPhysics.findJump(_uiState.value.maze, ball, aim)?.wall
        } else null
        _frame.value = BoardFrame(ball.position, tilt, ball.jump?.progress, readyWall)
        _uiState.update {
            it.copy(
                tracking = tracking,
                isCalibrated = calibration != null,
                calibration = calibrationSession?.let { running ->
                    CalibrationUiState(
                        target = running.target,
                        targetNumber = running.targetNumber,
                        targetCount = running.targetCount,
                        progress = running.progress,
                        eyesVisible = eyesInView
                    )
                },
                controlSource = source,
                elapsedTenths = (elapsedSeconds * 10f).toInt(),
                runElapsedTenths = (runElapsedSeconds * 10f).toInt(),
                isRunComplete = (complete || reachedGoal) && levelIndex == Levels.all.lastIndex,
                isLeaderboardEligible = isLeaderboardEligible,
                isComplete = complete || reachedGoal,
                jumpReady = readyWall != null,
                isJumping = ball.jump != null
            )
        }
    }

    /**
     * Takes in a camera measurement that has not been seen yet and returns it when it shows a
     * face. Only open eyes feed the smoothed gaze that steers, and that gaze expires when the
     * eyes stay out of sight.
     */
    private fun takeNewSample(gaze: TimedGaze?, nowNanos: Long): GazeSample? {
        var newSample: GazeSample? = null
        if (gaze !== processedGaze) {
            processedGaze = gaze
            val sample = gaze?.sample
            if (sample != null) {
                faceSeenNanos = gaze.timeNanos
                newSample = sample
                val blinkOpenness = calibration?.blinkOpenness
                    ?: GazeCalibration.DEFAULT_BLINK_OPENNESS
                if (sample.eyeOpenness >= blinkOpenness) {
                    steadyGaze = smoother.update(sample, gaze.timeNanos)
                    steadyGazeNanos = gaze.timeNanos
                }
            }
        }
        if (steadyGaze != null && nowNanos - steadyGazeNanos > GAZE_HOLD_NANOS) {
            steadyGaze = null
            smoother.reset()
        }
        return newSample
    }

    private fun trackingStatus(gaze: TimedGaze?, nowNanos: Long): TrackingStatus = when {
        !cameraEnabled -> TrackingStatus.CameraOff
        trackerFailed -> TrackingStatus.Unavailable
        gaze == null || nowNanos - gaze.timeNanos > CAMERA_STALL_NANOS -> TrackingStatus.Starting
        gaze.sample == null -> TrackingStatus.NoFace
        else -> TrackingStatus.Tracking
    }

    private fun loadLevel(index: Int) {
        levelIndex = index
        val maze = Levels.all[index]
        ball = BallState(maze.start)
        elapsedSeconds = 0f
        timerRunning = false
        processedEmulatedBlinkNanos = latestEmulatedBlinkNanos
        jumpAim = Vec2.Zero
        blinkDetector.reset()
        processedBlinkNanos = latestBlinkNanos
        _frame.value = BoardFrame(ball.position)
        _uiState.update {
            it.copy(
                levelNumber = index + 1,
                maze = maze,
                elapsedTenths = 0,
                runElapsedTenths = (runElapsedSeconds * 10f).toInt(),
                isRunComplete = false,
                isLeaderboardEligible = isLeaderboardEligible,
                isComplete = false,
                jumpReady = false,
                isJumping = false
            )
        }
    }

    private companion object {
        const val GAZE_DEAD_ZONE = 0.25f
        const val TOUCH_DEAD_ZONE = 0.08f

        /** How long the last gaze keeps steering through a blink or a dropped frame. */
        const val GAZE_HOLD_NANOS = 400_000_000L

        /** How long calibration waits through a blink or a lost face before it pauses. */
        const val CALIBRATION_HOLD_NANOS = 1_000_000_000L
        const val CAMERA_STALL_NANOS = 1_500_000_000L
    }
}
