package com.miprofe.app.ui.screens.onboarding

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import com.miprofe.app.ui.components.rememberReduceMotion
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.composed
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted

private val Pages = listOf(
    "Encuentra un profe que te sirva" to "Dices dónde, cuándo y hasta cuánto. Aquí salen los que encajan.",
    "Se ponen de acuerdo por aquí" to "Precio y horario quedan claros antes del primer entreno. Si das clases, los alumnos te escriben igual.",
    "Tus datos se abren cuando los dos aceptan" to "Antes nadie ve tu celular ni tu correo. Tus medidas no las ve nadie más."
)

/** Recorrido de primera vez: tres ideas, una por pantalla. */
@Composable
fun TourScreen(onDone: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = page > 0) { page-- }
    val last = page == Pages.lastIndex
    val (title, body) = Pages[page]

    val density = LocalDensity.current
    // La etiqueta más ancha de los lados: texto, icono y márgenes.
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
    val widestLabel = with(density) { measurer.measure("Lunes en la noche", labelStyle).size.width.toDp() } + 50.dp

    BoxWithConstraints(Modifier.fillMaxSize().background(MiProfeSurface)) {
        val usualHeight = minOf(390.dp, maxHeight * .52f)
        // Si las etiquetas no caben a los lados del personaje, o la letra es grande, van arriba.
        val big = density.fontScale > 1f || !sideLabelsFit(maxWidth, usualHeight, widestLabel)
        val fieldHeight = if (big) minOf(470.dp, maxHeight * .6f) else usualHeight
        // Así las etiquetas caben en dos filas también en las pantallas angostas.
        val sceneScale = minOf(density.fontScale, if (maxWidth < 360.dp) 1.2f else 1.4f)
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            LimeField(height = fieldHeight) {
                // En la ilustración la letra tiene tope; el título y el texto de abajo, no.
                CompositionLocalProvider(LocalDensity provides Density(density.density, sceneScale)) {
                    key(page) {
                        when (page) {
                            0 -> FindScene(big)
                            1 -> TalkScene(big)
                            else -> OpenScene(big)
                        }
                    }
                }
                if (!last) {
                    TextButton(onClick = onDone, modifier = Modifier.align(Alignment.TopEnd)) {
                        Text("Saltar", color = CardInk, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)) {
                key(page) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = MiProfeInk, modifier = Modifier.rise(from = 0.dp, durationMs = 280, fromX = 26.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted, modifier = Modifier.rise(50, 0.dp, 280, fromX = 26.dp))
                }
            }
            Row(
                Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = "Pantalla ${page + 1} de ${Pages.size}" },
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                repeat(Pages.size) { i ->
                    val width by animateDpAsState(if (i == page) 26.dp else 9.dp, tween(240, easing = EmilEaseOut), label = "punto")
                    Box(Modifier.size(width, 9.dp).clip(CircleShape).background(if (i == page) MiProfeInk else MiProfeBorder))
                }
            }
            MiProfePrimaryButton(
                text = if (last) "Empezar" else "Seguir",
                height = 52.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                onClick = { if (last) onDone() else page++ }
            )
        }
    }
}

/** El cuerpo ocupa 42 de las 244 unidades de alto del dibujo, a cada lado del centro. */
private fun sideLabelsFit(width: Dp, height: Dp, label: Dp): Boolean =
    width / 2 - (height - 70.dp) * .82f * (42f / 244f) - 10.dp >= label

fun tourSelfCheck() {
    check(!sideLabelsFit(412.dp, 390.dp, 170.dp))
    check(sideLabelsFit(600.dp, 390.dp, 170.dp))
}

private val CardInk = Color(0xFF171717)
private val CardMuted = Color(0xFF6B6B6B)

