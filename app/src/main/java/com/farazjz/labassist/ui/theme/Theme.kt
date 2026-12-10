package com.farazjz.labassist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Clean clinical palette: white surfaces, teal primary, calm accents.
val Teal = Color(0xFF0E7490)
val TealDark = Color(0xFF0B5C71)
val TealContainer = Color(0xFFD5F0F5)
val InkText = Color(0xFF10202B)
val MutedText = Color(0xFF5B7083)
val LabBackground = Color(0xFFF4F9FA)
val CardWhite = Color(0xFFFFFFFF)
val GreenOk = Color(0xFF159A5B)
val AmberWarn = Color(0xFFD97706)
val OutlineGrey = Color(0xFFC9D8DE)
val DangerRed = Color(0xFFDC2626)

private val LabColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealDark,
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    background = LabBackground,
    onBackground = InkText,
    surface = CardWhite,
    onSurface = InkText,
    surfaceVariant = Color(0xFFE8F1F4),
    onSurfaceVariant = MutedText,
    outline = OutlineGrey,
    error = DangerRed,
    onError = Color.White
)

@Composable
fun LabAssistTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LabColors,
        typography = Typography(),
        content = content
    )
}
