package com.miprofe.app.ui.screens.student

import com.miprofe.app.ui.components.ReportSheet
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.remote.FirestoreMappers
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.BodyMeasures
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.Medida
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.screens.AvatarSliderRow
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlin.math.roundToInt

private enum class Row { META, HORARIO, PRESUPUESTO, ZONA, MEDIDAS, APARIENCIA, CUENTA }

private val stepNames = mapOf(
    StudentQuestions.ANTIGUEDAD to "Hace cuánto entrenas",
    StudentQuestions.LUGAR to "Dónde entrenas",
    StudentQuestions.META to "Tu meta principal",
    StudentQuestions.DISCIPLINA to "Tu disciplina",
    StudentQuestions.PROFE to "Qué profe buscas y presupuesto",
    StudentQuestions.MOLESTIAS to "Algo que cuidar (opcional, solo lo ves tú)",
    StudentQuestions.HORARIOS to "Cuándo puedes",
    StudentQuestions.ZONA to "Tu zona"
)

@Composable
internal fun StudentProfileTab(
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    viewModel: StudentViewModel,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    onOpenStep: (String) -> Unit
) {
    var open by rememberSaveable { mutableStateOf<Row?>(null) }
    val close = { open = null }
    val zone = studentUser.ubicacionBase.barrio.ifBlank { profile.ciudad }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    ProfileHeader(studentUser, profile.objetivo, zone, onOpenAvatarSetup)

    // Lo que ya saltó va al final: así no tapa las demás preguntas.
    val skipped = state.setupProgress?.omitidos.orEmpty()
    val missing = StudentQuestions.missing(profile, state.health, studentUser.ubicacionBase.barrio).sortedBy { it in skipped }
    missing.firstOrNull()?.let { step ->
        PendingQuestion(stepNames.getValue(step), stepNames.size - missing.size, stepNames.size) { onOpenStep(step) }
    }

    val days = profile.horariosDisponibles.map { it.dia }.distinct()
    val measures = listOfNotNull(studentUser.pesoKg?.let { "${it.toInt()} kg" }, studentUser.estaturaCm?.let { "$it cm" })
    ProfileRows(
        listOf(
            Triple("Tu meta", profile.objetivo.takeIf { it.isNotBlank() }?.let(GymCatalogs::objetivoLabel) ?: "Sin definir") { open = Row.META },
            Triple("Horario", if (days.isEmpty()) "Sin definir" else GymCatalogs.diasSemana.filter { it in days }.joinToString(", ")) { open = Row.HORARIO },
            Triple("Presupuesto", profile.presupuestoMaxCop?.let { "Hasta ${formatCopShort(it)} por sesión" } ?: "Sin definir") { open = Row.PRESUPUESTO },
            Triple("Zona", zone.ifBlank { "Sin zona" }) { open = Row.ZONA },
            Triple("Medidas", (if (measures.isEmpty()) "Sin datos" else measures.joinToString(" · ")) + ". Solo las ves tú") { open = Row.MEDIDAS },
            Triple("Apariencia", themeLabel()) { open = Row.APARIENCIA },
            Triple("Cuenta y sesión", studentUser.email.ifBlank { "Tus datos" }) { open = Row.CUENTA }
        )
    )

    }

    ReportSheet(viewModel.report, state, studentUser, listOf("Explorar", "Comparar", "Tablón", "Bandeja", "Perfil"))

    when (open) {
        Row.META -> {
            var goal by rememberSaveable { mutableStateOf(profile.objetivo) }
            var specs by rememberSaveable { mutableStateOf(profile.especialidadesInteres.toSet()) }
            var level by rememberSaveable { mutableStateOf(profile.nivelExperiencia) }
            var modality by rememberSaveable { mutableStateOf(profile.modalidadPreferida) }
            EditSheet(
                title = "Tu meta",
                dirty = goal != profile.objetivo || specs != profile.especialidadesInteres.toSet() ||
                    level != profile.nivelExperiencia || modality != profile.modalidadPreferida,
                onDismiss = close,
                onSave = {
                    viewModel.updateProfile(
                        profile.copy(objetivo = goal, especialidadesInteres = specs.toList(), nivelExperiencia = level, modalidadPreferida = modality),
                        null
                    )
                }
            ) {
                FieldTitle("Objetivo primario")
                ChipFlow(state.objetivosCatalog, { it.label }, { it.key == goal }) { goal = it.key }
                FieldTitle("Especialidades de interés")
                ChipFlow(state.especialidadesCatalog, { it.label }, { it.key in specs }) {
                    specs = if (it.key in specs) specs - it.key else specs + it.key
                }
                FieldTitle("Nivel actual")
                ChipFlow(StudentLevel.entries, { it.label }, { it == level }) { level = it.takeIf { l -> l != level } }
                FieldTitle("Modalidad preferida")
                ChipFlow(TrainingModality.entries, { it.label }, { it == modality }) { modality = it.takeIf { m -> m != modality } }
            }
        }

        Row.HORARIO -> {
            val before = studentSchedulesToPairs(profile.horariosDisponibles)
            var slots by rememberSaveable { mutableStateOf(before) }
            EditSheet("Horario", slots != before, close, { viewModel.updateProfile(profile.copy(horariosDisponibles = pairsToStudentSchedules(slots)), null) }) {
                SlotsSpeaker(ownAvatar(studentUser), slots)
                SlotsEditor(slots) { slots = it }
            }
        }

        Row.PRESUPUESTO -> {
            val before = profile.presupuestoMaxCop?.toString().orEmpty()
            var budget by rememberSaveable { mutableStateOf(before) }
            EditSheet("Presupuesto", budget != before, close, { viewModel.updateProfile(profile.copy(presupuestoMaxCop = budget.toIntOrNull()), null) }) {
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it.filter(Char::isDigit).take(7) },
                    label = { Text("Máximo por sesión (COP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }

        Row.ZONA -> {
            var location by rememberSaveable { mutableStateOf(studentUser.ubicacionBase) }
            fun save(value: GeoLocation) = viewModel.updateProfile(
                profile.copy(zonasPreferidas = listOf(value.barrio).filter { it.isNotBlank() }),
                value
            )
            val changed = location.barrio != studentUser.ubicacionBase.barrio ||
                location.latitud != studentUser.ubicacionBase.latitud || location.longitud != studentUser.ubicacionBase.longitud
            EditSheet("Zona", changed, close, { save(location) }) {
                ZonePicker(selected = location.barrio, onSelected = { location = it })
                LocationPickerField(
                    location = location,
                    avatar = publicAvatar(studentUser),
                    label = "Punto exacto (opcional, solo lo ves tú)",
                    // "Guardar este punto" guarda de una vez, con la zona que se ve.
                    onLocationSelected = { location = it; save(it) }
                )
            }
        }

        Row.MEDIDAS -> {
            var weight by rememberSaveable(studentUser.pesoKg) { mutableStateOf(studentUser.pesoKg) }
            var height by rememberSaveable(studentUser.estaturaCm) { mutableStateOf(studentUser.estaturaCm) }
            var typed by rememberSaveable { mutableStateOf(mapOf<Medida, String>()) }
            var asking by rememberSaveable { mutableStateOf(false) }
            val body = typed.filterValues { it.isNotBlank() }
            val valid = body.values.all { it.toIntOrNull() in BodyMeasures.RANGO }
            val basicsChanged = weight != studentUser.pesoKg || height != studentUser.estaturaCm
            val dirty = basicsChanged || body.isNotEmpty()
            EditSheet("Medidas", dirty, close) { closeSheet ->
                fun save() = closeSheet {
                    if (basicsChanged) viewModel.updateMeasures(weight, height)
                    if (body.isNotEmpty()) viewModel.saveBodyMeasures(body.mapValues { it.value.toInt() })
                    close()
                }
                Text(
                    "Solo las ves tú. Con tu peso y estatura armamos tu personaje y te explicamos tu IMC. Es opcional. " +
                        "Si los pones, das permiso para guardarlos y los puedes quitar cuando quieras.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
                AvatarSliderRow("Peso", "kg", weight, 70f, { weight = it.roundToInt().toFloat() }, 42f..135f)
                AvatarSliderRow("Estatura", "cm", height?.toFloat(), 170f, { height = it.toInt() }, 145f..205f)
                BmiCard(weight, height, studentUser.anioNacimiento, profile.objetivo)
                BodyMeasuresSection(studentUser, profile.objetivo, state.bodyMeasures.orEmpty(), typed) { medida, value ->
                    typed = typed + (medida to value)
                }
                MiProfePrimaryButton(
                    text = "Guardar",
                    enabled = dirty && valid,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { if (body.isNotEmpty() && state.bodyMeasures == null) asking = true else save() }
                )
                if (studentUser.pesoKg != null || studentUser.estaturaCm != null) {
                    MiProfeSecondaryButton(text = "Quitar mi peso y estatura", modifier = Modifier.fillMaxWidth(), onClick = viewModel.removeMeasures)
                }
                if (asking) {
                    MeasuresConsentDialog(
                        onAccept = { asking = false; save() },
                        onDecline = { asking = false; typed = emptyMap() }
                    )
                }
            }
        }

        Row.APARIENCIA -> AppearanceSheet(close)

        Row.CUENTA -> {
            var dirty by rememberSaveable { mutableStateOf(false) }
            AccountSheet(studentUser, dirty, close, onSignOut, viewModel.report::start) { closeSheet ->
                MyDataCard(
                    user = studentUser,
                    onCorrect = viewModel.correctMyData,
                    onRemoveMeasures = viewModel.removeMeasures,
                    onRemoveLocation = viewModel.removeExactLocation,
                    onDelete = viewModel::deleteAccount,
                    health = state.health,
                    onEditHealth = { closeSheet { open = null; onOpenStep(StudentQuestions.MOLESTIAS) } },
                    onRemoveHealth = viewModel.removeHealth,
                    bodyMeasures = state.bodyMeasures,
                    onRemoveBodyMeasures = viewModel.removeBodyMeasures,
                    onDirty = { dirty = it }
                )
            }
        }

        null -> Unit
    }
}
