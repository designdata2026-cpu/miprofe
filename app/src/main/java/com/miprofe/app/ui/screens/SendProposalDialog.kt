package com.miprofe.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

@Composable
fun SendProposalDialog(
    targetName: String,
    defaultRate: Int,
    defaultSchedule: String,
    defaultDiscount: String,
    onDismiss: () -> Unit,
    onConfirm: (mensaje: String, tarifaCop: Int, descuento: String, horario: String) -> Unit
) {
    var mensaje by remember { mutableStateOf("Hola $targetName, tengo disponibilidad en tu horario para iniciar tu plan de gimnasio.") }
    var tarifaText by remember { mutableStateOf(defaultRate.toString()) }
    var descuento by remember { mutableStateOf(defaultDiscount) }
    var horario by remember { mutableStateOf(defaultSchedule) }
    var attempted by remember { mutableStateOf(false) }
    val tarifa = tarifaText.toIntOrNull() ?: 0
    val tarifaError = attempted && tarifa <= 0
    val horarioError = attempted && horario.isBlank()

    MiProfeDialog(onDismissRequest = onDismiss) { close ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Propuesta para",
                style = MaterialTheme.typography.labelMedium,
                color = MiProfeTextMuted
            )
            Text(
                text = targetName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MiProfeInk
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
                MiProfeAlertBanner(
                    severity = AlertSeverity.INFO,
                    icon = Icons.Default.Lock,
                    message = "Tu contacto se comparte solo si la otra persona acepta"
                )
                OutlinedTextField(
                    value = tarifaText,
                    onValueChange = { tarifaText = it.filter(Char::isDigit) },
                    label = { Text("Tarifa por sesión (COP)") },
                    isError = tarifaError,
                    supportingText = if (tarifaError) {
                        { Text("Escribe una tarifa mayor a cero", color = MiProfeErrorFg) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = horario,
                    onValueChange = { horario = it },
                    label = { Text("Horario propuesto") },
                    isError = horarioError,
                    supportingText = if (horarioError) {
                        { Text("Indica cuándo puedes entrenar", color = MiProfeErrorFg) }
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = descuento,
                    onValueChange = { descuento = it },
                    label = { Text("Descuento o bonificación (opcional)") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = mensaje,
                    onValueChange = { mensaje = it },
                    label = { Text("Mensaje") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { close(onDismiss) }) {
                Text("Cancelar", color = MiProfeTextMuted, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            MiProfePrimaryButton(
                text = "Enviar propuesta",
                height = 42.dp,
                onClick = {
                    attempted = true
                    if (tarifa > 0 && horario.isNotBlank()) {
                        close { onConfirm(mensaje, tarifa, descuento, horario) }
                    }
                }
            )
        }
    }
}
