package com.miprofe.app.ui.screens.coach

import com.miprofe.app.ui.components.ownAvatar
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.CoachViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelScaffold
import com.miprofe.app.ui.navigation.PanelIcons
import com.miprofe.app.ui.navigation.PanelTab
import com.miprofe.app.ui.navigation.openTab
import com.miprofe.app.ui.panelViewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.ui.navigation.isOn
import com.miprofe.app.ui.screens.ProposalFlows
import com.miprofe.app.ui.screens.RejectStrip
import com.miprofe.app.ui.screens.SendProposalDialog
import com.miprofe.app.ui.screens.rememberNextSession
import com.miprofe.app.ui.screens.proposalList
import com.miprofe.app.ui.screens.student.PersonRow

internal enum class CoachTab { RESUMEN, SOLICITUDES, PROPUESTAS, PERFIL }

@Composable
fun CoachPanelScreen(
    state: MiProfeUiState,
    coachUser: User,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    viewModel: CoachViewModel = panelViewModel("coach:${coachUser.id}") { CoachViewModel(it) }
) {
    val profile = state.coachProfiles[coachUser.id] ?: CoachProfile(userId = coachUser.id)
    val navController = rememberNavController()
    var proposalTargetRequest by remember { mutableStateOf<OpenRequest?>(null) }
    var proposalTargetStudent by remember { mutableStateOf<StudentSuggestion?>(null) }
    val inbox = viewModel.inbox

    val rejectingId = inbox.rejecting?.id
    val myProposals = remember(state.proposals, coachUser.id, rejectingId) {
        state.proposals.filter { it.id != rejectingId && (it.emisorId == coachUser.id || it.receptorId == coachUser.id) }
    }
    val activeStudentsCount = remember(myProposals) {
        myProposals.count { it.activa }
    }
    val pendingProposalsCount = remember(myProposals) {
        myProposals.count { it.awaits(coachUser.id) }
    }
    val studentPairs = remember(state.users, state.studentProfiles) {
        state.users.filter { it.rol == UserRole.ALUMNO }.mapNotNull { u ->
            state.studentProfiles[u.id]?.let { u to it }
        }
    }
    val suggestedStudents = remember(coachUser, profile, studentPairs) {
        MatchingEngine.suggestStudentsForCoach(coachUser, profile, studentPairs)
    }

    val matchingOpenRequests = remember(state.openRequests, profile) {
        state.openRequests.filter { req ->
            req.estado == OpenRequestStatus.ABIERTA &&
                (profile.zonasCobertura.any { it.equals(req.zona, ignoreCase = true) } ||
                    profile.especialidades.contains(req.especialidad))
        }
    }

    val nextSession = rememberNextSession(myProposals, coachUser.id)

    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(CoachTab.RESUMEN, "Resumen", PanelIcons.Resumen),
            PanelTab(CoachTab.SOLICITUDES, "Solicitudes", PanelIcons.Megafono, badge = matchingOpenRequests.size),
            PanelTab(CoachTab.PROPUESTAS, "Propuestas", PanelIcons.Bandeja, badge = pendingProposalsCount, highlight = true),
            PanelTab(CoachTab.PERFIL, "Perfil", PanelIcons.Perfil)
        ),
        topBar = {
            // Perfil lleva su propio encabezado.
            if (!navController.isOn(CoachTab.PERFIL)) {
                MiProfeTopBar(
                    user = coachUser,
                    subtitle = coachUser.ubicacionBase.barrio,
                    onSignOut = { inbox.commitReject(); onSignOut() }
                )
            }
        },
        bottomStrip = { RejectStrip(inbox, coachUser.id, navController.isOn(CoachTab.PROPUESTAS)) }
    ) { tab ->
        when (tab) {
            CoachTab.RESUMEN -> summaryTab(state, nextSession, coachUser, profile, viewModel, suggestedStudents, matchingOpenRequests, activeStudentsCount, pendingProposalsCount, navController::openTab, { proposalTargetStudent = it })

            CoachTab.SOLICITUDES -> requestsTab(matchingOpenRequests, navController::openTab, { proposalTargetRequest = it })

            CoachTab.PROPUESTAS -> proposalList(
                state, coachUser, inbox, myProposals,
                empty = {
                    CharacterEmptyState(
                        avatar = ownAvatar(coachUser),
                        stance = Stance.TABLA,
                        speech = "Aún no hay propuestas. Mira quién busca profe",
                        actionLabel = "Ver solicitudes",
                        onAction = { navController.openTab(CoachTab.SOLICITUDES) }
                    )
                },
                waiting = {
                    val written = myProposals.map { if (it.emisorId == coachUser.id) it.receptorId else it.emisorId }.toSet()
                    val others = matchingOpenRequests.filter { it.alumnoId !in written }.take(2)
                    if (others.isEmpty()) {
                        MiProfeSecondaryButton(
                            text = "Revisar mi perfil",
                            onClick = { navController.openTab(CoachTab.PERFIL) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        others.forEach { req ->
                            val student = state.users.firstOrNull { it.id == req.alumnoId }
                                ?: User(id = req.alumnoId, nombre = req.alumnoNombre)
                            PersonRow(
                                student,
                                "${GymCatalogs.objetivoLabel(req.objetivo)}, ${req.zona}, hasta ${formatCopShort(req.presupuestoCop)}"
                            ) {
                                MiProfeSecondaryButton(
                                    text = "Ver",
                                    height = 40.dp,
                                    onClick = { navController.openTab(CoachTab.SOLICITUDES) }
                                )
                            }
                        }
                    }
                }
            )

            CoachTab.PERFIL -> item {
                CoachProfileTab(state, coachUser, profile, viewModel, { inbox.commitReject(); onSignOut() }, onOpenAvatarSetup)
            }
        }
    }

    ProposalFlows(state, coachUser, inbox)

    proposalTargetRequest?.let { req ->
        SendProposalDialog(
            targetName = req.alumnoNombre,
            avatar = publicAvatar(state.users.firstOrNull { it.id == req.alumnoId }),
            isCoachSender = true,
            scheduleSummary = req.horario,
            budgetCop = req.presupuestoCop,
            defaultRate = MatchingEngine.effectiveRateCop(profile, req.modalidad),
            defaultSchedule = req.horario,
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetRequest = null },
            onConfirm = { msg, rate, discount, schedule ->
                viewModel.sendProposal(
                    req.alumnoId,
                    req.alumnoNombre,
                    ProposalType.COACH_A_ALUMNO,
                    req.id,
                    msg,
                    rate,
                    discount,
                    schedule
                )
                proposalTargetRequest = null
            }
        )
    }

    proposalTargetStudent?.let { suggestion ->
        SendProposalDialog(
            targetName = suggestion.user.nombre,
            avatar = publicAvatar(suggestion.user),
            isCoachSender = true,
            scheduleSummary = suggestion.profile.horariosDisponibles.joinToString(", ") { "${it.dia} ${it.franja}" },
            budgetCop = suggestion.profile.presupuestoMaxCop,
            defaultRate = MatchingEngine.effectiveRateCop(profile, suggestion.profile.modalidadPreferida ?: profile.modalidades.first()),
            defaultSchedule = suggestion.profile.horariosDisponibles.firstOrNull()?.let { "${it.dia} ${it.franja}" }.orEmpty(),
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetStudent = null },
            onConfirm = { msg, rate, discount, schedule ->
                viewModel.sendProposal(
                    suggestion.user.id,
                    suggestion.user.nombre,
                    ProposalType.COACH_A_ALUMNO,
                    null,
                    msg,
                    rate,
                    discount,
                    schedule
                )
                proposalTargetStudent = null
            }
        )
    }
}
