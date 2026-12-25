package com.miprofe.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.remote.FirestoreMappers
import com.miprofe.app.domain.catalog.BodyMeasures
import com.miprofe.app.domain.catalog.Medidas
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.model.HealthData
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.screens.onboarding.AgeResult
import com.miprofe.app.ui.screens.onboarding.checkAge
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.launch
import java.time.Year

/** "Mis datos": ver, corregir, quitar lo opcional y eliminar la cuenta. */
@Composable
fun MyDataCard(
    user: User,
    onCorrect: (nombre: String, telefono: String, year: Int) -> Unit,
    onRemoveMeasures: () -> Unit,
    onRemoveLocation: () -> Unit,
    onDelete: suspend (password: String) -> Result<Unit>,
    // Solo el alumno tiene molestias.
    health: HealthData? = null,
    onEditHealth: (() -> Unit)? = null,
    onRemoveHealth: () -> Unit = {},
    // Solo el alumno tiene medidas con cinta.
    bodyMeasures: Medidas? = null,
    onRemoveBodyMeasures: () -> Unit = {},
    /** Avisa si hay correcciones sin guardar. */
    onDirty: (Boolean) -> Unit = {}
) {
    var nombre by rememberSaveable(user.nombre) { mutableStateOf(user.nombre) }
    var telefono by rememberSaveable(user.telefonoContacto) { mutableStateOf(user.telefonoContacto) }
    var year by rememberSaveable(user.anioNacimiento) { mutableStateOf(user.anioNacimiento?.toString().orEmpty()) }
    var nombreError by rememberSaveable { mutableStateOf<String?>(null) }
    var yearError by rememberSaveable { mutableStateOf<String?>(null) }
    var attempts by rememberSaveable { mutableIntStateOf(0) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val hasMeasures = user.pesoKg != null || user.estaturaCm != null
    val hasExactLocation = !FirestoreMappers.isZoneCenter(user.ubicacionBase)
    val dirty = nombre.trim() != user.nombre || telefono.trim() != user.telefonoContacto ||
        year != user.anioNacimiento?.toString().orEmpty()
    SideEffect { onDirty(dirty) }

    SectionCard(title = "Mis datos", subtitle = "Lo que guardamos de ti", showHeaderDivider = true) {
        DataLine("Correo", user.email.ifBlank { "Sin dato" })
        DataLine("Zona (la ven los demás)", user.ubicacionBase.barrio.ifBlank { "Sin zona" })
        DataLine("Punto exacto en el mapa", if (hasExactLocation) "Guardado, solo lo ves tú" else "No guardado")
        DataLine("Peso", user.pesoKg?.let { "${it.toInt()} kg" } ?: "No guardado")
        DataLine("Estatura", user.estaturaCm?.let { "$it cm" } ?: "No guardado")
        if (onEditHealth != null) {
            DataLine(
                "Molestias (solo las ves tú)",
                health?.let { data ->
                    val zones = data.molestias.joinToString { m ->
                        val zone = StudentQuestions.zonasCuerpo.firstOrNull { it.key == m.zona }?.label ?: m.zona
                        "$zone (${if (m.actual) "actual" else "pasada"})"
                    }
                    listOf(zones, data.nota).filter { it.isNotBlank() }.joinToString(". ")
                } ?: "No guardado"
            )
            MiProfeSecondaryButton(
                text = if (health == null) "Contar algo que cuidar" else "Cambiar mis molestias",
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onEditHealth
            )
            if (health != null) {
                MiProfeSecondaryButton(
                    text = "Borrar molestias y retirar permiso",
                    height = 44.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onRemoveHealth
                )
            }
        }

        if (bodyMeasures != null) {
            DataLine(
                "Medidas con cinta (solo las ves tú)",
                bodyMeasures.entries.joinToString { "${it.key.label}: ${BodyMeasures.ultima(it.value)} cm" }
            )
            MiProfeSecondaryButton(
                text = "Borrar medidas con cinta y retirar permiso",
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onRemoveBodyMeasures
            )
        }

        ErrorTextField(
            value = nombre,
            onValueChange = { nombre = it },
            label = "Nombre o apodo",
            error = nombreError,
            attempt = attempts,
            supporting = "Es el que ven los demás"
        )
        OutlinedTextField(
            value = telefono,
            onValueChange = { telefono = it },
            label = { Text("Teléfono") },
            supportingText = { Text("Lo ve quien acepte una propuesta contigo") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(10.dp),
            // Con letra grande la etiqueta sube hasta la ayuda del nombre.
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            singleLine = true
        )
        Column {
            Surface(
                onClick = { picking = true },
                color = Color.Transparent,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (yearError != null) MiProfeErrorFg else MiProfeBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    DataLine("Año de nacimiento (solo lo ves tú)", year.ifBlank { "Toca para escogerlo" })
                }
            }
            yearError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeErrorFg) }
        }
        MiProfePrimaryButton(
            text = "Guardar correcciones",
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val result = checkAge(year, Year.now().value)
                nombreError = if (nombre.isBlank()) "Escribe tu nombre o apodo" else null
                yearError = if (nombreError == null && result != AgeResult.ADULT && year != user.anioNacimiento?.toString()) {
                    UNDERAGE_ERROR
                } else null
                val value = year.toIntOrNull()
                if (nombreError != null || yearError != null) attempts++
                else if (value != null) onCorrect(nombre, telefono, value)
            }
        )
        if (hasMeasures) {
            MiProfeSecondaryButton(
                text = "Quitar mis medidas",
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onRemoveMeasures
            )
        }
        if (hasExactLocation) {
            MiProfeSecondaryButton(
                text = "Quitar mi punto exacto",
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onRemoveLocation
            )
        }
        TextButton(onClick = { deleting = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Eliminar mi cuenta", color = MiProfeErrorFg)
        }
    }

    if (picking) {
        BirthYearSheet(
            current = year.toIntOrNull(),
            saved = user.anioNacimiento,
            onUse = { year = it.toString(); yearError = null },
            onDismiss = { picking = false }
        )
    }
    if (deleting) DeleteAccountDialog(onDismiss = { deleting = false }, onDelete = onDelete)
}

