package com.miprofe.app.ui.components

import androidx.compose.foundation.selection.selectable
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
    check(dayDescription("LUN", 0) == "Lunes" && dayDescription("MIE", 2) == "Miércoles, 2 franjas")
    check(GymCatalogs.diasSemana.all { it in DayNames })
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
        DayCircles(
            lit = { it in days },
            touch = { day ->
                Modifier.toggleable(value = day in days, role = Role.Checkbox) {
                    days = if (day in days) days - day else days + day
                    onChange(product(days, hours))
                }
            },
            describe = { DayNames.getValue(it) }
        )
        HourChips(selected = { it in hours }) { hour ->
            hours = if (hour in hours) hours - hour else hours + hour
            onChange(product(days, hours))
        }
        if (days.isNotEmpty() && hours.isEmpty()) {
            Text("Falta la franja", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
        }
        TextButton(onClick = { byDay = true }) { Text("Cambiar por día", color = MiProfeInk) }
    }
}

/** Un día a la vez, cada uno con sus franjas. */
@Composable
fun ScheduleMatrixPicker(selectedSlots: Set<Pair<String, String>>, onToggleSlot: (String, String) -> Unit) {
    var activeDay by rememberSaveable { mutableStateOf(GymCatalogs.diasSemana.first()) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DayCircles(
            lit = { it == activeDay },
            touch = { day -> Modifier.selectable(selected = day == activeDay, role = Role.RadioButton) { activeDay = day } },
            describe = { day -> dayDescription(day, selectedSlots.count { it.first == day }) },
            dot = { day -> selectedSlots.any { it.first == day } }
        )
        Text(DayNames.getValue(activeDay), style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
        HourChips(selected = { activeDay to it in selectedSlots }) { onToggleSlot(activeDay, it) }
    }
}

private fun dayDescription(day: String, count: Int): String = DayNames.getValue(day) + when (count) {
    0 -> ""
    1 -> ", 1 franja"
    else -> ", $count franjas"
}

/** Los siete días en una fila, con la letra de cada uno. */
@Composable
private fun DayCircles(
    lit: (String) -> Boolean,
    touch: (String) -> Modifier,
    describe: (String) -> String,
    dot: (String) -> Boolean = { false }
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GymCatalogs.diasSemana.forEach { day ->
            val on = lit(day)
            val color = if (on) MiProfeOnLime else MiProfeInk
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (on) MiProfeLime else MiProfeRaised)
                    .then(touch(day))
                    .semantics { contentDescription = describe(day) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Miércoles también empieza por M, como en cualquier calendario.
                Text(day.take(1), fontWeight = FontWeight.SemiBold, color = color)
                if (dot(day)) Box(Modifier.size(5.dp).clip(CircleShape).background(color))
            }
        }
    }
}

/** Las cuatro franjas a la vista. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HourChips(selected: (String) -> Boolean, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GymCatalogs.franjasHorarias.forEach { hour ->
            FilterChip(
                selected = selected(hour),
                onClick = { onToggle(hour) },
                label = { Text(Schedule.show("LUN $hour").substringAfter(", "), textAlign = TextAlign.Center) }
            )
        }
    }
}
