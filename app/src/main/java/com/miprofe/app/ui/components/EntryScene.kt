package com.miprofe.app.ui.components

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeSurface

/** Los dos personajes de ejemplo de la entrada. */
val SampleStudent = AvatarStyle(figura = "masculino")
val SampleCoach = AvatarStyle(figura = "femenino", pelo = "largo", colorPelo = "castaño", piel = "trigueña", ropa = "morado")

val EmilInOut = CubicBezierEasing(.77f, 0f, .175f, 1f)

private var limeScreens = 0

/** La cara de otra persona: su personaje en versión pública, sin medidas. */
fun publicAvatar(user: User?): AvatarStyle {
    if (user == null) return AvatarStyle(figura = "masculino")
    val saved = user.avatar
    if (saved != null && saved != AvatarStyle()) return saved
    val base = saved ?: legacyAvatarStyle(user.generoCuerpo).takeIf { it.figura != "neutro" }
        ?: AvatarStyle(figura = "masculino")
    return base.variedFor(user.id)
}

/** Sobre la lima los iconos de la barra van oscuros, también en tema oscuro. */
@Composable
fun LimeStatusBar() {
    val view = LocalView.current
    val lightTheme = MiProfeSurface.luminance() > .5f
    DisposableEffect(lightTheme) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        limeScreens++
        bars?.isAppearanceLightStatusBars = true
        onDispose { if (--limeScreens == 0) bars?.isAppearanceLightStatusBars = lightTheme }
    }
}

/** Entra desde [from] abajo, o desde [fromX] al lado, y aparece. Sin animaciones, solo se funde. */
fun Modifier.rise(delayMs: Int = 0, from: Dp = 12.dp, durationMs: Int = 240, fromX: Dp = 0.dp): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, if (reduceMotion) tween(150) else tween(durationMs, delayMs, EmilEaseOut))
    }
    graphicsLayer {
        alpha = progress.value
        if (!reduceMotion) {
            translationX = (1f - progress.value) * fromX.toPx()
            translationY = (1f - progress.value) * from.toPx()
        }
    }
}

/** Listas que ya entraron: al volver, sus tarjetas ya están. */
private val enteredLists = mutableSetOf<String>()

/** Las primeras seis tarjetas de [list] entran una por una, solo la primera vez. */
fun Modifier.enterOnce(list: String, index: Int): Modifier = composed {
    val first = remember { index < 6 && list !in enteredLists }
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(if (first) 0f else 1f) }
    LaunchedEffect(Unit) {
        enteredLists += list
        if (first) progress.animateTo(1f, if (reduceMotion) tween(150) else tween(280, index * 55, EmilEaseOut))
    }
    graphicsLayer {
        alpha = progress.value
        if (!reduceMotion) translationY = (1f - progress.value) * 18.dp.toPx()
    }
}

/** El campo lima con las flechas del logo; el contenido va debajo de la barra de estado. */
@Composable
fun LimeField(height: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    LimeStatusBar()
    val reduceMotion = rememberReduceMotion()
    val fill = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val arrows = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { fill.animateTo(1f, tween(420, easing = EmilEaseOut)) }
    LaunchedEffect(Unit) { arrows.animateTo(1f, tween(520, 120, EmilEaseOut)) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent { clipRect(top = size.height * (1f - fill.value)) { this@drawWithContent.drawContent() } }
            .background(MiProfeLime)
            .clipToBounds()
            .statusBarsPadding()
            .height(height)
    ) {
        Canvas(Modifier.align(Alignment.TopCenter).padding(top = height * .08f).size(width = height * .95f, height = height * .8f)) {
            val k = size.width / 120f
            fun chevron(x: Float, alpha: Float) {
                val path = Path().apply {
                    moveTo(x, 4f); lineTo(x + 40f, 50f); lineTo(x, 96f); lineTo(x + 26f, 96f)
                    lineTo(x + 66f, 50f); lineTo(x + 26f, 4f); close()
                }
                drawPath(path, Color.White, alpha = alpha * arrows.value)
            }
            val slide = (1f - arrows.value) * 60.dp.toPx()
            withTransform({
                translate(left = -slide)
                scale(k, k, androidx.compose.ui.geometry.Offset.Zero)
            }) {
                chevron(8f, .38f)
                chevron(52f, .19f)
            }
        }
        content()
    }
}

/** La cara del personaje en un círculo. */
@Composable
fun HeadCircle(style: AvatarStyle, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Color(0xFFF0F0F2)), contentAlignment = Alignment.Center) {
        AvatarStill(style, HeadCrop, Modifier.fillMaxSize())
    }
}
