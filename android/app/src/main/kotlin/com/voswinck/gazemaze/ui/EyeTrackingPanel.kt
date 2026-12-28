package com.voswinck.gazemaze.ui

import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.voswinck.gazemaze.BoardFrame
import com.voswinck.gazemaze.TrackingStatus
import com.voswinck.gazemaze.Vec2
import com.voswinck.gazemaze.gaze.EyeTracker
import com.voswinck.gazemaze.gaze.GazeSample
import kotlinx.coroutines.flow.StateFlow

private class TrackingMessage(
    val title: String,
    val hint: String,
    val action: String? = null,
    val onAction: () -> Unit = {}
)

/** Shows what the camera sees, how the board is tilted, and what the player should do next. */
@Composable
fun EyeTrackingPanel(
    tracking: TrackingStatus,
    isCalibrated: Boolean,
    frame: StateFlow<BoardFrame>,
    onGaze: (GazeSample?) -> Unit,
    onTrackerFailure: () -> Unit,
    onRequestCamera: () -> Unit,
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val message = when (tracking) {
        TrackingStatus.CameraOff -> TrackingMessage(
            "Camera is off",
            "Allow the camera to steer with your eyes. Until then, drag on the board.",
            "Enable camera",
            onRequestCamera
        )
        TrackingStatus.Starting -> TrackingMessage(
            "Starting camera…",
            "You can already steer by dragging on the board."
        )
        TrackingStatus.Unavailable -> TrackingMessage(
            "Eye tracking unavailable",
            "Eye tracking could not start on this device. Drag on the board to steer."
        )
        TrackingStatus.NoFace -> TrackingMessage(
            "No face in view",
            "Hold the phone at eye level, about 30 cm away. Dragging on the board works too."
        )
        TrackingStatus.Tracking -> if (isCalibrated) {
            TrackingMessage(
                "Eye control is on",
                "Keep your head still and look where the ball should roll.",
                "Recalibrate",
                onCalibrate
            )
        } else {
            TrackingMessage(
                "Eyes found",
                "Calibrate once, then steer by looking left, right, up or down.",
                "Calibrate eyes",
                onCalibrate
            )
        }
    }
    val cameraRunning = tracking != TrackingStatus.CameraOff &&
        tracking != TrackingStatus.Unavailable

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 96.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF20313B)),
                contentAlignment = Alignment.Center
            ) {
                if (cameraRunning) {
                    EyeCameraPreview(onGaze, onTrackerFailure, Modifier.fillMaxSize())
                } else {
                    Icon(
                        Icons.Rounded.VideocamOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    message.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    message.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (message.action != null) {
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = message.onAction,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(message.action)
                    }
                }
            }
            TiltIndicator(frame, Modifier.size(56.dp))
        }
    }
}

/** Runs the eye tracker for as long as it is on screen and shows its camera picture. */
@Composable
private fun EyeCameraPreview(
    onGaze: (GazeSample?) -> Unit,
    onFailure: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnGaze by rememberUpdatedState(onGaze)
    val currentOnFailure by rememberUpdatedState(onFailure)
    val previewView = remember {
        PreviewView(context).apply {
            // A TextureView, unlike the default SurfaceView, respects the rounded clip.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    DisposableEffect(lifecycleOwner) {
        val tracker = EyeTracker(
            context = context,
            onGaze = { sample -> currentOnGaze(sample) },
            onFailure = { currentOnFailure() }
        )
        tracker.start(lifecycleOwner, previewView)
        onDispose { tracker.stop() }
    }
    AndroidView(factory = { previewView }, modifier = modifier)
}

/** A small joystick dial showing the direction and strength of the current tilt. */
@Composable
private fun TiltIndicator(frame: StateFlow<BoardFrame>, modifier: Modifier = Modifier) {
    val boardFrame = frame.collectAsState()
    val ringColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeColor = MaterialTheme.colorScheme.secondary

    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val knobRadius = radius * 0.2f
        val tilt = boardFrame.value.tilt
        drawCircle(
            ringColor.copy(alpha = 0.5f),
            radius - 1.dp.toPx(),
            style = Stroke(1.5.dp.toPx())
        )
        drawLine(
            ringColor.copy(alpha = 0.25f),
            Offset(center.x - radius, center.y),
            Offset(center.x + radius, center.y)
        )
        drawLine(
            ringColor.copy(alpha = 0.25f),
            Offset(center.x, center.y - radius),
            Offset(center.x, center.y + radius)
        )
        drawCircle(
            color = if (tilt == Vec2.Zero) ringColor else activeColor,
            radius = knobRadius,
            center = center + Offset(tilt.x, tilt.y) * (radius - knobRadius)
        )
    }
}
