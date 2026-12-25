package com.miprofe.app.ui.components

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** El personaje grande, el nombre, la zona y "Cambiar". El sello solo sale si está verificado. */
@Composable
fun ProfileHeader(user: User, objetivo: String, zone: String, onChange: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DynamicGymAvatar(
            pesoKg = user.pesoKg,
            estaturaCm = user.estaturaCm,
            edad = user.edad,
            generoCuerpo = user.generoCuerpo,
            avatar = ownAvatar(user),
            figuraFija = user.figuraFija,
            objetivo = objetivo,
            fotoPerfilUri = user.fotoPerfilUri,
            bare = true,
            stageHeight = 280.dp,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = onChange) { Text("Cambiar", color = MiProfeInk) }
        Text(user.nombre, style = MaterialTheme.typography.headlineSmall, color = MiProfeInk, textAlign = TextAlign.Center)
        Text(zone.ifBlank { "Sin zona" }, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)
        if (user.estadoVerificacion == VerificationStatus.VERIFICADO && user.rol == UserRole.COACH) {
            Spacer(Modifier.height(6.dp))
            VerificationBadge(user.estadoVerificacion)
        }
    }
}

/** La única pregunta pendiente que se muestra, con cuánto va. */
@Composable
fun PendingQuestion(question: String, done: Int, total: Int, onAnswer: () -> Unit) {
    SectionCard(title = question, subtitle = "Tu perfil: $done de $total") {
        LinearProgressIndicator(
            progress = { done / total.toFloat() },
            color = MiProfeInk,
            trackColor = MiProfeBorder,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth()
        )
        MiProfePrimaryButton(text = "Responder", height = 44.dp, modifier = Modifier.fillMaxWidth(), onClick = onAnswer)
    }
}

/** Filas con su valor debajo del nombre: así caben con letra grande. */
@Composable
fun ProfileRows(rows: List<Triple<String, String, () -> Unit>>) {
    Surface(
        color = MiProfeCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            rows.forEachIndexed { index, (label, value, onClick) ->
                if (index > 0) HorizontalDivider(color = MiProfeBorder)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(label, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                        Text(value, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MiProfeTextMuted)
                }
            }
        }
    }
}

/**
 * Hoja de una fila. Con [dirty] no se cierra sin preguntar. Sin [onSave] no hay botón: lo de adentro
 * guarda por su cuenta.
 */
@Composable
fun EditSheet(
    title: String,
    dirty: Boolean,
    onDismiss: () -> Unit,
    onSave: (() -> Unit)? = null,
    /** Falso: hay cambios pero así no se puede guardar. */
    ready: Boolean = true,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val isDirty by rememberUpdatedState(dirty)
    MiProfeSheet(onDismissRequest = onDismiss, canClose = { if (isDirty) asking = true; !isDirty }) { close ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleLarge, color = MiProfeInk)
            content(close)
            if (onSave != null) {
                MiProfePrimaryButton(
                    text = "Guardar",
                    enabled = dirty && ready,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { close { onSave(); onDismiss() } }
                )
            }
        }
        if (asking) DiscardDialog(onStay = { asking = false }, onLeave = { asking = false; close(onDismiss) })
    }
}

@Composable
fun DiscardDialog(onStay: () -> Unit, onLeave: () -> Unit) {
    MiProfeDialog(onDismissRequest = onStay) { close ->
        Text("¿Salir sin guardar?", style = MaterialTheme.typography.titleLarge, color = MiProfeInk)
        Spacer(Modifier.height(8.dp))
        Text("Los cambios se pierden.", style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
        Spacer(Modifier.height(16.dp))
        MiProfePrimaryButton(text = "Seguir editando", modifier = Modifier.fillMaxWidth(), onClick = { close(onStay) })
        TextButton(onClick = { close(onLeave) }, modifier = Modifier.fillMaxWidth()) {
            Text("Salir sin guardar", color = MiProfeInk)
        }
    }
}

@Composable
fun FieldTitle(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)

/** Chips que bajan de línea; [selected] marca los elegidos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipFlow(
    options: List<T>,
    label: (T) -> String,
    selected: (T) -> Boolean,
    /** Lo elegido, relleno. */
    filled: Boolean = false,
    onClick: (T) -> Unit
) {
    val colors = if (filled) chosenChip() else FilterChipDefaults.filterChipColors()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            FilterChip(selected = selected(it), onClick = { onClick(it) }, label = { Text(label(it)) }, colors = colors)
        }
    }
}
