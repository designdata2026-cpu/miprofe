package com.miprofe.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.components.AnimatedMiProfeLogo
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay

/**
 * Pantalla de entrada breve (1 s) con toque para omitir: logo, nombre y una línea.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, animationSpec = tween(durationMillis = 260, easing = EmilEaseOut))
        delay(740L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(32.dp)
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            AnimatedMiProfeLogo(size = 120.dp)
            Text(
                text = "Mi Profe",
                style = MaterialTheme.typography.headlineMedium,
                color = MiProfeInk
            )
            Text(
                text = "Coaches de gimnasio en el Valle de Aburrá",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeTextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
