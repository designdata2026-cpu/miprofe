package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.model.CatalogItem
import com.miprofe.app.domain.model.CoachProfile
import com.miprofe.app.domain.model.OpenRequest
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelIcons
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** Cómo se dice cada meta en el globo, la pose que la acompaña y su ícono. */
internal class Goal(val phrase: String, val stance: Stance, val path: String)

internal val Goals = mapOf(
    "perdida_grasa" to Goal("bajar grasa", Stance.LIBRE, "M12 3c1 3.5 5 5 5 10a5 5 0 0 1-10 0c0-2 1-3.2 2-4 .2 1.5.8 2.3 1.6 2.6C10.3 8.5 11 5.5 12 3"),
    "hipertrofia" to Goal("ganar músculo", Stance.MANCUERNA, "M4 9v6M7 7v10M17 7v10M20 9v6M7 12h10"),
    "fuerza_maxima" to Goal("ser más fuerte", Stance.CRUZADO, "M5 20V11M12 20V4M19 20v-6"),
    "acondicionamiento_funcional" to Goal("estar en forma", Stance.FESTEJA, "M3 12h4l2.5-6 4.5 12 2.5-6H21"),
    "recomposicion_corporal" to Goal("recomponer mi cuerpo", Stance.MANCUERNA, "M12 4v16M7 20h10M5 7h14M5 7l-2.5 6h5zM19 7l-2.5 6h5z"),
    "rehabilitacion_fisica" to Goal("hacer rehabilitación", Stance.CADERA, "M8.5 4.5 19.5 15.5a2.8 2.8 0 0 1-4 4L4.5 8.5a2.8 2.8 0 0 1 4-4M10 12h.01M12 10h.01M12 14h.01M14 12h.01"),
    "iniciacion_principiantes" to Goal("empezar de cero", Stance.SALUDA, "M12 20v-8M12 12c0-4 2.5-6.5 7-6.5 0 4.5-2.5 6.5-7 6.5M12 15c0-3-2-5-6-5 0 3.5 2 5 6 5")
)

internal val ModalityPaths = mapOf(
    TrainingModality.PRESENCIAL to "M4 9v6M7 7v10M17 7v10M20 9v6M7 12h10",
    TrainingModality.DOMICILIO to "M4 11l8-7 8 7M6 10v10h12V10",
    TrainingModality.VIRTUAL to "M3 5h18v12H3zM9 21h6M12 17v4"
)

/** Las metas como tarjetas, con su ícono. */
@Composable
internal fun GoalCards(objetivos: List<CatalogItem>, selected: String, onPick: (String) -> Unit) {
    // Con letra grande, una por fila: en dos columnas se partían las palabras.
    val columns = if (LocalDensity.current.fontScale > 1.15f) 1 else 2
    objetivos.chunked(columns).forEach { row ->
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { item ->
                val icon = remember(item.key) { PanelIcons.stroke(Goals[item.key]?.path ?: Goals.getValue("hipertrofia").path) }
                OptionCard(item.label, icon, selected == item.key, Modifier.weight(1f).fillMaxHeight()) { onPick(item.key) }
            }
            if (row.size < columns) Spacer(Modifier.weight(1f))
        }
    }
}

