package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.domain.matching.CoachMatch
import com.miprofe.app.domain.model.CoachSearchResult
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeSurface

/**
 * El coach a pantalla completa. Su personaje crece desde la cara de la fila ([face]) hasta la cabecera
 * y al volver regresa; la lista de atrás no se mueve.
 */
@Composable
internal fun CoachScreen(
    res: CoachSearchResult,
    match: CoachMatch,
    showDistance: Boolean,
    compared: Boolean,
    canCompare: Boolean,
    face: Rect?,
    onContact: () -> Unit,
    onCompare: () -> Unit,
    onDismiss: () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    GrowScreen(onDismiss = onDismiss, enterMs = 380, exitMs = 320, easing = EmilInOut) { progress, close ->
        val light = MiProfeSurface.luminance() > .5f
        DialogBars(darkStatusIcons = true, darkNavigationIcons = light)
        var figure by remember { mutableStateOf<Rect?>(null) }
        val grows = !reduceMotion && face != null
        Box(Modifier.fillMaxSize().graphicsLayer { if (!grows) alpha = progress() }) {
            // El fondo y los textos aparecen; el personaje viaja aparte.
            val fade = Modifier.graphicsLayer { if (grows) alpha = progress() }
            Box(Modifier.fillMaxSize().then(fade).background(MiProfeSurface))
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Box(Modifier.fillMaxWidth()) {
                        Box(Modifier.matchParentSize().then(fade).background(MiProfeLime))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(top = 8.dp)
                                .height(230.dp)
                                .onGloballyPositioned { figure = it.boundsInWindow() }
                        ) {
                            AvatarFigure(
                                publicAvatar(res.user),
                                Stance.CADERA,
                                Modifier.fillMaxSize().graphicsLayer {
                                    val from = face ?: return@graphicsLayer
                                    val to = figure ?: return@graphicsLayer
                                    if (!grows) return@graphicsLayer
                                    val left = 1f - progress()
                                    // En la fila la figura mide 2,8 caras de alto y va corrida hacia abajo.
                                    val scale = 1f - left * (1f - from.height * 2.8f / size.height)
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = (from.center.x - to.center.x) * left
                                    translationY = (from.center.y + from.height * .74f - to.center.y) * left
                                }
                            )
                        }
                        IconButton(onClick = close, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(4.dp).then(fade)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = MiProfeOnLime)
                        }
                    }
                    Column(fade.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column {
                            CoachName(res.user, MaterialTheme.typography.headlineSmall, res.profile.frase)
                            Text(
                                if (res.user.estadoVerificacion == VerificationStatus.VERIFICADO) "Revisamos su identidad y soportes."
                                else "Perfil nuevo. Aún no revisamos sus datos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MiProfeTextMuted
                            )
                        }
                        CoachSummary(res, match, showDistance)
                        Text("Horario, estudios y casos", style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                        CoachDetails(res.profile)
                    }
                }
                CoachActions(compared, canCompare, onContact, onCompare, fade.padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding())
            }
        }
    }
}
