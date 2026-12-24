package com.miprofe.app.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miprofe.app.R

enum class ThemeMode(val label: String) { SISTEMA("Sistema"), CLARO("Claro"), OSCURO("Oscuro") }

private var mode by mutableStateOf(ThemeMode.SISTEMA)
private var dark by mutableStateOf(false)

var Context.themeMode: ThemeMode
    get() = mode
    set(value) {
        mode = value
        getSharedPreferences("ajustes", Context.MODE_PRIVATE).edit().putString("tema", value.name).apply()
    }

fun Context.loadThemeMode() {
    val saved = getSharedPreferences("ajustes", Context.MODE_PRIVATE).getString("tema", null)
    mode = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SISTEMA
}

// Cada color se lee del estado del tema, así las pantallas se redibujan sin cambiar sus llamadas.
private fun tone(light: Long, night: Long) = Color(if (dark) night else light)

// Rampa neutra grafito: toda superficie, borde y texto sale de aquí.
val MiProfeInk get() = tone(0xFF171717, 0xFFF4F4F5)
val MiProfeOnInk get() = tone(0xFFFFFFFF, 0xFF171717)
val MiProfeSurface get() = tone(0xFFFAFAFA, 0xFF0E0E10)
val MiProfeCard get() = tone(0xFFFFFFFF, 0xFF17171A)
val MiProfeRaised get() = tone(0xFFF4F4F5, 0xFF222226)
val MiProfeBorder get() = tone(0xFFE8E8EA, 0xFF303035)
val MiProfeTextSecondary get() = tone(0xFF525252, 0xFFD4D4D8)
val MiProfeTextMuted get() = tone(0xFF6B6B6B, 0xFFA1A1AA)

// Fondos que son oscuros en los dos temas: el aviso flotante y el personaje.
val MiProfeToast get() = tone(0xFF171717, 0xFF2C2C31)
val MiProfeStage = Color(0xFF171717)

// El asa azul marino del logo no se ve sobre fondo oscuro.
val MiProfeLogo get() = if (dark) R.drawable.logo_mi_profe_oscuro else R.drawable.logo_mi_profe

// Único acento: la lima del logo. Como texto sobre fondo claro se usa la versión oscura.
val MiProfeLime = Color(0xFF8CE000)
/** La lima de la ropa del personaje: sobre un campo [MiProfeLime] se sigue viendo. */
val GearLime = Color(0xFF5C9C00)
val MiProfeOnLime = Color(0xFF171717)
val MiProfeLimeText get() = tone(0xFF3F6B00, 0xFF9EF01A)

// Azul reservado al personaje (camiseta del avatar), no se usa en la interfaz.
val MiProfeBlue = Color(0xFF0066FF)

// Semánticos: solo comunican estado.
val MiProfeSuccessBg get() = tone(0xFFE7F9D0, 0xFF1B2C0C)
val MiProfeSuccessFg get() = tone(0xFF245200, 0xFFA8E66B)
val MiProfeWarnBg get() = tone(0xFFFFF4D6, 0xFF2D2409)
val MiProfeWarnFg get() = tone(0xFF7A5400, 0xFFF5C451)
val MiProfeErrorBg get() = tone(0xFFFFE4E6, 0xFF34121B)
val MiProfeErrorFg get() = tone(0xFF9F1239, 0xFFFDA4AF)

private fun colorScheme(): ColorScheme {
    val base = if (dark) {
        darkColorScheme(
            surfaceContainerLowest = MiProfeSurface,
            surfaceContainerLow = MiProfeCard,
            surfaceContainer = MiProfeCard,
            surfaceContainerHigh = MiProfeRaised,
            surfaceContainerHighest = MiProfeRaised
        )
    } else {
        lightColorScheme()
    }
    val container = tone(0xFFEDEDEF, 0xFF2A2A2E)
    return base.copy(
        primary = MiProfeInk,
        onPrimary = MiProfeOnInk,
        primaryContainer = container,
        onPrimaryContainer = MiProfeInk,
        secondary = MiProfeInk,
        onSecondary = MiProfeOnInk,
        secondaryContainer = container,
        onSecondaryContainer = MiProfeInk,
        tertiary = MiProfeLime,
        onTertiary = MiProfeOnLime,
        background = MiProfeSurface,
        onBackground = MiProfeInk,
        surface = MiProfeCard,
        onSurface = MiProfeInk,
        surfaceVariant = MiProfeRaised,
        onSurfaceVariant = MiProfeTextMuted,
        outline = MiProfeBorder,
        outlineVariant = MiProfeBorder
    )
}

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
fun MiProfeTheme(content: @Composable (dark: Boolean) -> Unit) {
    val night = when (mode) {
        ThemeMode.SISTEMA -> isSystemInDarkTheme()
        ThemeMode.CLARO -> false
        ThemeMode.OSCURO -> true
    }
    dark = night
    // Las hojas de Material miran el tema del teléfono para los iconos de la barra: se les pasa el de la app.
    val config = Configuration(LocalConfiguration.current).apply {
        val bit = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or bit
    }
    MaterialTheme(
        colorScheme = colorScheme(),
        typography = MiProfeTypography,
        shapes = MiProfeShapes,
        content = { CompositionLocalProvider(LocalConfiguration provides config) { content(night) } }
    )
}
