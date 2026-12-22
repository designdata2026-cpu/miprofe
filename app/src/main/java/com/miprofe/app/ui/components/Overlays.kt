package com.miprofe.app.ui.components

import com.miprofe.app.ui.theme.MiProfeToast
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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

private const val SCRIM_ALPHA = 0.32f

/**
 * Diálogo propio: el fondo se oscurece con fundido y la tarjeta sube 8 dp mientras crece de 96 % a 100 %
 * (nace del centro, nunca de cero). Al cerrar sale más rápido de lo que entra.
 *
 * `close(then)` anima la salida y luego ejecuta `then`; úsalo en Cancelar y en Confirmar para que la
 * tarjeta no desaparezca de golpe.
 */
@Composable
fun MiProfeDialog(
    onDismissRequest: () -> Unit,
    fullHeight: Boolean = false,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = 220, easing = EmilEaseOut)) }

    val close: (() -> Unit) -> Unit = { then ->
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(durationMillis = 130, easing = EmilEaseOut))
                then()
            }
        }
    }

    Dialog(
        onDismissRequest = { close(onDismissRequest) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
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
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black.copy(alpha = SCRIM_ALPHA * progress.value)) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { close(onDismissRequest) }
                .systemBarsPadding()
                .imePadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .then(if (fullHeight) Modifier.fillMaxHeight() else Modifier)
                    .graphicsLayer {
                        val p = progress.value
                        val s = 0.96f + 0.04f * p
                        scaleX = s
                        scaleY = s
                        alpha = p
                        translationY = (1f - p) * 8.dp.toPx()
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { },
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

/**
 * Panel inferior con el mismo lenguaje que los diálogos. `close(then)` lo baja con su propia
 * animación antes de ejecutar `then`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiProfeSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: (() -> Unit) -> Unit = { then ->
        scope.launch { sheetState.hide() }.invokeOnCompletion { then() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MiProfeCard,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        scrimColor = Color.Black.copy(alpha = SCRIM_ALPHA),
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MiProfeTextMuted.copy(alpha = 0.35f))
            )
        }
    ) {
        content(close)
    }
}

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

    Box(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = current != null,
            enter = slideInVertically(tween(220, easing = EmilEaseOut)) { it / 2 } +
                fadeIn(tween(180, easing = EmilEaseOut)),
            exit = slideOutVertically(tween(140, easing = EmilEaseOut)) { it / 3 } +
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
