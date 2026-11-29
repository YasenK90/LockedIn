package com.lockedin.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF2DD4BF)
val Amber = Color(0xFFF59E0B)
val Indigo = Color(0xFF818CF8)
val Red = Color(0xFFF87171)
val Bg = Color(0xFF0B0F14)
val Surface0 = Color(0xFF121923)
val Surface1 = Color(0xFF1A2330)
val OutlineC = Color(0xFF2A3444)
val TextPrimary = Color(0xFFE6EDF3)
val TextSecondary = Color(0xFF8B98A9)

private val DarkColors = darkColorScheme(
    primary = Teal,
    onPrimary = Color(0xFF04211E),
    secondary = Amber,
    onSecondary = Color(0xFF241703),
    tertiary = Indigo,
    error = Red,
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface0,
    onSurface = TextPrimary,
    surfaceVariant = Surface1,
    onSurfaceVariant = TextSecondary,
    outline = OutlineC,
    surfaceContainer = Surface0,
    surfaceContainerHigh = Surface1,
)

@Composable
fun LockedInTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = Typography(),
        content = content,
    )
}
