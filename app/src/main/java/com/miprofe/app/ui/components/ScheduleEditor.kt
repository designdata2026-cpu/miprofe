package com.miprofe.app.ui.components

import androidx.compose.runtime.saveable.listSaver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.Slot
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeOnInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** Unos días, una hora de inicio y cuánto dura. */
data class ScheduleBlock(val days: Set<String> = emptySet(), val start: Int = 18 * 60, val minutes: Int = 60)

val BlocksSaver = listSaver<List<ScheduleBlock>, String>(
    save = { blocks -> blocks.map { "${it.days.joinToString(",")}|${it.start}|${it.minutes}" } },
    restore = { saved ->
        saved.map { line ->
            val (days, start, minutes) = line.split("|")
            ScheduleBlock(days.split(",").filter { it.isNotEmpty() }.toSet(), start.toInt(), minutes.toInt())
        }
    }
)

private val DURATIONS = listOf(45 to "45 min", 60 to "1 h", 90 to "1 h 30", 120 to "2 h")
private val DAY_LABELS = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
private const val HALF_HOUR = 30
private const val EARLIEST = 5 * 60

/** Lo que ya traía el texto; el libre arranca con un bloque sin días. */
fun scheduleBlocks(text: String): List<ScheduleBlock> =
    Schedule.parse(text)?.groupBy { it.start to it.end }?.map { (hour, slots) ->
        ScheduleBlock(slots.map { it.day }.toSet(), hour.first, hour.second - hour.first)
    } ?: listOf(ScheduleBlock())

/** Para una propuesta nueva: una franja marcada dura varias horas, así que arranca en una. */
fun newScheduleBlocks(text: String): List<ScheduleBlock> =
    scheduleBlocks(text).map { block ->
        if (DURATIONS.any { it.first == block.minutes }) block else block.copy(minutes = 60)
    }

fun List<ScheduleBlock>.complete(): Boolean = all { it.days.isNotEmpty() }

fun List<ScheduleBlock>.write(): String = Schedule.write(
    flatMap { block -> block.days.map { Slot(it, block.start, minOf(block.start + block.minutes, 24 * 60)) } }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditor(blocks: List<ScheduleBlock>, onChange: (List<ScheduleBlock>) -> Unit, error: String? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEachIndexed { index, block ->
            fun set(new: ScheduleBlock) = onChange(blocks.mapIndexed { i, old -> if (i == index) new else old })
            Text(
                if (blocks.size > 1) "Horario ${index + 1}" else "Horario",
                style = MaterialTheme.typography.labelLarge,
                color = MiProfeInk
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Schedule.DAYS.forEachIndexed { i, day ->
                    FilterChip(
                        selected = day in block.days,
                        onClick = { set(block.copy(days = if (day in block.days) block.days - day else block.days + day)) },
                        label = { Text(DAY_LABELS[i]) },
                        colors = chosenChip()
                    )
                }
            }
            Text("Empieza", style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Step(Icons.Default.Remove, "Empezar media hora antes") {
                    set(block.copy(start = maxOf(block.start - HALF_HOUR, minOf(EARLIEST, block.start))))
                }
                Text(
                    Schedule.time(block.start),
                    style = MaterialTheme.typography.titleMedium,
                    color = MiProfeInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Step(Icons.Default.Add, "Empezar media hora después") {
                    set(block.copy(start = minOf(block.start + HALF_HOUR, 24 * 60 - block.minutes)))
                }
            }
            Text("Dura", style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DURATIONS.forEach { (minutes, label) ->
                    FilterChip(
                        selected = block.minutes == minutes,
                        onClick = { set(block.copy(minutes = minutes, start = minOf(block.start, 24 * 60 - minutes))) },
                        label = { Text(label) },
                        colors = chosenChip()
                    )
                }
            }
            if (blocks.size > 1) {
                TextButton(onClick = { onChange(blocks.filterIndexed { i, _ -> i != index }) }) {
                    Text("Quitar esta hora", color = MiProfeTextMuted)
                }
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { onChange(blocks + blocks.last().copy(days = emptySet())) }) {
            Text("Agregar otra hora", color = MiProfeInk)
        }
    }
}

/** Lo elegido va relleno: en un formulario el gris claro casi no se ve. */
@Composable
internal fun chosenChip() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MiProfeInk,
    selectedLabelColor = MiProfeOnInk
)

/** Precio por sesión: se escribe o se mueve de a $1.000. */
@Composable
fun PriceStepper(
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    attempt: Int,
    label: String = "Precio (COP)",
    /** Vacío, + o − arrancan aquí. */
    start: Int? = null
) {
    val amount = value.toIntOrNull() ?: 0
    fun move(to: Int) = onChange((start?.takeIf { value.isBlank() } ?: to).toString())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val top = Modifier.padding(top = 8.dp)
        Step(Icons.Default.Remove, "Bajar mil pesos", top) { move(maxOf(amount - 1000, 1000)) }
        ErrorTextField(
            value = value,
            onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
            label = label,
            error = error,
            attempt = attempt,
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Step(Icons.Default.Add, "Subir mil pesos", top) { move(amount + 1000) }
    }
}

@Composable
private fun Step(icon: ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        modifier = modifier.size(48.dp).semantics { contentDescription = description }
    ) {
        Icon(icon, contentDescription = null, tint = MiProfeInk)
    }
}
