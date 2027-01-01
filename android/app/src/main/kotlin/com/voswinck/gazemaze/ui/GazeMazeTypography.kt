package com.voswinck.gazemaze.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.voswinck.gazemaze.R

val MarcellusSc = FontFamily(
    Font(R.font.marcellus_sc_regular, FontWeight.Normal)
)

val AlegreyaSans = FontFamily(
    Font(R.font.alegreya_sans_regular, FontWeight.Normal),
    Font(R.font.alegreya_sans_medium, FontWeight.Medium),
    Font(R.font.alegreya_sans_bold, FontWeight.Bold)
)

private val MaterialTypography = Typography()

val GazeMazeTypography = Typography(
    displayLarge = MaterialTypography.displayLarge.copy(fontFamily = MarcellusSc),
    displayMedium = MaterialTypography.displayMedium.copy(fontFamily = MarcellusSc),
    displaySmall = MaterialTypography.displaySmall.copy(fontFamily = MarcellusSc),
    headlineLarge = MaterialTypography.headlineLarge.copy(fontFamily = MarcellusSc),
    headlineMedium = MaterialTypography.headlineMedium.copy(fontFamily = MarcellusSc),
    headlineSmall = MaterialTypography.headlineSmall.copy(fontFamily = MarcellusSc),
    titleLarge = MaterialTypography.titleLarge.copy(fontFamily = MarcellusSc),
    titleMedium = MaterialTypography.titleMedium.copy(fontFamily = MarcellusSc),
    titleSmall = MaterialTypography.titleSmall.copy(fontFamily = MarcellusSc),
    bodyLarge = MaterialTypography.bodyLarge.copy(fontFamily = AlegreyaSans),
    bodyMedium = MaterialTypography.bodyMedium.copy(fontFamily = AlegreyaSans),
    bodySmall = MaterialTypography.bodySmall.copy(fontFamily = AlegreyaSans),
    labelLarge = MaterialTypography.labelLarge.copy(fontFamily = AlegreyaSans),
    labelMedium = MaterialTypography.labelMedium.copy(fontFamily = AlegreyaSans),
    labelSmall = MaterialTypography.labelSmall.copy(fontFamily = AlegreyaSans)
)