/** Etiqueta blanca sobre la lima, igual en los dos temas. */
@Composable
private fun Bubble(text: String, modifier: Modifier, icon: ImageVector? = null) {
    Surface(color = Color.White, contentColor = CardInk, shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Row(
            Modifier.padding(horizontal = if (LocalDensity.current.fontScale > 1f) 10.dp else 13.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon?.let { Icon(it, null, Modifier.size(17.dp)) }
            Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.FindScene(big: Boolean) {
    val figure: @Composable (Modifier) -> Unit = { AvatarFigure(SampleStudent, Stance.SALUDA, it.rise(60, 100.dp, 420)) }
    val place: @Composable (Modifier) -> Unit = { Bubble("Sabaneta", it.rise(360), Icons.Default.Place) }
    val time: @Composable (Modifier) -> Unit = { Bubble("Lunes en la noche", it.rise(530), Icons.Default.Schedule) }
    val price: @Composable (Modifier) -> Unit = { Bubble("Hasta $70.000", it.rise(700), Icons.Default.Check) }
    val match: @Composable (Modifier) -> Unit = {
        Surface(
            color = Color.White,
            contentColor = CardInk,
            shape = RoundedCornerShape(18.dp),
            modifier = it.padding(14.dp).fillMaxWidth().rise(980, 80.dp, 280)
        ) {
            Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                HeadCircle(SampleCoach, 44.dp)
                Column(Modifier.weight(1f)) {
                    Text("Valentina Gómez", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Encaja en las tres, a 3,9 km", style = MaterialTheme.typography.bodySmall, color = CardMuted)
                }
            }
        }
    }

    if (big) {
        Column(Modifier.fillMaxSize().padding(top = 56.dp)) {
            // El precio antes que la hora: así las dos cortas comparten fila.
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                place(Modifier)
                price(Modifier)
                time(Modifier)
            }
            figure(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp))
            match(Modifier)
        }
        return
    }
    figure(Modifier.align(Alignment.BottomCenter).padding(bottom = 70.dp).fillMaxWidth().fillMaxHeight(.82f))
    place(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 24.dp))
    time(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp, top = 20.dp))
    price(Modifier.align(Alignment.CenterStart).padding(start = 10.dp, top = 96.dp))
    match(Modifier.align(Alignment.BottomCenter))
}

@Composable
private fun BoxScope.Duo(left: Stance, right: Stance, mouthOpen: Boolean, height: Float, first: Modifier, second: Modifier) {
    Row(Modifier.align(Alignment.BottomCenter).widthIn(max = 420.dp).fillMaxWidth().fillMaxHeight(height)) {
        AvatarFigure(SampleStudent, left, Modifier.weight(1f).fillMaxHeight().then(first), mouthOpen = mouthOpen)
        AvatarFigure(SampleCoach, right, Modifier.weight(1f).fillMaxHeight().then(second), mouthOpen = mouthOpen)
    }
}

/** Un salto y medio, una sola vez. */
private fun Modifier.jumpOnce(delayMs: Int): Modifier = composed {
    val reduceMotion = rememberReduceMotion()
    val up = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) up.animateTo(0f, keyframes {
            durationMillis = 700
            delayMillis = delayMs
            -26f at 175
            0f at 350
            -10f at 525
        })
    }
    graphicsLayer { translationY = up.value.dp.toPx() }
}

@Composable
private fun BoxScope.TalkScene(big: Boolean) {
    val question: @Composable (Modifier) -> Unit = { Bubble("¿Tienes libre el lunes?", it.rise(480)) }
    val answer: @Composable (Modifier) -> Unit = { Bubble("Sí, a las 6. Te queda en $40.000", it.rise(1050)) }
    val people: @Composable BoxScope.(Float) -> Unit = { height ->
        Duo(
            Stance.MANCUERNA, Stance.TABLA, mouthOpen = false, height = height,
            first = Modifier.rise(60, 0.dp, 420, fromX = (-120).dp),
            second = Modifier.rise(60, 0.dp, 420, fromX = 120.dp)
        )
    }

    if (big) {
        Column(Modifier.fillMaxSize().padding(top = 56.dp)) {
            question(Modifier.align(Alignment.Start).padding(start = 14.dp, end = 40.dp))
            answer(Modifier.align(Alignment.End).padding(start = 40.dp, end = 14.dp, top = 8.dp))
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) { people(1f) }
        }
        return
    }
    people(.68f)
    question(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 40.dp, end = 70.dp))
    answer(Modifier.align(Alignment.TopEnd).padding(start = 70.dp, top = 92.dp, end = 14.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.OpenScene(big: Boolean) {
    val people: @Composable BoxScope.(Float) -> Unit = { height ->
        Duo(
            Stance.FESTEJA, Stance.FESTEJA, mouthOpen = true, height = height,
            first = Modifier.rise(60, 100.dp, 420).jumpOnce(480),
            second = Modifier.rise(120, 100.dp, 420).jumpOnce(550)
        )
    }
    val contact: @Composable (Modifier) -> Unit = {
        Surface(
            color = Color.White,
            contentColor = CardInk,
            shape = RoundedCornerShape(18.dp),
            modifier = it.padding(14.dp).fillMaxWidth().rise(240, 80.dp, 320)
        ) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LockOpen, null, Modifier.size(18.dp))
                    Text("Se abre cuando los dos aceptan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf("Llamar" to Icons.Default.Call, "WhatsApp" to Icons.Default.Chat, "Correo" to Icons.Default.Email)
                        .forEachIndexed { i, (label, icon) ->
                            Row(Modifier.rise(520 + i * 80), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, Modifier.size(16.dp))
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                }
            }
        }
    }

    if (big) {
        // El aire de arriba deja saltar sin salirse.
        Column(Modifier.fillMaxSize().padding(top = 30.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth()) { people(1f) }
            contact(Modifier)
        }
        return
    }
    people(.9f)
    contact(Modifier.align(Alignment.BottomCenter))
}
