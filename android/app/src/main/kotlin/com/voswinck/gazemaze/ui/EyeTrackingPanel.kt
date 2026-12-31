package com.voswinck.gazemaze.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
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
                "Hold still. Look where the ball should roll.",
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

    AncientSurface(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(TempleStoneDark),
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
                    color = TempleGold,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val hint = buildAnnotatedString {
                    append(message.hint)
                    message.action?.let { action ->
                        pushStringAnnotation(ACTION_TAG, action)
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline
                            )
                        ) {
                            append("  ⚙️ $action")
                        }
                        pop()
                    }
                }
                ClickableText(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    onClick = { offset ->
                        if (hint.getStringAnnotations(ACTION_TAG, offset, offset).isNotEmpty()) {
                            message.onAction()
                        }
                    }
                )
            }
            TiltIndicator(frame, Modifier.size(40.dp))
        }

    }
}

private const val ACTION_TAG = "tracking_action"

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
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    DisposableEffect(lifecycleOwner) {
        val tracker = EyeTracker(
            context = context,
            onGaze = { sample -> currentOnGaze(sample) },
            onFailure = { currentOnFailure() },
            onPreview = { preview = it.asImageBitmap() }
        )
        tracker.start(lifecycleOwner)
        onDispose { tracker.stop() }
    }
    val phosphor = remember {
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.06f, 0.12f, 0.02f, 0f, 0f,
            0.30f, 0.59f, 0.11f, 0f, 12f,
            0.12f, 0.24f, 0.04f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )))
    }
    Canvas(modifier) {
        drawRect(Color(0xFF031409))
        preview?.let { image ->
            val destination = IntSize(size.width.toInt(), size.height.toInt())
            drawImage(
                image, dstSize = destination,
                colorFilter = phosphor, filterQuality = FilterQuality.None
            )
            // Offset a few narrow bands to suggest an imperfect analogue video link.
            for (fraction in listOf(0.23f, 0.68f)) {
                val y = size.height * fraction
                clipRect(top = y, bottom = y + 2.dp.toPx()) {
                    translate(left = 2.dp.toPx()) {
                        drawImage(
                            image, dstSize = destination,
                            colorFilter = phosphor, filterQuality = FilterQuality.None
                        )
                    }
                }
            }
        }
        val scanline = 3.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawRect(
                Color.Black.copy(alpha = 0.4f),
                Offset(0f, y), Size(size.width, 1.dp.toPx())
            )
            y += scanline
        }
        drawRect(Brush.radialGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)),
            radius = size.minDimension * 0.7f
        ))
        val inset = 3.dp.toPx()
        val arm = 7.dp.toPx()
        for (x in listOf(inset, size.width - inset)) {
            for (edgeY in listOf(inset, size.height - inset)) {
                drawLine(
                    TemplePatina, Offset(x, edgeY),
                    Offset(x + if (x < center.x) arm else -arm, edgeY)
                )
                drawLine(
                    TemplePatina, Offset(x, edgeY),
                    Offset(x, edgeY + if (edgeY < center.y) arm else -arm)
                )
            }
        }
        drawLine(
            TemplePatina.copy(alpha = 0.6f),
            Offset(center.x - inset, center.y), Offset(center.x + inset, center.y)
        )
        drawLine(
            TemplePatina.copy(alpha = 0.6f),
            Offset(center.x, center.y - inset), Offset(center.x, center.y + inset)
        )
    }
}

/** A small joystick dial showing the direction and strength of the current tilt. */
@Composable
private fun TiltIndicator(frame: StateFlow<BoardFrame>, modifier: Modifier = Modifier) {
    val boardFrame = frame.collectAsState()
    val ringColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeColor = TempleGold

    Canvas(modifier) {
        val radius = size.minDimension / 2f
        val knobRadius = radius * 0.2f
        val tilt = boardFrame.value.tilt
        drawCircle(
            TempleBronze,
            radius - 1.dp.toPx(),
            style = Stroke(2.5.dp.toPx())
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
