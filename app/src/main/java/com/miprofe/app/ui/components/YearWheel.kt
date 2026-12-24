package com.miprofe.app.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import java.time.Year
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val RowHeight = 44.dp
private const val SPIN_YEARS = 5

/** La fila que está en el centro, con decimales mientras se mueve. */
private fun LazyListState.position(rowPx: Float) = firstVisibleItemIndex + firstVisibleItemScrollOffset / rowPx

/**
 * Rueda de años: cinco a la vista y el del centro es el escogido.
 * [onPick] solo avisa lo que hace la persona; el giro de entrada ([spin]) no cuenta.
 */
@Composable
fun YearWheel(year: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier, spin: Boolean = false) {
    val now = Year.now().value
    val years = remember(now) { (now - 100..now).toList() }
    val start = years.indexOf(year).coerceAtLeast(0)
    val reduceMotion = rememberReduceMotion()
    var spun by rememberSaveable { mutableStateOf(!spin || reduceMotion) }
    val state = rememberLazyListState(if (spun) start else (start - SPIN_YEARS).coerceAtLeast(0))
    val rowPx = with(LocalDensity.current) { RowHeight.roundToPx().toFloat() }
    val center by remember { derivedStateOf { state.position(rowPx).roundToInt().coerceIn(0, years.lastIndex) } }
    val pick by rememberUpdatedState(onPick)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!spun) {
            state.animateScrollBy((start - state.position(rowPx)) * rowPx, tween(900, easing = EmilEaseOut))
            spun = true
        }
    }
    var dragged by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect { if (it is DragInteraction.Start) dragged = true }
    }
    LaunchedEffect(dragged) {
        if (dragged) snapshotFlow { center }.collect { pick(years[it]) }
    }

    fun choose(index: Int) {
        val target = index.coerceIn(0, years.lastIndex)
        spun = true
        pick(years[target])
        scope.launch { if (reduceMotion) state.scrollToItem(target) else state.animateScrollToItem(target) }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(RowHeight * 5)
            .clearAndSetSemantics {
                contentDescription = "Año de nacimiento"
                stateDescription = "${years[center]}"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    years[center].toFloat(), years.first().toFloat()..years.last().toFloat(), years.size - 2
                )
                setProgress { choose(years.indexOf(it.roundToInt().coerceIn(years.first(), years.last()))); true }
                onClick(label = "Escoger este año") { choose(center); true }
                customActions = listOf(
                    CustomAccessibilityAction("Subir un año") { choose(center + 1); true },
                    CustomAccessibilityAction("Bajar un año") { choose(center - 1); true }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(RowHeight)
                .background(MiProfeSuccessBg, RoundedCornerShape(12.dp))
                .border(1.5.dp, MiProfeLime, RoundedCornerShape(12.dp))
        )
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(vertical = RowHeight * 2),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            items(years.size, key = { years[it] }) { index ->
                val chosen = index == center
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(RowHeight)
                        .clickable(interactionSource = null, indication = null) { choose(index) }
                        .graphicsLayer {
                            val distance = index - state.position(rowPx)
                            val far = abs(distance).coerceAtMost(2.5f)
                            alpha = 1f - far * .3f
                            scaleX = 1f - far * .1f
                            scaleY = scaleX
                            if (!reduceMotion) rotationX = -distance.coerceIn(-2.5f, 2.5f) * 20f
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${years[index]}",
                        style = if (chosen) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                        color = MiProfeInk
                    )
                }
            }
        }
    }
}
