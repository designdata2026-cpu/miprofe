package com.miprofe.app.ui.screens

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.R
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.LimeStatusBar
import com.miprofe.app.ui.components.Trainer
import com.miprofe.app.ui.components.rememberReduceMotion
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
import kotlinx.coroutines.delay

/**
 * Se ve lo que dure la carga real. Si pasa de medio segundo, el personaje levanta la barra
 * y cada parte que ya llegó ([partsDone] de 4) enciende un tramo.
 */
@Composable
fun SplashScreen(partsDone: Int, leaving: Boolean = false) {
    val reduceMotion = rememberReduceMotion()
    LimeStatusBar()
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500)
        slow = true
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Al salir el fondo toma la forma de las flechas del logo.
            .drawBehind {
                if (!leaving) drawRect(MiProfeLime)
                else drawPath(Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width * 1.3f, size.height / 2f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    lineTo(size.width * .3f, size.height / 2f)
                    close()
                }, MiProfeLime)
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // La versión clara del logo: el fondo es lima en los dos temas.
        Image(painterResource(R.drawable.logo_mi_profe), "Logo Mi Profe", Modifier.size(if (slow) 88.dp else 140.dp))
        AnimatedVisibility(
            visible = slow,
            enter = if (reduceMotion) fadeIn(tween(150)) else fadeIn(tween(240)) + slideInVertically(tween(420, easing = EmilEaseOut)) { it / 2 }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Trainer(Modifier.fillMaxWidth().height(340.dp))
                Text(
                    "Preparando tu entreno",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeOnLime
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { i ->
                        val fill by animateFloatAsState(if (i < partsDone) 1f else 0f, tween(300, easing = EmilEaseOut), label = "tramo")
                        Box(Modifier.width(44.dp).height(9.dp).clip(RoundedCornerShape(5.dp)).background(MiProfeOnLime.copy(alpha = .18f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(MiProfeOnLime))
                        }
                    }
                }
            }
        }
    }
}
