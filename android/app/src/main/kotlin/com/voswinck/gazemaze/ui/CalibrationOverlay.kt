package com.voswinck.gazemaze.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.voswinck.gazemaze.CalibrationUiState
import com.voswinck.gazemaze.gaze.CalibrationTarget

/**
 * Covers the screen and shows one dot at a time, in the middle and at each edge, for the
 * player to look at while the eye tracker learns how far their eyes travel.
 */
@Composable
fun CalibrationOverlay(state: CalibrationUiState, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Keeps touches away from the board underneath.
            .pointerInput(Unit) {}
            .systemBarsPadding()
    ) {
        AncientBackdrop()
        Column(
            modifier = Modifier
                .align(BiasAlignment(0f, -0.5f))
                .padding(horizontal = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val blinking = state.target == CalibrationTarget.Blink
            Text(
                if (blinking) "Now blink slowly" else "Look at the dot",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            if (state.eyesVisible) {
                Text(
                    if (blinking) {
                        "Close both eyes for a moment, then open them. Do this twice."
                    } else {
                        "Keep your head still and follow the dot with your eyes only."
                    },
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Can't see your eyes. Hold the phone at eye level, about 30 cm away.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${state.targetNumber} of ${state.targetCount}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .align(
                    when (state.target) {
                        CalibrationTarget.Centre, CalibrationTarget.Blink -> Alignment.Center
                        CalibrationTarget.Left -> Alignment.CenterStart
                        CalibrationTarget.Right -> Alignment.CenterEnd
                        CalibrationTarget.Up -> Alignment.TopCenter
                        CalibrationTarget.Down -> Alignment.BottomCenter
                    }
                )
                .size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 4.dp,
                trackColor = MaterialTheme.colorScheme.surface
            )
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary)
            )
        }

        TextButton(onClick = onCancel, modifier = Modifier.align(BiasAlignment(0f, 0.5f))) {
            Text("Cancel")
        }
    }
}
