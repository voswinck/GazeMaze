package com.voswinck.gazemaze.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voswinck.gazemaze.R

@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    var entered by remember { mutableStateOf(false) }
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 900),
        label = "splash-content-alpha"
    )

    LaunchedEffect(Unit) {
        entered = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TempleInk)
    ) {
        Box(Modifier.fillMaxSize().alpha(contentAlpha)) {
            Image(
                painter = painterResource(R.drawable.splash_art),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.48f),
                            0.18f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.92f)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, bottom = 52.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Gaze Maze",
                    color = Color(0xFFF4E4BD),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                    fontSize = 42.sp,
                    lineHeight = 48.sp,
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        shadow = Shadow(Color.Black, Offset(0f, 3f), 12f)
                    )
                )
                Text(
                    text = "Created by Till Voswinckel",
                    modifier = Modifier.padding(top = 8.dp),
                    color = Color(0xFFE0D9C6),
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 0.6.sp,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        shadow = Shadow(Color.Black, Offset(0f, 2f), 8f)
                    )
                )
                Text(
                    text = "Idea by Christian Rothaar",
                    modifier = Modifier.padding(top = 7.dp),
                    color = Color(0xFFE0D9C6),
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 0.6.sp,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        shadow = Shadow(Color.Black, Offset(0f, 2f), 8f)
                    )
                )
            }
        }
    }
}
