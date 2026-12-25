package com.miprofe.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.miprofe.app.data.local.DevicePrefs
import com.miprofe.app.domain.model.AvatarStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Quienes se turnan con el de la barra, uno por apertura, cada uno con su ejercicio. */
private class Athlete(val style: AvatarStyle, val stance: Stance, val step: Int)

private val Athletes = listOf(
    Athlete(AvatarStyle(figura = "femenino", pelo = "cola", colorPelo = "castaño", piel = "canela", prenda = "sinmangas", ropa = "morado", inferior = "licra", inferiorColor = "negro", tenis = "blanco"), Stance.CURL, 44),
    Athlete(AvatarStyle(pelo = "rapado", barba = "candado", piel = "profunda", prenda = "sinmangas", ropa = "naranja", inferior = "jogger", inferiorColor = "gris", tenis = "negro"), Stance.SENTADILLA, 40),
    Athlete(AvatarStyle(figura = "femenino", pelo = "trenza", colorPelo = "negro", piel = "oscura", prenda = "camiseta", ropa = "turquesa", inferior = "falda", inferiorColor = "juego", tenis = "blanco"), Stance.CUERDA, 34),
    Athlete(AvatarStyle(pelo = "copete", colorPelo = "cobrizo", piel = "clara", prenda = "mangalarga", ropa = "rojo", diseno = "franja", inferior = "short", inferiorColor = "noche", tenis = "rojo"), Stance.SALTO, 30),
    Athlete(AvatarStyle(figura = "femenino", pelo = "rizado", colorPelo = "rubio", piel = "trigueña", prenda = "sudadera", ropa = "gris", inferior = "jogger", inferiorColor = "juego", extras = listOf("cinta"), tenis = "lima"), Stance.PRESS, 44)
)

@Composable
fun Trainer(modifier: Modifier) {
    val context = LocalContext.current
    // Girar el celular no cambia de turno.
    val turn = rememberSaveable { DevicePrefs(context).run { turno.also { turno = it + 1 } } }
    val athlete = Athletes.getOrNull(turn % (Athletes.size + 1) - 1)
    if (athlete == null) Lifter(modifier) else Exercise(athlete, modifier)
}

@Composable
private fun Exercise(athlete: Athlete, modifier: Modifier) {
    val reduceMotion = rememberReduceMotion()
    val turns = athlete.stance == Stance.CUERDA
    val still = if (turns) 0f else 1f
    val t = remember { Animatable(if (reduceMotion) still else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect t.snapTo(still)
        while (true) {
            if (turns) {
                t.snapTo(0f)
                t.animateTo(1f, tween(14 * athlete.step, easing = LinearEasing))
            } else {
                t.animateTo(1f, tween(11 * athlete.step, easing = EaseInOutCubic))
                delay(110)
                t.animateTo(0f, tween(11 * athlete.step, easing = EaseInOutCubic))
                delay(70)
            }
        }
    }
    val k = t.value
    val hop = if (athlete.stance == Stance.SALTO) sin(k * PI.toFloat()) else 0f
    AvatarFigure(
        athlete.style, athlete.stance, modifier,
        angles = when (athlete.stance) {
            Stance.CURL -> floatArrayOf(14f, 4f + k * 134f, 14f, 138f - k * 134f)
            Stance.SALTO -> floatArrayOf(18f + k * 120f, 10f + k * 156f, 18f + k * 120f, 10f + k * 156f)
            Stance.PRESS -> floatArrayOf(92f + k * 52f, 172f + k * 4f, 92f + k * 52f, 172f + k * 4f)
            else -> null
        },
        move = when (athlete.stance) {
            Stance.SENTADILLA -> Move(baja = k)
            Stance.SALTO -> Move(abre = k, sube = hop)
            Stance.CUERDA -> Move(giro = k, sube = cos(k * 2f * PI.toFloat()).coerceAtLeast(0f))
            else -> Move()
        }
    )
}

@Composable
private fun Lifter(modifier: Modifier) {
    val reduceMotion = rememberReduceMotion()
    val lift = remember { Animatable(if (reduceMotion) 2f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        while (true) {
            lift.animateTo(1f, tween(400))
            delay(100)
            lift.animateTo(2f, tween(440))
            delay(250)
            lift.animateTo(0f, tween(500))
        }
    }
    AvatarFigure(SampleStudent, Stance.LEVANTA, modifier, angles = liftAngles(lift.value), mouthOpen = lift.value > 1.9f, plates = 3)
}
