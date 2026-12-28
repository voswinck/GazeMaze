package com.voswinck.gazemaze

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voswinck.gazemaze.ui.GameScreen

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
                    GameScreen(viewModel = viewModel())
                }
            }
        }
    }
}
