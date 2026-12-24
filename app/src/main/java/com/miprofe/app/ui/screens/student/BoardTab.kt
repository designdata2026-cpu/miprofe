package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.itemsIndexed
import com.miprofe.app.ui.components.enterOnce
import com.miprofe.app.ui.components.CardSkeletons
import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.domain.matching.Schedule
import androidx.compose.runtime.saveable.rememberSaveable
import com.miprofe.app.ui.components.BlocksSaver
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
    if (myOpenRequests.isEmpty() && state.requestsLoading) {
        item { CardSkeletons() }
        return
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

    itemsIndexed(open, key = { _, req -> req.id }) { index, req ->
        Box(Modifier.enterOnce("tablon:${studentUser.id}", index)) {
            NoticeCard(req, own = req.alumnoId == studentUser.id, onEdit = { onEdit(req) }, onClose = { onClose(req) })
        }
    }

    val openIds = open.map { it.id }.toSet()
    val answers = state.proposals.filter { it.receptorId == studentUser.id && it.solicitudOrigenId in openIds }
    if (answers.isNotEmpty()) {
        item {
            Column(Modifier.enterOnce("tablon:${studentUser.id}", open.size)) {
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
                        onClick = { goTo(StudentTab.BANDEJA) },
                        badge = true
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
                        PersonRow(match.user, match.reason, badge = true) {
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
                        listOf(GymCatalogs.objetivoLabel(it.objetivo), it.zona).filter { z -> z.isNotBlank() }.joinToString(" · "),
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
