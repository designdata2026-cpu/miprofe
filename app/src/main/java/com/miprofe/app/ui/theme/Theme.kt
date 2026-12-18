package com.miprofe.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MiProfeNavy = Color(0xFF0A1624)
val MiProfeNavyLight = Color(0xFF13263C)
val MiProfeBlue = Color(0xFF0066FF)
val MiProfeLime = Color(0xFF8CE000)
val MiProfeSurface = Color(0xFFF2F5FA)
val MiProfeCard = Color(0xFFFFFFFF)
val MiProfeTextMuted = Color(0xFF5B6B7F)
val MiProfeBorder = Color(0xFFDCE3EE)

private val MiProfeColorScheme = lightColorScheme(
    primary = MiProfeBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9FF),
    onPrimaryContainer = MiProfeNavy,
    secondary = MiProfeNavy,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5ECF6),
    onSecondaryContainer = MiProfeNavy,
    tertiary = MiProfeLime,
    onTertiary = MiProfeNavy,
    background = MiProfeSurface,
    onBackground = MiProfeNavy,
    surface = MiProfeCard,
    onSurface = MiProfeNavy,
    surfaceVariant = Color(0xFFEAEEF5),
    onSurfaceVariant = MiProfeTextMuted,
    outline = MiProfeBorder
)

private val MiProfeTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp
    )
)

@Composable
fun MiProfeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MiProfeColorScheme,
        typography = MiProfeTypography,
        content = content
    )
}
