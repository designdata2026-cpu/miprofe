package com.miprofe.app.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/** Dónde fue el último toque, para que una pantalla crezca desde el botón que la abrió. */
class TouchOrigin {
    var last: Offset? = null

    val modifier: Modifier = Modifier.pointerInput(this) {
        awaitEachGesture { last = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position }
    }
}

/** El contenido se descubre desde un recuadro del tamaño de un botón hasta llenar la pantalla. */
fun Modifier.growFrom(origin: Offset?, progress: () -> Float, reduceMotion: Boolean): Modifier = drawWithContent {
    val p = progress()
    if (reduceMotion || p >= 1f) {
        drawContent()
        return@drawWithContent
    }
    val at = origin ?: center
    val button = Rect(Offset(at.x - 90.dp.toPx(), at.y - 24.dp.toPx()), Size(180.dp.toPx(), 48.dp.toPx()))
    val shown = lerp(button, size.toRect(), p)
    val corner = CornerRadius(14.dp.toPx() * (1f - p))
    clipPath(Path().apply { addRoundRect(RoundRect(shown, corner)) }) { this@drawWithContent.drawContent() }
}

/** Color de los iconos de las barras dentro de un diálogo, que no lo hereda. */
@Composable
fun DialogBars(darkStatusIcons: Boolean, darkNavigationIcons: Boolean) {
    val view = LocalView.current
    SideEffect {
        (view.parent as? DialogWindowProvider)?.window?.let {
            val bars = WindowCompat.getInsetsController(it, view)
            bars.isAppearanceLightStatusBars = darkStatusIcons
            bars.isAppearanceLightNavigationBars = darkNavigationIcons
        }
    }
}
