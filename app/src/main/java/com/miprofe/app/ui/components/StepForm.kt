package com.miprofe.app.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeRaised
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted

/**
 * Formulario por pasos: arriba, campo lima con tramos, volver, el personaje y su globo;
 * abajo, una pregunta y el botón que espera lo necesario.
 */
@Composable
fun StepScreen(
    step: Int,
    titles: List<String>,
    speech: String,
    button: String,
    ready: Boolean,
    onNext: () -> Unit,
    /** null: en este paso no hay a dónde volver. */
    onBack: (() -> Unit)?,
    figure: @Composable (Modifier) -> Unit,
    /** El primer paso de una pantalla que se cierra lleva una X en vez de la flecha. */
    closes: Boolean = false,
    /** Con [fills], arriba van esos tramos a medio llenar en vez de uno por paso; [fillsLabel] los dice. */
    fills: List<Float>? = null,
    fillsLabel: String = "",
    /** La línea sobre el título de cada paso. */
    above: (Int) -> String? = { null },
    /** "Completar después", bajo el botón. */
    onLater: (() -> Unit)? = null,
    laterLabel: String = "Completar después",
    /** El botón y "Completar después" pesan igual. */
    evenLater: Boolean = false,
    content: @Composable ColumnScope.(Int) -> Unit
) {
    KeyboardResizes()
    val reduceMotion = rememberReduceMotion()
    BackHandler(enabled = onBack != null && !closes) { onBack?.invoke() }
    val density = LocalDensity.current
    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0
    BoxWithConstraints(Modifier.fillMaxSize().background(MiProfeSurface)) {
        // Con teclado o acostado no cabe el personaje: quedan el volver y los tramos.
        val compact = keyboardOpen || maxHeight < 500.dp
        val fieldHeight = (maxHeight * .32f).coerceIn(200.dp, 300.dp)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().background(MiProfeLime).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp)) {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    if (closes) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (closes) "Cerrar" else "Volver",
                                    tint = MiProfeOnLime
                                )
                            }
                        }
                    }
                    Row(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .semantics { contentDescription = if (fills == null) "Paso ${step + 1} de ${titles.size}" else fillsLabel },
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        (fills ?: List(titles.size) { if (it <= step) 1f else 0f }).forEach { filled ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MiProfeOnLime.copy(alpha = .2f))
                            ) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(filled).background(MiProfeOnLime))
                            }
                        }
                    }
                    Spacer(Modifier.width(48.dp))
                }
                if (!compact) {
                    Column(Modifier.fillMaxWidth().height(fieldHeight), horizontalAlignment = Alignment.CenterHorizontally) {
                        SpeechBubble(speech)
                        figure(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp))
                    }
                }
            }
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                    } else {
                        val side = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(260, easing = EmilEaseOut)) { side * it / 7 } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(160, easing = EmilEaseOut)) { -side * it / 7 } + fadeOut(tween(120)))
                    }.using(SizeTransform(clip = false))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "step"
            ) { current ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        above(current)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted) }
                        Text(
                            titles[current],
                            style = MaterialTheme.typography.headlineSmall,
                            color = MiProfeInk,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    content(current)
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (evenLater && onLater != null) {
                    SkipOr(button, ready, onLater, onNext)
                } else {
                    MiProfePrimaryButton(
                        text = button,
                        enabled = ready,
                        height = 52.dp,
                        onClick = onNext,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (onLater != null) {
                        TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(laterLabel, color = MiProfeInk)
                        }
                    }
                }
            }
        }
    }
}

/** Lo que dice el personaje, sobre la lima. */
@Composable
fun SpeechBubble(speech: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color.White,
        contentColor = MiProfeOnLime,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.padding(horizontal = 22.dp).semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Text(
            speech,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

/** El personaje de un formulario: cambia de pose con lo respondido y da un brinco. */
@Composable
fun StepFigure(style: AvatarStyle, stance: Stance, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val hop = remember { Animatable(0f) }
    var last by remember { mutableStateOf(stance) }
    LaunchedEffect(stance) {
        if (stance != last && !reduceMotion) {
            hop.animateTo(-10f, tween(140, easing = EmilEaseOut))
            hop.animateTo(0f, tween(160, easing = EmilInOut))
        }
        last = stance
    }
    AvatarStill(style, crop = null, modifier.graphicsLayer { translationY = hop.value * density }, stance)
}

/** Una respuesta que se toca: ícono, si tiene, y nombre. */
@Composable
fun OptionCard(label: String, icon: ImageVector?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MiProfeLime else MiProfeRaised)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 76.dp)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        val ink = if (selected) MiProfeOnLime else MiProfeInk
        icon?.let { Icon(it, contentDescription = null, tint = ink) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink, textAlign = TextAlign.Center)
    }
}

private var resizingScreens = 0
private var inputModeBefore = 0

/** Sin esto el teclado empuja toda la ventana y lo de arriba se sale de la pantalla. */
@Composable
fun KeyboardResizes() {
    val window = (LocalContext.current as? Activity)?.window ?: return
    DisposableEffect(window) {
        // En una transición conviven dos pantallas: el modo de antes vuelve cuando se va la última.
        if (resizingScreens++ == 0) inputModeBefore = window.attributes.softInputMode
        val resize = Runnable { window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) }
        resize.run()
        // Al recrearse la actividad, Android pone encima el modo de la ventana vieja: se vuelve a pedir después.
        window.decorView.post(resize)
        onDispose {
            window.decorView.removeCallbacks(resize)
            if (--resizingScreens == 0) window.setSoftInputMode(inputModeBefore)
        }
    }
}

/** "Completar después" y la otra salida, del mismo peso: lado a lado, o apiladas si el texto se cortaría. */
@Composable
private fun SkipOr(text: String, enabled: Boolean, onSkip: () -> Unit, onNext: () -> Unit) {
    val skip = "Completar después"
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Lo que queda para el texto en cada mitad, sin el margen del botón.
        val room = with(density) { ((maxWidth - 10.dp) / 2 - 28.dp).roundToPx() }
        val fits = listOf(skip, text).all { label ->
            // Ninguna palabra partida y, como mucho, las dos líneas que admite el botón.
            label.split(' ').all { measurer.measure(it, style).size.width <= room } &&
                !measurer.measure(label, style, maxLines = 2, constraints = Constraints(maxWidth = room)).hasVisualOverflow
        }
        val button: @Composable (String, Boolean, () -> Unit, Modifier) -> Unit = { label, on, click, modifier ->
            MiProfeSecondaryButton(text = label, enabled = on, height = 52.dp, modifier = modifier, onClick = click)
        }
        if (fits) {
            // Los dos del alto del que más líneas tenga.
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                button(skip, true, onSkip, Modifier.weight(1f).fillMaxHeight())
                button(text, enabled, onNext, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                button(text, enabled, onNext, Modifier.fillMaxWidth())
                button(skip, true, onSkip, Modifier.fillMaxWidth())
            }
        }
    }
}
