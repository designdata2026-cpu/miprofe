package com.miprofe.app.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.AdminBoard
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.domain.model.mainRateCop
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.screens.student.PersonRow
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal const val PAUSE_EFFECT =
    "Deja de salir en Explorar y no recibe propuestas nuevas. Su cuenta y sus datos siguen ahí, y lo reactivas cuando quieras."
private const val SUSPEND_EFFECT =
    "Deja de aparecer cuando los alumnos buscan profe. No se borra nada y reactivas la cuenta cuando quieras."

/** Lo que pide confirmar antes: pausar o suspender. */
internal enum class CoachAction { PAUSE, SUSPEND }

internal fun LazyListScope.verificationTab(
    state: MiProfeUiState,
    coaches: List<User>,
    viewModel: AdminViewModel,
    adminAvatar: AvatarStyle?,
    onReject: (String) -> Unit,
    onConfirm: (CoachAction, String) -> Unit
) {
    val pending = coaches.filter { it.estadoVerificacion == VerificationStatus.PENDIENTE }.sortedBy { it.fechaRegistro }
    item {
        val n = pending.size
        TabTitle(
            when (n) {
                0 -> "Verificar"
                1 -> "Un perfil por revisar"
                else -> "${AdminBoard.word(n).replaceFirstChar { it.uppercase() }} perfiles por revisar"
            }
        )
    }
    // Sin los perfiles, las tarjetas dirían "0 años" y "Sin títulos".
    if (state.coachesLoading) {
        item { CardSkeletons() }
        return
    }
    if (pending.isEmpty()) {
        item { CharacterEmptyState(avatar = adminAvatar, stance = Stance.FESTEJA, speech = "No hay perfiles por revisar") }
    }
    itemsIndexed(pending, key = { _, it -> it.id }) { index, coach ->
        Box(Modifier.enterOnce("verificar", index)) { ReviewCard(state, coach, viewModel, onReject) }
    }
    var shown = pending.size

    listOf(
        "Ya verificados" to VerificationStatus.VERIFICADO,
        "Rechazados" to VerificationStatus.RECHAZADO
    ).forEach { (title, status) ->
        val group = coaches.filter { it.estadoVerificacion == status }.sortedBy { it.nombre }
        if (group.isNotEmpty()) {
            item(key = title) { BlockTitle("$title ${group.size}") }
            val first = shown
            shown += group.size
            itemsIndexed(group, key = { _, it -> it.id }) { index, coach ->
                Box(Modifier.enterOnce("verificar", first + index)) { CoachRow(state, coach, viewModel, onReject, onConfirm) }
            }
        }
    }
}

@Composable
private fun ReviewCard(state: MiProfeUiState, coach: User, viewModel: AdminViewModel, onReject: (String) -> Unit) {
    val profile = state.coachProfiles[coach.id]
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MiProfeCard).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeadCircle(publicAvatar(coach), 64.dp)
            Column(Modifier.weight(1f)) {
                Text(coach.nombre, style = MaterialTheme.typography.titleMedium, color = MiProfeInk)
                Text(coachLine(state, coach), style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                accountNote(coach)?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MiProfeErrorFg) }
            }
        }
        val studies = profile?.estudios.orEmpty()
        if (studies.isEmpty()) Fact(Icons.Default.School, "Sin títulos registrados", null)
        studies.forEach { Fact(Icons.Default.School, it.titulo, "${it.institucion}, ${it.ano}. Sin comprobar") }
        if (profile != null) {
            val specialties = profile.especialidades.joinToString(", ") { key ->
                state.especialidadesCatalog.firstOrNull { it.key == key }?.label ?: key
            }
            val virtual = profile.modalidades == listOf(TrainingModality.VIRTUAL)
            Fact(
                Icons.Default.FitnessCenter,
                specialties.ifEmpty { "Sin especialidades" },
                if (profile.mainRateCop == 0) "Sin tarifa"
                else "Cobra ${formatCop(profile.mainRateCop)} por sesión ${if (virtual) "virtual" else "presencial"}"
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiProfePrimaryButton(
                text = "Verificar",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { viewModel.verifyCoach(coach.id, VerificationStatus.VERIFICADO, "") }
            )
            MiProfeSecondaryButton(
                text = "Rechazar",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onReject(coach.id) }
            )
        }
    }
}