private const val UNDERAGE_ERROR = "Con ese año no podemos confirmar que tengas 18"

/** El error de los 18 sale aquí, antes de pasar el año al formulario. */
@Composable
private fun BirthYearSheet(current: Int?, saved: Int?, onUse: (Int) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableIntStateOf(current ?: 2001) }
    var error by rememberSaveable { mutableStateOf(false) }
    MiProfeSheet(onDismissRequest = onDismiss) { close ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Año de nacimiento", style = MaterialTheme.typography.titleLarge, color = MiProfeInk)
            YearWheel(chosen, { chosen = it; error = false })
            if (error) Text(UNDERAGE_ERROR, style = MaterialTheme.typography.bodySmall, color = MiProfeErrorFg)
            MiProfePrimaryButton(
                text = "Usar $chosen",
                height = 50.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (chosen != saved && checkAge(chosen.toString(), Year.now().value) != AgeResult.ADULT) error = true
                    else close { onUse(chosen); onDismiss() }
                }
            )
        }
    }
}

@Composable
private fun DataLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MiProfeTextMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
    }
}

@Composable
fun DeleteAccountDialog(onDismiss: () -> Unit, onDelete: suspend (password: String) -> Result<Unit>) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var attempts by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    MiProfeDialog(onDismissRequest = onDismiss, dismissable = !busy) { close ->
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Eliminar mi cuenta", style = MaterialTheme.typography.titleLarge, color = MiProfeInk)
            Text(
                "Se borran tu perfil, tus solicitudes del Tablón, tus datos privados y tu acceso. " +
                    "Quedan las propuestas que enviaste o recibiste y el registro de los permisos que diste. " +
                    "No se puede deshacer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeInk
            )
            ErrorTextField(
                value = password,
                onValueChange = { password = it; error = null },
                label = "Tu contraseña",
                error = error,
                attempt = attempts,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(enabled = !busy, onClick = { close(onDismiss) }) { Text("Cancelar", color = MiProfeInk) }
            TextButton(
                enabled = password.isNotBlank() && !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        onDelete(password)
                            .onSuccess { close(onDismiss) }
                            .onFailure { error = it.message; attempts++ }
                        busy = false
                    }
                }
            ) { Text("Eliminar", color = MiProfeErrorFg) }
        }
    }
}
