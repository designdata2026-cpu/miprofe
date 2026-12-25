package com.miprofe.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.matching.Notice
import com.miprofe.app.domain.matching.NoticeKind
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelIcons
import com.miprofe.app.ui.screens.student.PersonRow
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * La campana del saludo. Se mece solo si llega un aviso con ella a la vista: lo que ya estaba
 * cuando se supo qué es nuevo ([ready]) no se anima.
 */
@Composable
internal fun NoticeBell(notices: List<Notice>, ready: Boolean, onClick: () -> Unit) {
    val newKeys = notices.filter { it.isNew }.map { it.key }.toSet()
    val reduceMotion = rememberReduceMotion()
    var known by remember { mutableStateOf<Set<String>?>(null) }
    val swing = remember { Animatable(0f) }
    val dot = remember { Animatable(1f) }
    LaunchedEffect(ready, newKeys) {
        if (!ready) return@LaunchedEffect
        val before = known
        known = newKeys
        swing.snapTo(0f)
        dot.snapTo(1f)
        if (before == null || (newKeys - before).isEmpty() || reduceMotion) return@LaunchedEffect
        if (before.isEmpty()) dot.snapTo(0f)
        launch { delay(120); dot.animateTo(1f, tween(260)) }
        swing.animateTo(0f, keyframes {
            durationMillis = 700
            18f at 117
            -15f at 233
            10f at 350
            -6f at 467
        })
    }
    val label = when (newKeys.size) {
        0 -> "Avisos"
        1 -> "Avisos, 1 nuevo"
        else -> "Avisos, ${newKeys.size} nuevos"
    }
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box {
            Icon(
                PanelIcons.Campana,
                contentDescription = null,
                tint = MiProfeInk,
                modifier = Modifier.size(26.dp).graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.1f)
                    rotationZ = swing.value
                }
            )
            if (newKeys.isNotEmpty()) {
                // El aro separa el punto de la campana, como en los contadores de la barra.
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(12.dp)
                        .graphicsLayer { scaleX = dot.value; scaleY = dot.value }
                        .background(MiProfeCard, CircleShape)
                        .padding(2.dp)
                        .background(MiProfeInk, CircleShape)
                )
            }
        }
    }
}

/** La hoja "Avisos"; [onClose] corre al cerrarla, de la forma que sea. */
@Composable
internal fun NoticesSheet(
    notices: List<Notice>,
    me: User,
    users: List<User>,
    onClose: () -> Unit,
    onOpen: (Notice) -> Unit
) {
    MiProfeSheet(onDismissRequest = onClose) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "Avisos",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MiProfeInk,
                modifier = Modifier.semantics { heading() }
            )
            if (notices.isEmpty()) CharacterEmptyState(ownAvatar(me), Stance.CADERA, "Nada nuevo por aquí")
            val (fresh, old) = notices.partition { it.isNew }
            listOf("Nuevos" to fresh, "Antes" to old).forEach { (title, group) ->
                if (group.isEmpty()) return@forEach
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MiProfeTextMuted,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() }
                )
                group.forEach { notice ->
                    val proposal = notice.proposal
                    if (proposal == null) {
                        Text(
                            "Ya revisamos tu reporte. Gracias por contarnos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MiProfeInk,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        val otherId = proposal.otherId(me.id)
                        val other = users.firstOrNull { it.id == otherId }
                            ?: User(id = otherId, nombre = proposal.otherName(me.id))
                        val what = if (proposal.contraofertaron.lastOrNull() == me.id) "contraoferta" else "propuesta"
                        PersonRow(
                            other,
                            when (notice.kind) {
                                NoticeKind.PROPUESTA -> "Te envió una propuesta"
                                NoticeKind.CONTRAOFERTA -> "Te hizo una contraoferta"
                                NoticeKind.ACEPTADA -> "Aceptó tu $what"
                                NoticeKind.RECHAZADA -> "No aceptó tu $what"
                                NoticeKind.TERMINADA -> "Terminó el entrenamiento"
                                NoticeKind.REPORTE -> ""
                            },
                            onClick = { close { onOpen(notice) } }
                        )
                    }
                }
            }
        }
    }
}
