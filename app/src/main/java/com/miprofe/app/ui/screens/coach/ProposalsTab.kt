package com.miprofe.app.ui.screens.coach

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.CoachViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg

internal fun LazyListScope.proposalsTab(
    state: MiProfeUiState,
    coachUser: User,
    viewModel: CoachViewModel,
    myProposals: List<ConnectionProposal>,
    filteredProposals: List<ConnectionProposal>,
    activeStudentsCount: Int,
    pendingProposalsCount: Int,
    goTo: (CoachTab) -> Unit
) {
    val proposalsFilterIndex = viewModel.proposalsFilterIndex

    item {
        SectionHeader(
            title = "Bandeja de propuestas",
            count = myProposals.size
        )
    }
    item {
        SegmentedFilterRow(
            options = listOf(
                "Todas" to myProposals.size,
                "Pendientes" to pendingProposalsCount,
                "Aceptadas" to activeStudentsCount
            ),
            selectedIndex = proposalsFilterIndex,
            onSelect = { viewModel.proposalsFilterIndex = it }
        )
    }
    if (myProposals.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = coachUser.avatar,
                stance = Stance.TABLA,
                speech = "Aún no hay propuestas. Mira quién busca profe",
                actionLabel = "Ver solicitudes",
                onAction = { goTo(CoachTab.SOLICITUDES) }
            )
        }
    } else if (filteredProposals.isEmpty()) {
        item {
            Text(
                text = "Sin propuestas en esta vista",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeTextMuted
            )
        }
    } else {
        items(filteredProposals, key = { it.id }) { prop ->
            val otherUserId = if (prop.emisorId == coachUser.id) prop.receptorId else prop.emisorId
            val otherName = if (prop.emisorId == coachUser.id) prop.receptorNombre else prop.emisorNombre
            val isIncoming = prop.receptorId == coachUser.id
            val otherUser = state.users.firstOrNull { it.id == otherUserId }
            val accepted = prop.estado == ProposalStatus.ACEPTADA

            SectionCard(
                title = otherName,
                subtitle = "${if (isIncoming) "Recibida" else "Enviada"} · ${prop.horarioPropuesto}",
                headerTrailing = {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatCopShort(prop.ofertaTarifaCop),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MiProfeMono),
                            fontWeight = FontWeight.ExtraBold,
                            color = MiProfeInk
                        )
                        ProposalStatusBadge(prop.estado)
                    }
                }
            ) {
                if (prop.descuentoOfrecido.isNotBlank()) {
                    MetaTagPill(
                        text = "Bonificación: ${prop.descuentoOfrecido}",
                        containerColor = MiProfeSuccessBg,
                        contentColor = MiProfeSuccessFg
                    )
                }
                Text(
                    text = prop.mensaje,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeInk
                )

                // El contacto solo llega con vínculo; puede tardar un instante tras aceptar.
                if (accepted && otherUser != null && otherUser.email.isNotBlank()) {
                    MiProfeAlertBanner(
                        severity = AlertSeverity.SUCCESS,
                        title = "Contacto desbloqueado",
                        message = listOf(otherUser.telefonoContacto, otherUser.email).filter { it.isNotBlank() }.joinToString(" · ")
                    )
                } else if (prop.estado != ProposalStatus.RECHAZADA) {
                    MiProfeAlertBanner(
                        severity = AlertSeverity.INFO,
                        icon = Icons.Default.Lock,
                        message = "Datos de contacto protegidos hasta aceptar la propuesta"
                    )
                }

                if (isIncoming && prop.estado == ProposalStatus.PENDIENTE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiProfePrimaryButton(
                            text = "Aceptar",
                            height = 44.dp,
                            onClick = { viewModel.respondToProposal(prop.id, true) },
                            modifier = Modifier.weight(1.2f)
                        )
                        MiProfeSecondaryButton(
                            text = "Rechazar",
                            height = 44.dp,
                            onClick = { viewModel.respondToProposal(prop.id, false) },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }
    }
}
