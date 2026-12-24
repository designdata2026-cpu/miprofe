package com.miprofe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted

private val DayNames = mapOf(
    "LUN" to "Lunes", "MAR" to "Martes", "MIE" to "Miércoles", "JUE" to "Jueves", "VIE" to "Viernes", "SAB" to "Sábado", "DOM" to "Domingo"
)

private fun product(days: Set<String>, hours: Set<String>) =
    days.flatMap { day -> hours.map { day to it } }.toSet()

/** Si todos los días tienen las mismas franjas: se puede editar tocando cada cosa una vez. */
private fun uniform(slots: Set<Pair<String, String>>) =
    slots == product(slots.map { it.first }.toSet(), slots.map { it.second }.toSet())

/** Cómo queda el horario, en una frase. */
fun slotsSentence(slots: Set<Pair<String, String>>): String =
    Schedule.show(slots.sortedBy { it.second }.joinToString(", ") { "${it.first} ${it.second}" })

fun slotsSelfCheck() {
    check(uniform(emptySet()))
    check(uniform(setOf("LUN" to "a", "MIE" to "a")))
    check(!uniform(setOf("LUN" to "a", "MIE" to "b")))
    check(product(setOf("LUN"), emptySet()).isEmpty())
}

/** El personaje lee cómo queda el horario. */
@Composable
fun SlotsSpeaker(avatar: AvatarStyle, slots: Set<Pair<String, String>>) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MiProfeLime).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvatarStill(avatar, crop = null, Modifier.size(width = 56.dp, height = 96.dp), Stance.CADERA)
        Surface(color = Color.White, contentColor = MiProfeOnLime, shape = RoundedCornerShape(16.dp)) {
            Text(
                if (slots.isEmpty()) "Toca los días y las franjas" else slotsSentence(slots),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

/** Días y franjas se tocan una vez; con franjas distintas por día manda la matriz. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlotsEditor(slots: Set<Pair<String, String>>, onChange: (Set<Pair<String, String>>) -> Unit) {
    var byDay by rememberSaveable { mutableStateOf(!uniform(slots)) }
    // Se recuerdan aparte: un día sin franja todavía no forma ningún par.
    var days by rememberSaveable { mutableStateOf(slots.map { it.first }.toSet()) }
    var hours by rememberSaveable { mutableStateOf(slots.map { it.second }.toSet()) }

    if (byDay) {
        ScheduleMatrixPicker(
            selectedSlots = slots,
            onToggleSlot = { day, hour -> onChange(if (day to hour in slots) slots - (day to hour) else slots + (day to hour)) }
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GymCatalogs.diasSemana.forEach { day ->
                val on = day in days
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (on) MiProfeLime else MiProfeRaised)
                        .toggleable(value = on, role = Role.Checkbox) {
                            days = if (on) days - day else days + day
                            onChange(product(days, hours))
                        }
                        .semantics { contentDescription = DayNames[day] ?: day },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        // Miércoles también empieza por M, como en cualquier calendario.
                        day.take(1),
                        fontWeight = FontWeight.SemiBold,
                        color = if (on) MiProfeOnLime else MiProfeInk
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymCatalogs.franjasHorarias.forEach { hour ->
                val on = hour in hours
                FilterChip(
                    selected = on,
                    onClick = {
                        hours = if (on) hours - hour else hours + hour
                        onChange(product(days, hours))
                    },
                    label = { Text(Schedule.show("LUN $hour").substringAfter(", "), textAlign = TextAlign.Center) }
                )
            }
        }
        if (days.isNotEmpty() && hours.isEmpty()) {
            Text("Falta la franja", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
        }
        TextButton(onClick = { byDay = true }) { Text("Cambiar por día", color = MiProfeInk) }
    }
}
