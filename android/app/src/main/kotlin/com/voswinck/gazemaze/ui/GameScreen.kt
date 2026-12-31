package com.voswinck.gazemaze.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.voswinck.gazemaze.BuildConfig
import com.voswinck.gazemaze.ControlSource
import com.voswinck.gazemaze.GameUiState
import com.voswinck.gazemaze.GameViewModel
import com.voswinck.gazemaze.LeaderboardStatus
import com.voswinck.gazemaze.TrackingStatus
import com.voswinck.gazemaze.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(viewModel: GameViewModel, askForCameraOnOpen: Boolean = true) {
    val state by viewModel.uiState.collectAsState()
    val camera = rememberCameraPermission(askForCameraOnOpen)
    val context = LocalContext.current
    var playerName by rememberSaveable { mutableStateOf("") }
    var victoryVisible by rememberSaveable { mutableStateOf(false) }
    var transitionRunning by remember { mutableStateOf(false) }
    val transitionAlpha = remember { Animatable(0f) }
    val transitionScope = rememberCoroutineScope()

    fun transitionTo(change: () -> Unit) {
        if (transitionRunning) return
        transitionRunning = true
        transitionScope.launch {
            try {
                transitionAlpha.animateTo(1f, tween(360))
                change()
                delay(100)
                transitionAlpha.animateTo(0f, tween(480))
            } finally {
                transitionRunning = false
            }
        }
    }

    LaunchedEffect(camera.isGranted) {
        viewModel.setCameraEnabled(camera.isGranted)
    }
    LaunchedEffect(viewModel) {
        while (true) {
            withFrameNanos(viewModel::onFrame)
        }
    }
    LaunchedEffect(state.isRunComplete) {
        if (state.isRunComplete) {
            viewModel.loadLeaderboard()
            transitionTo { victoryVisible = true }
        } else if (victoryVisible) {
            victoryVisible = false
        }
    }
    LaunchedEffect(state.isComplete, state.levelNumber, state.isRunComplete) {
        if (state.isComplete && !state.isRunComplete) {
            delay(350)
            transitionTo(viewModel::nextLevel)
        }
    }

    Box(Modifier.fillMaxSize()) {
        AncientBackdrop()
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                GazeMazeTitle,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.sp,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                "Level ${state.levelNumber} of ${state.levelCount} · " +
                                    state.maze.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::restartLevel) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Restart level",
                                tint = TempleGold
                            )
                        }
                        IconButton(onClick = { transitionTo(viewModel::skipLevel) }) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next level",
                                tint = TempleGold
                            )
                        }
                        IconButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://voswinck.github.io/GazeMaze/privacy-policy.html")
                                        )
                                    )
                                } catch (e: ActivityNotFoundException) {
                                    Toast.makeText(
                                        context,
                                        "No browser available to open the privacy policy.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = "Privacy policy",
                                tint = TempleGold
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = TempleInk.copy(alpha = 0.82f)
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                StatusRow(state)
                BlinkJumpHint(state)
                MazeBoard(
                    maze = state.maze,
                    frame = viewModel.frame,
                    onTouchTilt = viewModel::setTouchTilt,
                    onBlink = viewModel::emulateBlink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                EyeTrackingPanel(
                    tracking = state.tracking,
                    isCalibrated = state.isCalibrated,
                    frame = viewModel.frame,
                    onGaze = { sample -> viewModel.onGaze(sample) },
                    onTrackerFailure = viewModel::onTrackerFailure,
                    onRequestCamera = camera.request,
                    onCalibrate = viewModel::startCalibration,
                    modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)
                )
            }
        }

        state.calibration?.let { calibration ->
            CalibrationOverlay(calibration, onCancel = viewModel::cancelCalibration)
        }
    }

    if (victoryVisible) {
        VictoryScreen(
            state = state,
            playerName = playerName,
            onPlayerNameChange = { playerName = it.take(24) },
            onSubmit = { viewModel.submitScore(playerName) },
            onRetry = viewModel::loadLeaderboard,
            onStartOver = {
                transitionTo {
                    victoryVisible = false
                    viewModel.startNewRun()
                }
            }
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = transitionAlpha.value))
    )
}

