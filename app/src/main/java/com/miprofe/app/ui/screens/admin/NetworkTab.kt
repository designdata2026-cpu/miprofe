package com.miprofe.app.ui.screens.admin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.AdminBoard
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.ZoneCount
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeErrorBg
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** Una fila de lo pendiente. Sin [face] es un error de la app. */
internal class Pending(
    val title: String,
    val detail: String,
    val face: AvatarStyle?,
    val urgent: Boolean,
    val action: String,
    val open: () -> Unit
)

internal fun LazyListScope.networkTab(
    pendings: List<Pending>,
    adminAvatar: AvatarStyle?,
    onAccount: () -> Unit,
    coaches: Int,
    students: Int,
    sessions: Int,
    demand: List<Pair<String, Int>>,
    zones: List<ZoneCount>
) {
    item {
        val n = pendings.size
        val title = when (n) {
            0 -> "Red"
            1 -> "Una cosa por resolver"
            else -> "${AdminBoard.word(n).replaceFirstChar { it.uppercase() }} cosas por resolver"
        }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { TabTitle(title, "Lo más urgente va primero".takeIf { n > 0 }) }
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAccount)
                    .semantics { contentDescription = "Cuenta y sesión" },
                contentAlignment = Alignment.Center
            ) { HeadCircle(adminAvatar ?: AvatarStyle(), 44.dp) }
        }
    }
    if (pendings.isEmpty()) {
        item { CharacterEmptyState(avatar = adminAvatar, stance = Stance.FESTEJA, speech = "Todo en orden, no hay nada por revisar") }
    } else {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pendings.take(5).forEachIndexed { i, it -> Box(Modifier.enterOnce("red", i)) { PendingRow(it) } }
            }
        }
    }

    item {
        BlockTitle("La red hoy")
        Row(Modifier.fillMaxWidth()) {
            Figure(coaches, if (coaches == 1) "coach" else "coaches", Modifier.weight(1f))
            Figure(students, if (students == 1) "alumno" else "alumnos", Modifier.weight(1f))
            Figure(sessions, if (sessions == 1) "sesión acordada" else "sesiones acordadas", Modifier.weight(1f))
        }
    }

    if (demand.isNotEmpty()) {
        item {
            BlockTitle("Lo que más piden")
            val max = demand.maxOf { it.second }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                demand.forEach { (label, count) -> CountBar(label, count, max) }
            }
        }
    }

    if (zones.isNotEmpty()) {
        item {
            BlockTitle("Coaches y alumnos por zona")
            val max = zones.maxOf { maxOf(it.students, it.coaches) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Alumnos", style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
                    Text("Coaches", style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
                }
                zones.forEach { ZoneRow(it, max) }
                AdminBoard.zoneNote(zones)?.let { (title, detail) ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MiProfeRaised)
                            .padding(12.dp).semantics(mergeDescendants = true) {}
                    ) {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TabTitle(title: String, detail: String? = null) {
    Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MiProfeInk)
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted) }
    }
}

@Composable
internal fun BlockTitle(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.ExtraBold,
    color = MiProfeInk,
    modifier = Modifier.padding(top = 8.dp, bottom = 10.dp).semantics { heading() }
)

/** El círculo de un error, donde en una persona va su cara. */
@Composable
internal fun BugCircle() {
    Box(Modifier.size(46.dp).clip(CircleShape).background(MiProfeRaised), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.BugReport, contentDescription = null, tint = MiProfeInk)
    }
}

@Composable
private fun PendingRow(pending: Pending) {
    val ink = if (pending.urgent) MiProfeErrorFg else MiProfeInk
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (pending.urgent) MiProfeErrorBg else MiProfeCard)
            .clickable(role = Role.Button, onClickLabel = pending.action, onClick = pending.open)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        pending.face?.let { HeadCircle(it, 46.dp) } ?: BugCircle()
        Column(Modifier.weight(1f)) {
            Text(pending.title, style = MaterialTheme.typography.titleSmall, color = ink)
            Text(pending.detail, style = MaterialTheme.typography.bodySmall, color = ink)
        }
        Text(pending.action, style = MaterialTheme.typography.labelLarge, color = ink, modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun Figure(value: Int, label: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, color = MiProfeInk)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
    }
}

@Composable
private fun Bar(value: Int, max: Int, modifier: Modifier, alignment: Alignment = Alignment.CenterStart) {
    val target = if (max > 0) value.toFloat() / max else 0f
    val reduceMotion = rememberReduceMotion()
    // Crece solo la primera vez: al volver a la pestaña ya está llena.
    var grown by rememberSaveable { mutableStateOf(false) }
    val share = remember { Animatable(if (grown || reduceMotion) target else 0f) }
    LaunchedEffect(target) {
        grown = true
        if (reduceMotion) share.snapTo(target) else share.animateTo(target, tween(280, easing = EmilEaseOut))
    }
    Box(modifier.height(8.dp).clip(RoundedCornerShape(4.dp)).background(MiProfeRaised), contentAlignment = alignment) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(share.value).clip(RoundedCornerShape(4.dp)).background(MiProfeInk))
    }
}

/** Nombre arriba y barra abajo: así no se corta con letra grande. */
@Composable
internal fun CountBar(label: String, value: Int, max: Int) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk, modifier = Modifier.weight(1f))
            Text(value.toString(), style = MaterialTheme.typography.labelLarge, color = MiProfeInk)
        }
        Bar(value, max, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ZoneRow(zone: ZoneCount, max: Int) {
    val read = "${zone.name}: ${AdminBoard.count(zone.students, "alumno", "alumnos")}, ${AdminBoard.count(zone.coaches, "coach", "coaches")}"
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = read },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(zone.students.toString(), style = MaterialTheme.typography.labelLarge, color = MiProfeInk)
        Bar(zone.students, max, Modifier.weight(1f), Alignment.CenterEnd)
        Text(
            // El corte invisible deja partir "Laureles-Estadio" por el guion y no por la mitad.
            zone.name.replace("-", "-\u200B"),
            style = MaterialTheme.typography.bodySmall,
            color = MiProfeInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1.3f)
        )
        Bar(zone.coaches, max, Modifier.weight(1f))
        Text(zone.coaches.toString(), style = MaterialTheme.typography.labelLarge, color = MiProfeInk)
    }
}