/** El aviso en cuatro pasos: meta, lugar, horario y tope. Nada se publica sin tocar el último botón. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OpenRequestPublisher(
    avatar: AvatarStyle,
    defaultObjetivo: String,
    defaultZona: String,
    /** La disciplina que el alumno pidió; vacía, se sugiere la de la meta. */
    defaultEspecialidad: String,
    defaultHorario: String,
    defaultBudget: Int?,
    defaultModality: TrainingModality?,
    objetivos: List<CatalogItem>,
    especialidades: List<CatalogItem>,
    coaches: Collection<CoachProfile>,
    onClose: () -> Unit,
    onPublish: PublishRequest,
    editing: OpenRequest? = null
) {
    fun known(key: String?) = especialidades.firstOrNull { it.key == key }?.key
    fun suggested(goal: String) =
        known(Suggestions.goalBranches[goal]?.firstOrNull()) ?: especialidades.firstOrNull()?.key.orEmpty()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var objetivo by rememberSaveable { mutableStateOf(editing?.objetivo ?: defaultObjetivo) }
    var especialidad by rememberSaveable {
        mutableStateOf(known(editing?.especialidad ?: defaultEspecialidad) ?: suggested(editing?.objetivo ?: defaultObjetivo))
    }
    var specChosen by rememberSaveable { mutableStateOf(editing == null && known(defaultEspecialidad) != null) }
    var pickingSpec by rememberSaveable { mutableStateOf(false) }
    var zona by rememberSaveable { mutableStateOf(editing?.zona?.ifBlank { null } ?: defaultZona) }
    var pickingZone by rememberSaveable { mutableStateOf(false) }
    var modalidad by rememberSaveable { mutableStateOf(editing?.modalidad ?: defaultModality ?: TrainingModality.PRESENCIAL) }
    // Al editar, las horas van como estaban; en un aviso nuevo cada franja arranca en una hora.
    val before = editing?.horario.orEmpty()
    val initialBlocks = remember { if (editing == null) newScheduleBlocks(defaultHorario) else scheduleBlocks(before) }
    var blocks by rememberSaveable(stateSaver = BlocksSaver) { mutableStateOf(initialBlocks) }
    // Sin tocar las horas, un aviso viejo conserva su texto tal cual.
    val kept = before.isNotBlank() && blocks == initialBlocks
    var presupuestoText by rememberSaveable { mutableStateOf((editing?.presupuestoCop ?: defaultBudget)?.toString().orEmpty()) }
    var descripcion by rememberSaveable { mutableStateOf(editing?.descripcion.orEmpty()) }
    var sent by remember { mutableStateOf(false) }

    val virtual = modalidad == TrainingModality.VIRTUAL
    val zone = if (virtual) "" else zona
    val price = presupuestoText.toIntOrNull() ?: 0
    val goal = Goals[objetivo]
    val horario = if (kept) before else if (blocks.complete()) blocks.write() else ""

    val speech = if (step == 0 && objetivo.isBlank()) "Cuéntame qué buscas y te ayudo a pedirlo" else buildString {
        append("Busco ")
        append(goal?.phrase ?: objetivos.firstOrNull { it.key == objetivo }?.label?.lowercase() ?: "coach")
        if (step >= 1) {
            if (virtual) append(" por videollamada")
            else {
                if (modalidad == TrainingModality.DOMICILIO) append(" a domicilio")
                if (zona.isNotBlank()) append(" en $zona")
            }
        }
        if (step >= 2 && horario.isNotBlank()) append(", " + Schedule.show(horario).replaceFirstChar { it.lowercase() })
        if (step >= 3 && price > 0) append(", hasta ${formatCopShort(price)}")
    }
    val ready = when (step) {
        0 -> objetivo.isNotBlank()
        1 -> virtual || zona.isNotBlank()
        2 -> kept || blocks.complete()
        else -> price > 0
    }

    StepScreen(
        step = step,
        titles = listOf("¿Qué quieres lograr?", "¿Dónde quieres entrenar?", "¿Cuándo puedes?", "¿Hasta cuánto por sesión?"),
        speech = speech,
        button = when {
            step < 3 -> "Seguir"
            editing == null -> "Publicar aviso"
            else -> "Guardar cambios"
        },
        ready = ready,
        onNext = {
            if (step < 3) step++
            else if (!sent) {
                sent = true
                onPublish(
                    objetivo,
                    especialidad,
                    zone,
                    horario,
                    price,
                    modalidad,
                    descripcion.ifBlank { "Busco coach de gimnasio" + if (zone.isBlank()) "" else " en $zone" }
                )
            }
        },
        onBack = { if (step > 0) step-- else onClose() },
        closes = step == 0,
        figure = { StepFigure(avatar, goal?.stance ?: Stance.SALUDA, it) }
    ) { current ->
        when (current) {
            0 -> {
                // La sugerencia va primero: bajo las siete tarjetas no se veía.
                if (objetivo.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Se lo mostramos a los profes de " +
                                especialidades.firstOrNull { it.key == especialidad }?.label?.lowercase().orEmpty() + ".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MiProfeTextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { pickingSpec = !pickingSpec }) { Text("Cambiar", color = MiProfeInk) }
                    }
                    if (pickingSpec) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            especialidades.forEach { item ->
                                FilterChip(
                                    selected = especialidad == item.key,
                                    onClick = {
                                        especialidad = item.key
                                        specChosen = true
                                    },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }
                }
                GoalCards(objetivos, objetivo) {
                    objetivo = it
                    if (!specChosen) especialidad = suggested(it)
                }
            }
            1 -> {
                TrainingModality.entries.forEach { mode ->
                    val icon = remember(mode) { PanelIcons.stroke(ModalityPaths.getValue(mode)) }
                    OptionCard(mode.label, icon, modalidad == mode, Modifier.fillMaxWidth()) { modalidad = mode }
                }
                if (virtual) {
                    Text("Por videollamada no hace falta la zona.", style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)
                } else if (pickingZone || zona.isBlank()) {
                    ZonePicker(zona) {
                        zona = it.barrio
                        pickingZone = false
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MiProfeRaised).padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                            Text(zona, style = MaterialTheme.typography.titleMedium, color = MiProfeInk)
                            if (GymCatalogs.sameZone(zona, defaultZona)) {
                                Text("Es la zona de tu perfil", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                            }
                        }
                        TextButton(onClick = { pickingZone = true }) { Text("Cambiar", color = MiProfeInk) }
                    }
                }
            }
            2 -> {
                if (before.isNotBlank() && Schedule.parse(before) == null) {
                    Text(
                        "Tenías: «$before». Se conserva si no cambias las horas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
                ScheduleEditor(blocks = blocks, onChange = { blocks = it })
            }
            else -> {
                PriceStepper(value = presupuestoText, onChange = { presupuestoText = it }, error = null, attempt = 0, label = "COP")
                val rates = remember(coaches, zone, modalidad) { MatchingEngine.zoneRates(coaches, zone, modalidad) }
                rates?.let { (low, high) ->
                    Text(
                        "En tu zona cobran entre ${formatCopShort(low)} y ${formatCopShort(high)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                }
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Cuéntales algo más (opcional)") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Text(
                    "Tu teléfono y correo permanecen ocultos hasta que aceptes una oferta",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
        }
    }
}