@Composable
private fun VictoryScreen(
    state: GameUiState,
    playerName: String,
    onPlayerNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onStartOver: () -> Unit
) {
    val context = LocalContext.current
    var scorePanelVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(3_000)
        scorePanelVisible = true
    }
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.success_maze),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to TempleInk.copy(alpha = 0.7f),
                        0.28f to TempleInk.copy(alpha = 0.08f),
                        0.66f to TempleInk.copy(alpha = 0.16f),
                        1f to TempleInk.copy(alpha = 0.94f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "MAZE CONQUERED",
                color = TempleGold,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                "All ${state.levelCount} levels · " +
                    formatSeconds(state.runElapsedTenths),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(
                visible = scorePanelVisible,
                enter = fadeIn(tween(700)) + slideInVertically(
                    animationSpec = tween(700),
                    initialOffsetY = { it }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(TempleInk.copy(alpha = 0.58f))
                        .border(
                            width = 1.dp,
                            color = TempleGold.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LeaderboardContent(
                            state = state,
                            playerName = playerName,
                            onPlayerNameChange = onPlayerNameChange,
                            onSubmit = onSubmit,
                            onRetry = onRetry
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(
                                                    "https://gartentraeume-sachsen-anhalt.de/en/" +
                                                        "garden-dreams-parks/" +
                                                        "maze-at-altjessnitz-manor-park.html"
                                                )
                                            )
                                        )
                                    } catch (e: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            "No browser available to open the photo credit.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            ) {
                                Text(
                                    "Photo: Gartenträume Sachsen-Anhalt",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            TextButton(onClick = onStartOver) {
                                Text("Play again", color = TempleGold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardContent(
    state: GameUiState,
    playerName: String,
    onPlayerNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit
) {
    Text(
        "MONTHLY HIGH SCORES",
        color = TempleGold,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleSmall
    )
    when (state.leaderboardStatus) {
        LeaderboardStatus.Idle,
        LeaderboardStatus.Loading -> Text("Loading scores…")
        LeaderboardStatus.Error -> {
            Text(
                state.leaderboardError ?: "Could not reach the leaderboard.",
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = onRetry) {
                Text("Try again")
            }
        }
        else -> Unit
    }
    if (!state.isLeaderboardEligible) {
        Text(
            "This run is not ranked because at least one level was skipped.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else if (state.leaderboardStatus != LeaderboardStatus.Submitted) {
        OutlinedTextField(
            value = playerName,
            onValueChange = onPlayerNameChange,
            singleLine = true,
            label = { Text("Your name") },
            enabled = state.leaderboardStatus != LeaderboardStatus.Submitting,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            onClick = onSubmit,
            enabled = playerName.isNotBlank() &&
                state.leaderboardStatus != LeaderboardStatus.Submitting
        ) {
            Text(
                if (state.leaderboardStatus == LeaderboardStatus.Submitting) {
                    "Submitting…"
                } else {
                    "Submit time"
                }
            )
        }
    } else {
        Text("Time submitted.")
    }
    state.leaderboard.forEachIndexed { index, score ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${index + 1}. ${score.name}")
            Text(formatSeconds(score.elapsedTenths), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BlinkJumpHint(state: GameUiState) {
    if (state.maze.walls.none { it.isWeak }) return
    val hint = when {
        state.isJumping -> "Jumping over the cracked wall!"
        state.tracking != TrackingStatus.Tracking -> if (state.maze.requiresBlink) {
            if (BuildConfig.DEBUG) {
                "Blink jumps required: drag into position, then double-tap the board."
            } else {
                "Blink jumps required: camera and visible eyes needed. No touch jump."
            }
        } else {
            "Cracked walls are shortcuts. Camera and eyes required to jump."
        }
        !state.isCalibrated -> if (BuildConfig.DEBUG) {
            "Drag near a cracked wall, then double-tap the board to emulate a blink."
        } else {
            "Calibrate your eyes to unlock blink jumps over cracked walls."
        }
        state.jumpReady -> "Ready! Close both eyes for a quarter-second, then reopen."
        else -> "Steer close to a cracked wall, then deliberately blink to jump."
    }
    Text(
        hint,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (state.jumpReady) TempleGold else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun StatusRow(state: GameUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val steeringWithEyes = state.controlSource == ControlSource.Eyes
            Icon(
                if (steeringWithEyes) Icons.Rounded.Visibility else Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                when (state.controlSource) {
                    ControlSource.Eyes -> "Steering with your eyes"
                    ControlSource.Touch -> "Steering by touch"
                    ControlSource.None -> "Drag on the board to steer"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
        Text(
            formatSeconds(state.elapsedTenths),
            style = MaterialTheme.typography.titleMedium,
            color = TempleGold,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatSeconds(tenths: Int): String = "%.1f s".format(tenths / 10f)

private class CameraPermission(val isGranted: Boolean, val request: () -> Unit)

/**
 * Asks for the camera once when the game opens. [CameraPermission.request] asks again on the
 * player's behalf and falls back to the app's settings page once Android stops showing the
 * dialog.
 */
@Composable
private fun rememberCameraPermission(askOnOpen: Boolean): CameraPermission {
    val context = LocalContext.current
    fun isGranted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(isGranted()) }
    var askedOnOpen by rememberSaveable { mutableStateOf(false) }
    var askedByPlayer by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { nowGranted ->
        granted = nowGranted
        val canAskAgain = (context as? Activity)
            ?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) ?: true
        if (!nowGranted && askedByPlayer && !canAskAgain) {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
            )
        }
        askedByPlayer = false
    }

    LaunchedEffect(askOnOpen) {
        if (askOnOpen && !granted && !askedOnOpen) {
            askedOnOpen = true
            launcher.launch(Manifest.permission.CAMERA)
        }
    }
    // The permission can change while the player is in system settings.
    LifecycleResumeEffect(Unit) {
        granted = isGranted()
        onPauseOrDispose {}
    }

    return CameraPermission(granted) {
        askedByPlayer = true
        launcher.launch(Manifest.permission.CAMERA)
    }
}
