package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.AppearanceCard
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk

internal fun LazyListScope.profileTab(
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    viewModel: StudentViewModel,
    onOpenAvatarSetup: () -> Unit,
    onOpenStep: (String) -> Unit
) {
    val missing = StudentQuestions.missing(profile, state.health, studentUser.ubicacionBase.barrio)
    if (missing.isNotEmpty()) {
        item { CompleteProfileCard(missing, onOpenStep) }
    }
    item {
        DynamicGymAvatar(
            pesoKg = studentUser.pesoKg,
            estaturaCm = studentUser.estaturaCm,
            edad = studentUser.edad,
            generoCuerpo = studentUser.generoCuerpo,
            avatar = studentUser.avatar,
            figuraFija = studentUser.figuraFija,
            objetivo = profile.objetivo,
            fotoPerfilUri = studentUser.fotoPerfilUri,
            title = studentUser.nombre,
            subtitle = listOfNotNull(
                studentUser.ubicacionBase.barrio.ifBlank { profile.ciudad }.takeIf { it.isNotBlank() },
                studentUser.edad?.let { "$it años" }
            ).joinToString(" · "),
            compact = false,
            onEditClick = onOpenAvatarSetup,
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (studentUser.pesoKg != null && studentUser.estaturaCm != null) {
        item { BmiCard(studentUser.pesoKg, studentUser.estaturaCm, studentUser.anioNacimiento, profile.objetivo) }
    }
    item {
        StudentProfileEditor(
            studentUser = studentUser,
            profile = profile,
            objetivos = state.objetivosCatalog,
            especialidades = state.especialidadesCatalog,
            onSave = viewModel.updateProfile
        )
    }
    item { AppearanceCard() }
    item {
        MyDataCard(
            user = studentUser,
            onCorrect = viewModel.correctMyData,
            onRemoveMeasures = viewModel.removeMeasures,
            onRemoveLocation = viewModel.removeExactLocation,
            onDelete = viewModel::deleteAccount,
            health = state.health,
            onEditHealth = { onOpenStep(StudentQuestions.MOLESTIAS) },
            onRemoveHealth = viewModel.removeHealth
        )
    }
}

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
private fun CompleteProfileCard(missing: List<String>, onOpenStep: (String) -> Unit) {
    SectionCard(title = "Completa tu perfil", subtitle = "Toca lo que quieras responder", showHeaderDivider = true) {
        missing.forEach { step ->
            MiProfeSecondaryButton(
                text = stepNames.getValue(step),
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenStep(step) }
            )
        }
    }
}


@Composable
private fun StudentProfileEditor(
    studentUser: User,
    profile: StudentProfile,
    objetivos: List<CatalogItem>,
    especialidades: List<CatalogItem>,
    onSave: (StudentProfile, GeoLocation?) -> Unit
) {
    var objetivo by remember(profile) { mutableStateOf(profile.objetivo) }
    var specs by remember(profile) { mutableStateOf(profile.especialidadesInteres.toSet()) }
    var level by remember(profile) { mutableStateOf(profile.nivelExperiencia) }
    var selectedLocation by remember(studentUser) { mutableStateOf(studentUser.ubicacionBase) }
    var budgetText by remember(profile) { mutableStateOf(profile.presupuestoMaxCop?.toString().orEmpty()) }
    var modality by remember(profile) { mutableStateOf(profile.modalidadPreferida) }
    var horarios by remember(profile) { mutableStateOf(studentSchedulesToPairs(profile.horariosDisponibles)) }
    var saveAttempted by remember { mutableStateOf(false) }

    SectionCard(
        title = "Preferencias de entrenamiento",
        subtitle = "Actualiza tu meta, presupuesto COP y horarios disponibles",
        showHeaderDivider = true
    ) {
        Text(
            "Objetivo primario",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objetivos) { obj ->
                FilterChip(
                    selected = objetivo == obj.key,
                    onClick = { objetivo = obj.key },
                    label = { Text(obj.label) }
                )
            }
        }
        Text(
            "Especialidades de interés",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidades) { esp ->
                val selected = specs.contains(esp.key)
                FilterChip(
                    selected = selected,
                    onClick = { specs = if (selected) specs - esp.key else specs + esp.key },
                    label = { Text(esp.label) }
                )
            }
        }
        Text(
            "Nivel actual",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudentLevel.entries.forEach { lv ->
                FilterChip(
                    selected = level == lv,
                    onClick = { level = lv.takeIf { it != level } },
                    label = { Text(lv.label) }
                )
            }
        }
        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
        ZonePicker(selected = selectedLocation.barrio, onSelected = { selectedLocation = it })
        LocationPickerField(
            location = selectedLocation,
            label = "Punto exacto (opcional, solo lo ves tú)",
            onLocationSelected = { selectedLocation = selectedLocation.copy(latitud = it.latitud, longitud = it.longitud) }
        )
        Text(
            "Modalidad preferida",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TrainingModality.entries) { m ->
                FilterChip(
                    selected = modality == m,
                    onClick = { modality = m.takeIf { it != modality } },
                    label = { Text(m.label) }
                )
            }
        }
        Text(
            "Disponibilidad horaria",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        ScheduleMatrixPicker(
            selectedSlots = horarios,
            showWarning = saveAttempted,
            onToggleSlot = { day, slot ->
                val pair = day to slot
                horarios = if (horarios.contains(pair)) horarios - pair else horarios + pair
            }
        )
        OutlinedTextField(
            value = budgetText,
            onValueChange = { budgetText = it.filter(Char::isDigit) },
            label = { Text("Techo presupuestario por sesión (COP)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        MiProfePrimaryButton(
            text = "Guardar requerimientos",
            icon = Icons.Default.Check,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                saveAttempted = true
                val updated = profile.copy(
                    objetivo = objetivo,
                    especialidadesInteres = specs.toList(),
                    nivelExperiencia = level,
                    zonasPreferidas = listOf(selectedLocation.barrio).filter { it.isNotBlank() },
                    horariosDisponibles = pairsToStudentSchedules(horarios),
                    presupuestoMaxCop = budgetText.toIntOrNull(),
                    modalidadPreferida = modality
                )
                onSave(updated, selectedLocation)
            }
        )
    }
}
