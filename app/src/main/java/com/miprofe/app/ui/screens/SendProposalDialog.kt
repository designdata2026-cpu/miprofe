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
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

@Composable
fun SendProposalDialog(
    targetName: String,
    avatar: AvatarStyle,
    isCoachSender: Boolean,
    scheduleSummary: String,
    budgetCop: Int?,
    defaultRate: Int,
    defaultSchedule: String,
    defaultDiscount: String,
    onDismiss: () -> Unit,
    onConfirm: (mensaje: String, tarifaCop: Int, descuento: String, horario: String) -> Unit
) {
    val firstName = targetName.substringBefore(' ')
    var mensaje by remember {
        mutableStateOf(
            if (isCoachSender) "Hola $firstName, tengo disponibilidad en tu horario para iniciar tu plan de gimnasio."
            else "Hola $firstName, quiero entrenar contigo. ¿Te sirve este horario?"
        )
    }
    var tarifaText by remember { mutableStateOf(defaultRate.toString()) }
    var descuento by remember { mutableStateOf(defaultDiscount) }
    var horario by remember { mutableStateOf(defaultSchedule) }
    var attempts by remember { mutableIntStateOf(0) }
    val tarifa = tarifaText.toIntOrNull() ?: 0
    val tarifaError = "Escribe una tarifa mayor a cero".takeIf { attempts > 0 && tarifa <= 0 }
    val horarioError = "Indica cuándo puedes entrenar".takeIf { attempts > 0 && horario.isBlank() }

    MiProfeDialog(onDismissRequest = onDismiss) { close ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HeadCircle(avatar, 56.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Escríbele a $firstName",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
                if (scheduleSummary.isNotBlank()) {
                    Text(
                        "${if (isCoachSender) "Puede" else "Puedes"}: $scheduleSummary",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
                budgetCop?.let {
                    Text(
                        "${if (isCoachSender) "Su tope" else "Tu tope"}: ${formatCopShort(it)} por sesión",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
            }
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
                ErrorTextField(
                    value = tarifaText,
                    onValueChange = { tarifaText = it.filter(Char::isDigit) },
                    label = "Tarifa por sesión (COP)",
                    error = tarifaError,
                    attempt = attempts,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                )
                ErrorTextField(
                    value = horario,
                    onValueChange = { horario = it },
                    label = "Horario propuesto",
                    error = horarioError,
                    attempt = attempts,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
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
        MiProfePrimaryButton(
            text = "Enviar propuesta",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (tarifa > 0 && horario.isNotBlank()) {
                    close { onConfirm(mensaje, tarifa, descuento, horario) }
                } else {
                    attempts++
                }
            }
        )
        TextButton(onClick = { close(onDismiss) }, modifier = Modifier.fillMaxWidth()) {
            Text("Cancelar", color = MiProfeTextMuted, fontWeight = FontWeight.SemiBold)
        }
    }
}
