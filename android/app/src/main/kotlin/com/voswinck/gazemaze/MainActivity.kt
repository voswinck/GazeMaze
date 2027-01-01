package com.voswinck.gazemaze

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voswinck.gazemaze.ui.GameScreen
import com.voswinck.gazemaze.ui.GazeMazeTypography
import com.voswinck.gazemaze.ui.SplashScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        // Steering with the eyes leaves the screen untouched, so it must not time out mid-game.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(
                typography = GazeMazeTypography,
                colorScheme = darkColorScheme(
                    primary = Color(0xFF58B99A),
                    secondary = Color(0xFFF0C65A),
                    secondaryContainer = Color(0xFF513918),
                    onSecondaryContainer = Color(0xFFFFE7A0),
                    background = Color(0xFF100D12),
                    surface = Color(0xFF24232A),
                    surfaceVariant = Color(0xFF4B454D),
                    onPrimary = Color(0xFF00201A),
                    onSecondary = Color(0xFF211608),
                    onBackground = Color(0xFFF2DCAC),
                    onSurface = Color(0xFFE7D4A3),
                    onSurfaceVariant = Color(0xFFB9B79E),
                    outline = Color(0xFFB7792F)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showSplash by remember { mutableStateOf(true) }
                    var askForCameraOnOpen by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        delay(2_300)
                        showSplash = false
                        delay(1_100)
                        askForCameraOnOpen = true
                    }

                    Box(Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = !showSplash,
                            enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(1_100))
                        ) {
                            GameScreen(
                                viewModel = viewModel(),
                                askForCameraOnOpen = askForCameraOnOpen
                            )
                        }
                        AnimatedVisibility(
                            visible = showSplash,
                            exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(1_100))
                        ) {
                            SplashScreen()
                        }
                    }
                }
            }
        }
    }
}
