package com.miprofe.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.domain.model.ProposalStatus
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.ReportForm
import com.miprofe.app.ui.screens.sentOn
import com.miprofe.app.ui.screens.student.PersonRow
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** "Reportar un problema". [places] son las pestañas del rol. */
@Composable
fun ReportSheet(form: ReportForm, state: MiProfeUiState, user: User, places: List<String>) {
    if (!form.open) return
    val student = user.rol == UserRole.ALUMNO
    EditSheet(if (form.done) "" else "¿Qué pasó?", form.dirty, form::close) { close ->
        if (form.done) {
            CharacterEmptyState(
                avatar = ownAvatar(user),
                stance = Stance.CADERA,
                speech = "Gracias por contarnos",
                detail = "Ya le llegó al equipo de MiProfe. Te avisamos cuando lo revisen.",
                actionLabel = "Listo",
                onAction = { close(form::close) }
            )
            return@EditSheet
        }
        val coaches = if (!student) emptyList() else Reports.coachesOf(state.proposals, user.id)
            .mapNotNull { (id, proposal) -> state.users.firstOrNull { it.id == id }?.let { it to proposal } }
        val picked = coaches.firstOrNull { it.first.id == form.coachId }
        val idle = !form.sending && !form.saved

        ChipFlow(Reports.choices(student), { it.second }, { it.first == form.choice }) {
            if (idle) {
                form.choice = it.first
                form.reason = null
                if (it.first == Reports.TRAINER) form.coachId = coaches.singleOrNull()?.first?.id
            }
        }

        when (form.choice) {
            null -> return@EditSheet
            Reports.TRAINER -> {
                if (coaches.isEmpty()) {
                    Text(
                        "Todavía no tienes propuestas con ningún entrenador.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                    return@EditSheet
                }
                coaches.forEach { (coach, proposal) ->
                    val status = if (proposal.estado == ProposalStatus.ACEPTADA) ", aceptada" else ""
                    PersonRow(
                        coach,
                        "Propuesta enviada ${sentOn(proposal.fechaCreacion).orEmpty()}".trim() + status,
                        Modifier.selectable(selected = coach.id == form.coachId, enabled = idle, role = Role.RadioButton) {
                            form.coachId = coach.id
                            form.reason = null
                        }
                    ) { RadioButton(selected = coach.id == form.coachId, onClick = null) }
                }
                if (picked != null) {
                    Column {
                        Reports.coachReasons(picked.second.estado == ProposalStatus.ACEPTADA).forEach { (key, label) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(selected = key == form.reason, enabled = idle, role = Role.RadioButton) { form.reason = key },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RadioButton(selected = key == form.reason, onClick = null)
                                Text(label, style = MaterialTheme.typography.bodyLarge, color = MiProfeInk)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MiProfeTextMuted, modifier = Modifier.size(16.dp))
                        Text(
                            "${picked.first.nombre.trim().substringBefore(' ')} no ve quién hizo el reporte",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiProfeTextMuted
                        )
                    }
                }
            }
            Reports.OTHER -> Unit
            else -> {
                FieldTitle("¿Dónde te pasó?")
                ChipFlow(places + Reports.ELSEWHERE, { it }, { it == form.place }) { if (idle) form.place = it }
            }
        }

        OutlinedTextField(
            value = form.text,
            onValueChange = { form.text = it.take(Reports.MAX_TEXT) },
            enabled = idle,
            label = { Text(if (form.choice == Reports.OTHER) "Cuéntanos qué pasó" else "Cuéntanos (opcional)") },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )
        if (form.failed) {
            Text(
                "No se pudo enviar. Revisa tu conexión e inténtalo de nuevo.",
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeErrorFg,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        MiProfePrimaryButton(
            text = if (form.saved) "Listo" else "Enviar reporte",
            icon = if (form.saved) Icons.Default.Check else null,
            loading = form.sending,
            enabled = form.saved || Reports.complete(form.choice, form.place, picked?.second, form.reason, form.text),
            height = 50.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = { form.send(picked?.second) }
        )
    }
}

/** Arriba de Explorar y del Resumen. No dice qué se decidió. */
@Composable
fun ReviewedReportNotice(onDismiss: () -> Unit) {
    MiProfeAlertBanner(
        message = "Ya revisamos tu reporte. Gracias por contarnos.",
        severity = AlertSeverity.SUCCESS,
        actionLabel = "Entendido",
        onAction = onDismiss
    )
}
