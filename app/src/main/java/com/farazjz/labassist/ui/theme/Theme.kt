package com.farazjz.labassist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.farazjz.labassist.data.SettingsStore

// Clean clinical light palette: white surfaces, teal primary, calm accents.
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

// Dark bench palette: near-black teal surfaces, high-contrast timer text.
val DarkBackground = Color(0xFF0B1418)

private val LabColorsLight = lightColorScheme(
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

private val LabColorsDark = darkColorScheme(
    primary = Color(0xFF2CC5DC),
    onPrimary = Color(0xFF04252C),
    primaryContainer = Color(0xFF0C4A59),
    onPrimaryContainer = Color(0xFFB8ECF5),
    secondary = Color(0xFF7FB1F5),
    onSecondary = Color(0xFF0A1B33),
    background = DarkBackground,
    onBackground = Color(0xFFE6F1F4),
    surface = Color(0xFF101D24),
    onSurface = Color(0xFFE6F1F4),
    surfaceVariant = Color(0xFF1A2C34),
    onSurfaceVariant = Color(0xFF9DB5BF),
    outline = Color(0xFF2B414C),
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0A0A)
)

@Composable
fun LabAssistTheme(content: @Composable () -> Unit) {
    val dark by SettingsStore.darkTheme.collectAsState()
    MaterialTheme(
        colorScheme = if (dark) LabColorsDark else LabColorsLight,
        typography = Typography(),
        content = content
    )
}
