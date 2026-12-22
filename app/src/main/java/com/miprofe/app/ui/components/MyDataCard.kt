package com.miprofe.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.remote.FirestoreMappers
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.model.HealthData
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.screens.onboarding.AgeResult
import com.miprofe.app.ui.screens.onboarding.checkAge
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
    onRemoveHealth: () -> Unit = {}
) {
    var nombre by remember(user.nombre) { mutableStateOf(user.nombre) }
    var telefono by remember(user.telefonoContacto) { mutableStateOf(user.telefonoContacto) }
    var year by remember(user.anioNacimiento) { mutableStateOf(user.anioNacimiento?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val hasMeasures = user.pesoKg != null || user.estaturaCm != null
    val hasExactLocation = !FirestoreMappers.isZoneCenter(user.ubicacionBase)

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

        OutlinedTextField(
            value = nombre,
            onValueChange = { nombre = it },
            label = { Text("Nombre o apodo") },
            supportingText = { Text("Es el que ven los demás") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = telefono,
            onValueChange = { telefono = it },
            label = { Text("Teléfono (lo ve quien acepte una propuesta contigo)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = year,
            onValueChange = { year = it.filter(Char::isDigit).take(4) },
            label = { Text("Año de nacimiento (solo lo ves tú)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeErrorFg) }
        MiProfePrimaryButton(
            text = "Guardar correcciones",
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val result = checkAge(year, Year.now().value)
                error = when {
                    nombre.isBlank() -> "Escribe tu nombre o apodo"
                    result != AgeResult.ADULT && year != user.anioNacimiento?.toString() ->
                        "Con ese año no podemos confirmar que tengas 18"
                    else -> null
                }
                val value = year.toIntOrNull()
                if (error == null && value != null) onCorrect(nombre, telefono, value)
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

    if (deleting) DeleteAccountDialog(onDismiss = { deleting = false }, onDelete = onDelete)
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
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Eliminar mi cuenta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Se borran tu perfil, tus solicitudes del Tablón, tus datos privados y tu acceso. " +
                        "Quedan las propuestas que enviaste o recibiste y el registro de los permisos que diste. " +
                        "No se puede deshacer."
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Tu contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                error?.let { Text(it, color = MiProfeErrorFg) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = password.isNotBlank() && !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        onDelete(password)
                            .onSuccess { onDismiss() }
                            .onFailure { error = it.message }
                        busy = false
                    }
                }
            ) { Text("Eliminar", color = MiProfeErrorFg) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } }
    )
}