@Composable
private fun Fact(icon: ImageVector, title: String, detail: String?) {
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = MiProfeTextMuted, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted) }
        }
    }
}

private fun accountNote(coach: User): String? =
    listOfNotNull("En pausa".takeIf { coach.pausado }, "Suspendida".takeIf { !coach.activo })
        .joinToString(", ").ifEmpty { null }

@Composable
private fun CoachRow(
    state: MiProfeUiState,
    coach: User,
    viewModel: AdminViewModel,
    onReject: (String) -> Unit,
    onConfirm: (CoachAction, String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    PersonRow(coach, listOfNotNull(accountNote(coach), coachLine(state, coach)).joinToString(". ")) {
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opciones de ${coach.nombre}", tint = MiProfeInk)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                fun choice(text: String, action: () -> Unit) = @Composable {
                    DropdownMenuItem(text = { Text(text) }, onClick = { open = false; action() })
                }
                choice(if (coach.pausado) "Quitar pausa" else "Pausar") {
                    if (coach.pausado) viewModel.setPaused(coach.id, false) else onConfirm(CoachAction.PAUSE, coach.id)
                }()
                if (coach.estadoVerificacion == VerificationStatus.VERIFICADO) {
                    choice("Rechazar") { onReject(coach.id) }()
                } else {
                    choice("Verificar") { viewModel.verifyCoach(coach.id, VerificationStatus.VERIFICADO, "") }()
                }
                choice(if (coach.activo) "Suspender cuenta" else "Reactivar cuenta") {
                    if (coach.activo) onConfirm(CoachAction.SUSPEND, coach.id) else viewModel.toggleUserActive(coach.id)
                }()
            }
        }
    }
}

@Composable
internal fun ConfirmCoachDialog(action: CoachAction, coach: User, viewModel: AdminViewModel, onDismiss: () -> Unit) {
    val name = coach.nombre.trim().substringBefore(' ')
    val pause = action == CoachAction.PAUSE
    MiProfeDialog(onDismissRequest = onDismiss) { close ->
        Text(
            if (pause) "¿Pausar a $name?" else "¿Suspender la cuenta de $name?",
            style = MaterialTheme.typography.titleLarge,
            color = MiProfeInk,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(8.dp))
        Text(if (pause) PAUSE_EFFECT else SUSPEND_EFFECT, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
        Spacer(Modifier.height(16.dp))
        MiProfePrimaryButton(
            text = if (pause) "Pausar a $name" else "Suspender cuenta",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                close {
                    if (pause) viewModel.setPaused(coach.id, true) else if (coach.activo) viewModel.toggleUserActive(coach.id)
                    onDismiss()
                }
            }
        )
        TextButton(onClick = { close(onDismiss) }, modifier = Modifier.fillMaxWidth()) {
            Text("Todavía no", color = MiProfeInk)
        }
    }
}

/** El motivo es obligatorio: se guarda para que la persona lo sepa. */
@Composable
internal fun RejectSheet(coach: User, viewModel: AdminViewModel, onDismiss: () -> Unit) {
    val name = coach.nombre.trim().substringBefore(' ')
    var reason by rememberSaveable { mutableStateOf("") }
    EditSheet(title = "Rechazar a $name", dirty = reason.isNotBlank(), onDismiss = onDismiss) { close ->
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it.take(AdminBoard.MAX_REASON) },
            label = { Text("Motivo") },
            supportingText = { Text("$name recibe este motivo. ${reason.length} de ${AdminBoard.MAX_REASON}") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )
        MiProfePrimaryButton(
            text = "Rechazar",
            enabled = reason.isNotBlank(),
            height = 50.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                close {
                    viewModel.verifyCoach(coach.id, VerificationStatus.RECHAZADO, reason)
                    onDismiss()
                }
            }
        )
    }
}
