package com.miprofe.app.ui.screens.coach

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
import com.miprofe.app.ui.navigation.PanelTab
import com.miprofe.app.ui.navigation.openTab
import com.miprofe.app.ui.panelViewModel
import com.miprofe.app.ui.screens.SendProposalDialog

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
    val proposalsFilterIndex = viewModel.proposalsFilterIndex

    val myProposals = remember(state.proposals, coachUser.id) {
        state.proposals.filter { it.emisorId == coachUser.id || it.receptorId == coachUser.id }
    }
    val activeStudentsCount = remember(myProposals) {
        myProposals.count { it.estado == ProposalStatus.ACEPTADA }
    }
    val pendingProposalsCount = remember(myProposals) {
        myProposals.count { it.estado == ProposalStatus.PENDIENTE }
    }
    val filteredProposals = remember(myProposals, proposalsFilterIndex) {
        when (proposalsFilterIndex) {
            1 -> myProposals.filter { it.estado == ProposalStatus.PENDIENTE }
            2 -> myProposals.filter { it.estado == ProposalStatus.ACEPTADA }
            else -> myProposals
        }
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

    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(CoachTab.RESUMEN, "Resumen", Icons.Default.Dashboard),
            PanelTab(CoachTab.SOLICITUDES, "Solicitudes", Icons.Default.Campaign, badge = matchingOpenRequests.size),
            PanelTab(CoachTab.PROPUESTAS, "Propuestas", Icons.Default.Inbox, badge = pendingProposalsCount, highlight = true),
            PanelTab(CoachTab.PERFIL, "Perfil", Icons.Default.Person)
        ),
        topBar = {
            MiProfeTopBar(
                user = coachUser,
                subtitle = coachUser.ubicacionBase.barrio,
                onSignOut = onSignOut
            )
        }
    ) { tab ->
        when (tab) {
            CoachTab.RESUMEN -> summaryTab(coachUser, profile, viewModel, suggestedStudents, matchingOpenRequests, activeStudentsCount, pendingProposalsCount, navController::openTab, { proposalTargetStudent = it })

            CoachTab.SOLICITUDES -> requestsTab(matchingOpenRequests, navController::openTab, { proposalTargetRequest = it })

            CoachTab.PROPUESTAS -> proposalsTab(state, coachUser, viewModel, myProposals, filteredProposals, activeStudentsCount, pendingProposalsCount, navController::openTab)

            CoachTab.PERFIL -> profileTab(state, coachUser, profile, viewModel, onOpenAvatarSetup)
        }
    }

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
