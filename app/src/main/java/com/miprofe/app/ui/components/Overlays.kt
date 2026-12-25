package com.miprofe.app.ui.components

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.Easing
import com.miprofe.app.ui.theme.MiProfeToast
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeErrorBg
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SCRIM_ALPHA = 0.5f
private const val FADE_MS = 150

/**
 * Diálogo propio: el fondo se oscurece con fundido y la tarjeta sube 8 dp mientras crece de 96 % a 100 %
 * (nace del centro, nunca de cero). Al cerrar sale más rápido de lo que entra.
 *
 * `close(then)` anima la salida y luego ejecuta `then`; úsalo en Cancelar y en Confirmar para que la
 * tarjeta no desaparezca de golpe. Con [dismissable] en false, ni atrás ni tocar fuera lo cierran.
 */
@Composable
fun MiProfeDialog(
    onDismissRequest: () -> Unit,
    fullHeight: Boolean = false,
    dismissable: Boolean = true,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    OverlayWindow(enterMs = 220, exitMs = 130) { progress, close ->
        val dismiss = { if (dismissable) close(onDismissRequest) }
        OverlayScrim(progress, dismiss) {
            Box(
                modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .then(if (fullHeight) Modifier.fillMaxHeight() else Modifier)
                        .graphicsLayer {
                            val p = progress()
                            alpha = p
                            if (!reduceMotion) {
                                val s = 0.96f + 0.04f * p
                                scaleX = s
                                scaleY = s
                                translationY = (1f - p) * 8.dp.toPx()
                            }
                        }
                        .swallowClicks(),
                    shape = RoundedCornerShape(18.dp),
                    color = MiProfeCard,
                    border = BorderStroke(1.dp, MiProfeBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        content(close)
                    }
                }
            }
        }
    }
}

/**
 * Hoja inferior: sube en 320 ms y baja en 220. Se cierra con atrás, tocando fuera o arrastrándola
 * hacia abajo. `close(then)` la baja antes de ejecutar `then`.
 */
@Composable
fun MiProfeSheet(
    onDismissRequest: () -> Unit,
    /** En false, el gesto de cerrar se queda quieto: quien lo pone avisa lo que falta. */
    canClose: () -> Boolean = { true },
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    var drag by remember { mutableFloatStateOf(0f) }
    val dismissDistance = with(LocalDensity.current) { 96.dp.toPx() }
    OverlayWindow(enterMs = 320, exitMs = 220) { progress, close ->
        val dismiss = { if (canClose()) close(onDismissRequest) else drag = 0f }
        OverlayScrim(progress, dismiss) {
            Box(
                modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(top = 24.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (reduceMotion) alpha = progress()
                            // Parte desde donde la dejó el dedo.
                            else translationY = drag + (1f - progress()) * (size.height - drag)
                        }
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) },
                            onDragStopped = { velocity ->
                                if (drag > dismissDistance || velocity > 1200f) dismiss() else drag = 0f
                            }
                        )
                        .swallowClicks(),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    color = MiProfeCard
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(vertical = 12.dp)
                                .size(width = 36.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MiProfeTextMuted.copy(alpha = 0.35f))
                        )
                        content(close)
                    }
                }
            }
        }
    }
}

/**
 * Pantalla completa sobre la actual; [content] decide cómo se ve con el progreso 0..1.
 * Al girar el celular ya está abierta: no vuelve a entrar.
 */
@Composable
fun GrowScreen(
    onDismiss: () -> Unit,
    enterMs: Int,
    exitMs: Int,
    easing: Easing = EmilEaseOut,
    content: @Composable (progress: () -> Float, close: () -> Unit) -> Unit
) {
    var entered by rememberSaveable { mutableStateOf(false) }
    OverlayWindow(enterMs, exitMs, easing, startAt = if (entered) 1f else 0f) { progress, close ->
        val back = LocalOverlayBack.current
        SideEffect {
            entered = true
            back?.value = { close(onDismiss) }
        }
        content(progress) { close(onDismiss) }
    }
}

/** Ventana a pantalla completa con un progreso 0..1 que anima la entrada y la salida. */
@Composable
private fun OverlayWindow(
    enterMs: Int,
    exitMs: Int,
    easing: Easing = EmilEaseOut,
    startAt: Float = 0f,
    content: @Composable (progress: () -> Float, close: (then: () -> Unit) -> Unit) -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(startAt) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (reduceMotion) FADE_MS else enterMs, easing = easing))
    }

    val close: (() -> Unit) -> Unit = { then ->
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(if (reduceMotion) FADE_MS else exitMs, easing = easing))
                then()
            }
        }
    }
    val back = remember { mutableStateOf({}) }

    Dialog(
        onDismissRequest = { back.value() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        FullScreenDialogWindow()
        CompositionLocalProvider(LocalOverlayBack provides back) {
            content({ progress.value }, close)
        }
    }
}

/** Dentro de un Dialog: ocupa toda la pantalla, sin velo ni animación del sistema. */
@Composable
internal fun FullScreenDialogWindow() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
        window?.setDimAmount(0f)
        window?.setWindowAnimations(-1)
        // Sin esto el diálogo arranca bajo la barra de estado y deja una franja sin oscurecer.
        window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window?.setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        // Sin esto el sistema pinta de negro las barras al cambiar de tema con la ventana abierta.
        window?.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        @Suppress("DEPRECATION")
        window?.run {
            statusBarColor = android.graphics.Color.TRANSPARENT
            navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        // Y la ventana puede quedar encogida entre las barras: que no las esquive.
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply { fitInsetsTypes = 0 }
        }
    }
}

/** Lo que hace el botón atrás; lo fija el velo, que es quien sabe si se puede cerrar. */
private val LocalOverlayBack = staticCompositionLocalOf<MutableState<() -> Unit>?> { null }

@Composable
private fun OverlayScrim(progress: () -> Float, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val back = LocalOverlayBack.current
    SideEffect { back?.value = onDismiss }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = SCRIM_ALPHA * progress())) }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
    ) {
        content()
    }
}

/** Los toques sobre la tarjeta no llegan al velo. */
@Composable
private fun Modifier.swallowClicks() =
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }

/**
 * Aviso temporal propio (reemplaza al SnackbarHost de Material, que crece desde 80 %): entra
 * deslizándose desde abajo, sale más rápido y se cierra al tocarlo. Sigue usando `SnackbarHostState`
 * para encolar mensajes.
 */
@Composable
fun MiProfeToastHost(
    hostState: SnackbarHostState,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val current = hostState.currentSnackbarData
    var last by remember { mutableStateOf(current) }
    if (current != null) last = current

    LaunchedEffect(current) {
        current?.let {
            delay(if (it.visuals.duration == SnackbarDuration.Long) 7000L else 3500L)
            it.dismiss()
        }
    }

    val reduceMotion = rememberReduceMotion()
    Box(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = current != null,
            enter = if (reduceMotion) fadeIn(tween(FADE_MS)) else
                slideInVertically(tween(240, easing = EmilEaseOut)) { it / 2 } +
                    fadeIn(tween(180, easing = EmilEaseOut)),
            exit = if (reduceMotion) fadeOut(tween(FADE_MS)) else
                slideOutVertically(tween(140, easing = EmilEaseOut)) { it / 3 } +
                    fadeOut(tween(120, easing = EmilEaseOut))
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { current?.dismiss() },
                color = if (isError) MiProfeErrorBg else MiProfeToast,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (isError) MiProfeErrorFg else MiProfeLime,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = (current ?: last)?.visuals?.message.orEmpty(),
                        color = if (isError) MiProfeErrorFg else Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
