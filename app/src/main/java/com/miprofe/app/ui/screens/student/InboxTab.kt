package com.miprofe.app.ui.screens.student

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
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg

internal fun LazyListScope.inboxTab(
    state: MiProfeUiState,
    studentUser: User,
    viewModel: StudentViewModel,
    myProposals: List<ConnectionProposal>,
    filteredProposals: List<ConnectionProposal>,
    acceptedInboxCount: Int,
    goTo: (StudentTab) -> Unit
) {
    val inboxFilterIndex = viewModel.inboxFilterIndex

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
                "Pendientes" to myProposals.count { it.estado == ProposalStatus.PENDIENTE },
                "Aceptadas" to acceptedInboxCount
            ),
            selectedIndex = inboxFilterIndex,
            onSelect = { viewModel.inboxFilterIndex = it }
        )
    }
    if (filteredProposals.isEmpty()) {
        item {
            EmptyStateCard(
                icon = Icons.Default.Inbox,
                title = "Sin propuestas en esta vista",
                subtitle = "Contacta a un coach en Explorar o publica en el Tablón para recibir ofertas",
                actionLabel = "Explorar coaches",
                onAction = { goTo(StudentTab.EXPLORADOR) }
            )
        }
    } else {
        items(filteredProposals, key = { it.id }) { prop ->
            val otherId = if (prop.emisorId == studentUser.id) prop.receptorId else prop.emisorId
            val otherName = if (prop.emisorId == studentUser.id) prop.receptorNombre else prop.emisorNombre
            val isIncoming = prop.receptorId == studentUser.id
            val otherUser = state.users.firstOrNull { it.id == otherId }
            val unlocked = MatchingEngine.isContactUnlocked(studentUser.id, otherId, state.proposals)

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
                        text = "Descuento: ${prop.descuentoOfrecido}",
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
                if (unlocked && otherUser != null && otherUser.email.isNotBlank()) {
                    MiProfeAlertBanner(
                        severity = AlertSeverity.SUCCESS,
                        title = "Contacto desbloqueado",
                        message = listOf(otherUser.telefonoContacto, otherUser.email).filter { it.isNotBlank() }.joinToString(" · ")
                    )
                } else {
                    MiProfeAlertBanner(
                        severity = AlertSeverity.INFO,
                        icon = Icons.Default.Lock,
                        message = "Teléfono y correo protegidos hasta que ambas partes acepten"
                    )
                }

                if (isIncoming && prop.estado == ProposalStatus.PENDIENTE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiProfePrimaryButton(
                            text = "Aceptar propuesta",
                            height = 44.dp,
                            onClick = { viewModel.respondToProposal(prop.id, true) },
                            modifier = Modifier.weight(1.3f)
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
