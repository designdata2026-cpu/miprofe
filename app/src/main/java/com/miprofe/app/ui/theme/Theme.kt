package com.miprofe.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miprofe.app.R

// Rampa neutra grafito: toda superficie, borde y texto sale de aquí.
val MiProfeInk = Color(0xFF171717)
val MiProfeInkRaised = Color(0xFF232325)
val MiProfeSurface = Color(0xFFFAFAFA)
val MiProfeCard = Color(0xFFFFFFFF)
val MiProfeRaised = Color(0xFFF4F4F5)
val MiProfeBorder = Color(0xFFE8E8EA)
val MiProfeTextSecondary = Color(0xFF525252)
val MiProfeTextMuted = Color(0xFF737373)

// Único acento: la lima del logo. Como texto sobre fondo claro se usa la versión oscura.
val MiProfeLime = Color(0xFF8CE000)
val MiProfeLimeText = Color(0xFF3F6B00)

// Azul reservado al personaje (camiseta del avatar), no se usa en la interfaz.
val MiProfeBlue = Color(0xFF0066FF)

// Semánticos: solo comunican estado.
val MiProfeSuccessBg = Color(0xFFE7F9D0)
val MiProfeSuccessFg = Color(0xFF245200)
val MiProfeWarnBg = Color(0xFFFFF4D6)
val MiProfeWarnFg = Color(0xFF7A5400)
val MiProfeErrorBg = Color(0xFFFFE4E6)
val MiProfeErrorFg = Color(0xFF9F1239)

private val MiProfeColorScheme = lightColorScheme(
    primary = MiProfeInk,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDEDEF),
    onPrimaryContainer = MiProfeInk,
    secondary = MiProfeInk,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDEDEF),
    onSecondaryContainer = MiProfeInk,
    tertiary = MiProfeLime,
    onTertiary = MiProfeInk,
    background = MiProfeSurface,
    onBackground = MiProfeInk,
    surface = MiProfeCard,
    onSurface = MiProfeInk,
    surfaceVariant = MiProfeRaised,
    onSurfaceVariant = MiProfeTextMuted,
    outline = MiProfeBorder,
    outlineVariant = MiProfeBorder
)

val MiProfeSans = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold)
)

// Para cifras y metadatos: precios, contadores, horas.
val MiProfeMono = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium)
)

private fun Typography.withFamily(f: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = f),
    displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f),
    headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f)
)

// Pesos 400/500/600. Cualquier Bold/ExtraBold del código cae al SemiBold más cercano.
private val MiProfeTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.1.sp)
).withFamily(MiProfeSans)

// Radio por tamaño: controles 8-10, tarjetas 14, paneles 18.
private val MiProfeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun MiProfeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MiProfeColorScheme,
        typography = MiProfeTypography,
        shapes = MiProfeShapes,
        content = content
    )
}
