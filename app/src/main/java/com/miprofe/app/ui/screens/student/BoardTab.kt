package com.miprofe.app.ui.screens.student

import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.domain.matching.Schedule
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal fun LazyListScope.boardTab(
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    coachPairs: List<Pair<User, CoachProfile>>,
    myOpenRequests: List<OpenRequest>,
    goTo: (StudentTab) -> Unit,
    onNewRequest: () -> Unit,
    onEdit: (OpenRequest) -> Unit,
    onClose: (OpenRequest) -> Unit,
    onContact: (CoachSearchResult) -> Unit
) {
    val open = myOpenRequests.filter { it.estado == OpenRequestStatus.ABIERTA }
    val closed = myOpenRequests - open.toSet()

    item {
        Column {
            Text(
                when (open.size) {
                    0 -> "Tablón"
                    1 -> "Tu aviso está abierto"
                    else -> "Tus avisos están abiertos"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MiProfeInk
            )
            Text(
                if (open.isEmpty()) "Aquí publicas lo que buscas" else "Los profes de tu zona lo ven y te escriben",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeTextMuted
            )
        }
    }
    if (myOpenRequests.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = ownAvatar(studentUser),
                stance = Stance.CADERA,
                speech = "Cuéntame qué buscas y los profes te escriben",
                actionLabel = "Publicar un aviso",
                onAction = onNewRequest
            )
        }
        return
    }

    items(open, key = { it.id }) { req ->
        NoticeCard(req, own = req.alumnoId == studentUser.id, onEdit = { onEdit(req) }, onClose = { onClose(req) })
    }

    val openIds = open.map { it.id }.toSet()
    val answers = state.proposals.filter { it.receptorId == studentUser.id && it.solicitudOrigenId in openIds }
    if (answers.isNotEmpty()) {
        item {
            Column {
                BoardHeading("Ya te respondieron")
                answers.forEach { answer ->
                    val coach = state.users.firstOrNull { it.id == answer.emisorId } ?: return@forEach
                    val status = if (answer.awaits(studentUser.id)) "espera tu respuesta"
                    else if (answer.estado == ProposalStatus.PENDIENTE) "enviaste un cambio"
                    else if (answer.terminada) "terminada"
                    else answer.estado.label.lowercase()
                    PersonRow(
                        coach,
                        "Propone ${formatCopShort(answer.ofertaTarifaCop)}, $status",
                        onClick = { goTo(StudentTab.BANDEJA) }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MiProfeTextMuted)
                    }
                }
            }
        }
    }

    if (open.isNotEmpty()) {
        val answered = answers.map { it.emisorId }.toSet()
        val fits = Suggestions.suggest(coachPairs, studentUser, profile, state.health).matches
            .filter { it.user.id !in answered }.take(3)
        if (fits.isNotEmpty()) {
            item {
                Column {
                    BoardHeading("También encajan")
                    fits.forEach { match ->
                        PersonRow(match.user, match.reason) {
                            MiProfeSecondaryButton(
                                text = "Escribirle",
                                height = 40.dp,
                                onClick = {
                                    onContact(coachResult(match.user, match.profile, studentUser, profile, profile.modalidadPreferida))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (closed.isNotEmpty()) {
        item {
            Column {
                BoardHeading("Avisos cerrados")
                closed.forEach {
                    Text(
                        "${GymCatalogs.objetivoLabel(it.objetivo)} · ${it.zona}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }

    item {
        MiProfePrimaryButton(
            text = "Publicar otro aviso",
            icon = Icons.Default.Add,
            onClick = onNewRequest,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BoardHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
}

/** El aviso como lo leen los profes, completo y en un bloque de color. */
@Composable
private fun NoticeCard(req: OpenRequest, own: Boolean, onEdit: () -> Unit, onClose: () -> Unit) {
    Surface(color = MiProfeLime, contentColor = MiProfeOnLime, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Busco profe para ${GymCatalogs.objetivoLabel(req.objetivo).lowercase()}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(req.descripcion, style = MaterialTheme.typography.bodyMedium)
            listOf(
                Icons.Default.LocationOn to listOf(req.zona, req.modalidad.label.lowercase()).filter { it.isNotBlank() }.joinToString(", "),
                Icons.Default.AccessTime to Schedule.show(req.horario),
                Icons.Default.Check to "Hasta ${formatCopShort(req.presupuestoCop)} por sesión",
                Icons.Default.FitnessCenter to GymCatalogs.especialidadLabel(req.especialidad)
            ).forEach { (icon, text) ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (own) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiProfePrimaryButton(
                        text = "Editar",
                        containerColor = MiProfeOnLime,
                        contentColor = MiProfeLime,
                        onClick = onEdit,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onClose,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MiProfeOnLime),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MiProfeOnLime),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Cerrar aviso", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}


private val BlocksSaver = listSaver<List<ScheduleBlock>, String>(
    save = { blocks -> blocks.map { "${it.days.joinToString(",")}|${it.start}|${it.minutes}" } },
    restore = { saved ->
        saved.map { line ->
            val (days, start, minutes) = line.split("|")
            ScheduleBlock(days.split(",").filter { it.isNotEmpty() }.toSet(), start.toInt(), minutes.toInt())
        }
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OpenRequestPublisher(
    defaultObjetivo: String,
    defaultZona: String,
    defaultEspecialidad: String,
    defaultHorario: String,
    defaultBudget: Int?,
    defaultModality: TrainingModality?,
    objetivos: List<CatalogItem>,
    especialidades: List<CatalogItem>,
    onPublish: (String, String, String, String, Int, TrainingModality, String) -> Unit,
    editing: OpenRequest? = null
) {
    var objetivo by rememberSaveable { mutableStateOf(editing?.objetivo ?: defaultObjetivo) }
    var especialidad by rememberSaveable { mutableStateOf(
        especialidades.firstOrNull { it.key == (editing?.especialidad ?: defaultEspecialidad) }?.key ?: especialidades.firstOrNull()?.key.orEmpty()
    ) }
    var zona by rememberSaveable { mutableStateOf(editing?.zona ?: defaultZona) }
    // Al editar, las horas van como estaban; en un aviso nuevo cada franja arranca en una hora.
    val before = editing?.horario.orEmpty()
    val initialBlocks = remember { if (editing == null) newScheduleBlocks(defaultHorario) else scheduleBlocks(before) }
    var blocks by rememberSaveable(stateSaver = BlocksSaver) { mutableStateOf(initialBlocks) }
    // Sin tocar las horas, un aviso viejo conserva su texto tal cual.
    val kept = before.isNotBlank() && blocks == initialBlocks
    var presupuestoText by rememberSaveable { mutableStateOf((editing?.presupuestoCop ?: defaultBudget)?.toString().orEmpty()) }
    var modalidad by rememberSaveable { mutableStateOf(editing?.modalidad ?: defaultModality ?: TrainingModality.PRESENCIAL) }
    var descripcion by rememberSaveable { mutableStateOf(editing?.descripcion.orEmpty()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Tu teléfono y correo permanecen ocultos hasta que aceptes una oferta",
            style = MaterialTheme.typography.bodySmall,
            color = MiProfeTextMuted
        )

        ChoiceGroup("¿Qué quieres lograr?", objetivos, { it.label }, { objetivo == it.key }) { objetivo = it.key }
        ChoiceGroup("Especialidad", especialidades, { it.label }, { especialidad == it.key }) { especialidad = it.key }
        ChoiceGroup("Zona", GymCatalogs.zonasValleAburra, { it.nombre }, { zona == it.nombre }) { zona = it.nombre }
        ChoiceGroup("Modalidad", TrainingModality.entries, { it.label }, { modalidad == it }) { modalidad = it }

        Text("¿Cuándo puedes?", style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
        if (before.isNotBlank() && Schedule.parse(before) == null) {
            Text(
                "Tenías: «$before». Se conserva si no cambias las horas.",
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted
            )
        }
        ScheduleEditor(blocks = blocks, onChange = { blocks = it })
        Text("Hasta cuánto por sesión", style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
        PriceStepper(
            value = presupuestoText,
            onChange = { presupuestoText = it },
            error = null,
            attempt = 0,
            label = "COP"
        )
        OutlinedTextField(
            value = descripcion,
            onValueChange = { descripcion = it },
            label = { Text("Cuéntanos tu meta") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        MiProfePrimaryButton(
            text = if (editing == null) "Publicar aviso" else "Guardar cambios",
            enabled = objetivo.isNotBlank() && (kept || blocks.complete()) && (presupuestoText.toIntOrNull() ?: 0) > 0,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onPublish(
                    objetivo,
                    especialidad,
                    zona,
                    if (kept) before else blocks.write(),
                    presupuestoText.toIntOrNull() ?: 0,
                    modalidad,
                    descripcion.ifBlank { "Busco coach de gimnasio" + if (zona.isBlank()) "" else " en $zona" }
                )
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceGroup(
    title: String,
    options: List<T>,
    label: (T) -> String,
    selected: (T) -> Boolean,
    onSelect: (T) -> Unit
) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                FilterChip(selected = selected(option), onClick = { onSelect(option) }, label = { Text(label(option)) })
            }
        }
    }
}
