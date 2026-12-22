package com.miprofe.app.ui.screens.student

import com.miprofe.app.ui.screens.SendProposalDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelScaffold
import com.miprofe.app.ui.navigation.PanelTab
import com.miprofe.app.ui.navigation.openTab
import com.miprofe.app.ui.panelViewModel

internal enum class StudentTab { EXPLORADOR, COMPARADOR, TABLON, BANDEJA, PERFIL }

@Composable
fun StudentPanelScreen(
    state: MiProfeUiState,
    studentUser: User,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    onOpenStep: (String) -> Unit,
    viewModel: StudentViewModel = panelViewModel("student:${studentUser.id}") { StudentViewModel(it, studentUser.id) }
) {
    val profile = state.studentProfiles[studentUser.id] ?: StudentProfile(userId = studentUser.id)
    val navController = rememberNavController()
    var filtersExpanded by remember { mutableStateOf(false) }
    var publishSheetOpen by remember { mutableStateOf(false) }
    var proposalTargetCoach by remember { mutableStateOf<CoachSearchResult?>(null) }

    val filterModality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val maxBudgetText = viewModel.budgetOverride ?: profile.presupuestoMaxCop?.toString().orEmpty()
    val filterSpecialty = viewModel.filterSpecialty
    val minExpYears = viewModel.minExpYears
    val maxDistanceKm = viewModel.maxDistanceKm
    val comparedCoachIds = viewModel.comparedCoachIds
    val inboxFilterIndex = viewModel.inboxFilterIndex

    val coachPairs = remember(state.users, state.coachProfiles) {
        state.users.filter { it.rol == UserRole.COACH }.mapNotNull { u ->
            state.coachProfiles[u.id]?.let { u to it }
        }
    }

    val searchResults = remember(
        coachPairs,
        studentUser.ubicacionBase,
        profile.horariosDisponibles,
        filterSpecialty,
        filterModality,
        maxBudgetText,
        minExpYears,
        maxDistanceKm
    ) {
        MatchingEngine.searchCoaches(
            coaches = coachPairs,
            studentLocation = studentUser.ubicacionBase,
            studentSchedules = profile.horariosDisponibles,
            specialtyFilter = filterSpecialty,
            modality = filterModality,
            maxBudgetCop = maxBudgetText.toIntOrNull() ?: Int.MAX_VALUE,
            minExperienceYears = minExpYears,
            maxDistanceKm = maxDistanceKm
        )
    }

    val myProposals = remember(state.proposals, studentUser.id) {
        state.proposals.filter { it.emisorId == studentUser.id || it.receptorId == studentUser.id }
    }
    val pendingInboxCount = remember(myProposals, studentUser.id) {
        myProposals.count { it.receptorId == studentUser.id && it.estado == ProposalStatus.PENDIENTE }
    }
    val acceptedInboxCount = remember(myProposals) {
        myProposals.count { it.estado == ProposalStatus.ACEPTADA }
    }
    val filteredProposals = remember(myProposals, inboxFilterIndex) {
        when (inboxFilterIndex) {
            1 -> myProposals.filter { it.estado == ProposalStatus.PENDIENTE }
            2 -> myProposals.filter { it.estado == ProposalStatus.ACEPTADA }
            else -> myProposals
        }
    }

    val myOpenRequests = remember(state.openRequests, studentUser.id) {
        state.openRequests.filter { it.alumnoId == studentUser.id }
    }

    val activeFiltersCount = remember(filterSpecialty, minExpYears, maxDistanceKm) {
        var c = 0
        if (filterSpecialty != null) c++
        if (minExpYears > 0) c++
        if (maxDistanceKm < 15.0) c++
        c
    }

    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(StudentTab.EXPLORADOR, "Explorar", Icons.Default.Search),
            PanelTab(StudentTab.COMPARADOR, "Comparar", Icons.AutoMirrored.Filled.CompareArrows, badge = comparedCoachIds.size),
            PanelTab(StudentTab.TABLON, "Tablón", Icons.Default.Campaign),
            PanelTab(StudentTab.BANDEJA, "Bandeja", Icons.Default.Inbox, badge = pendingInboxCount, highlight = true),
            PanelTab(StudentTab.PERFIL, "Perfil", Icons.Default.Person)
        ),
        topBar = {
            MiProfeTopBar(
                user = studentUser,
                subtitle = studentUser.ubicacionBase.barrio.ifBlank { profile.ciudad },
                onSignOut = onSignOut
            )
        }
    ) { tab ->
        when (tab) {
            StudentTab.EXPLORADOR -> exploreTab(state, studentUser, profile, viewModel, coachPairs, searchResults, activeFiltersCount, pendingInboxCount, navController::openTab, { filtersExpanded = true }, { proposalTargetCoach = it })

            StudentTab.COMPARADOR -> compareTab(studentUser, profile, viewModel, coachPairs, searchResults, navController::openTab, { proposalTargetCoach = it })

            StudentTab.TABLON -> boardTab(myOpenRequests, { publishSheetOpen = true })

            StudentTab.BANDEJA -> inboxTab(state, studentUser, viewModel, myProposals, filteredProposals, acceptedInboxCount, navController::openTab)

            StudentTab.PERFIL -> profileTab(state, studentUser, profile, viewModel, onOpenAvatarSetup, onOpenStep)
        }
    }

    proposalTargetCoach?.let { coachRes ->
        SendProposalDialog(
            targetName = coachRes.user.nombre,
            defaultRate = coachRes.tarifaEfectivaCop,
            defaultSchedule = profile.horariosDisponibles.firstOrNull()?.let { "${it.dia} ${it.franja}" } .orEmpty(),
            defaultDiscount = if (coachRes.profile.descuentoActivo.habilitado) coachRes.profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetCoach = null },
            onConfirm = { msg, rate, discount, schedule ->
                viewModel.sendProposal(
                    coachRes.user.id,
                    coachRes.user.nombre,
                    ProposalType.ALUMNO_A_COACH,
                    null,
                    msg,
                    rate,
                    discount,
                    schedule
                )
                proposalTargetCoach = null
            }
        )
    }

    if (publishSheetOpen) {
        MiProfeSheet(onDismissRequest = { publishSheetOpen = false }) { close ->
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp)
                    .navigationBarsPadding()
            ) {
                OpenRequestPublisher(
                    defaultObjetivo = profile.objetivo,
                    defaultZona = studentUser.ubicacionBase.barrio,
                    defaultEspecialidad = profile.disciplinaDeseada,
                    defaultHorario = profile.horariosDisponibles.firstOrNull()?.let { "${it.dia} ${it.franja}" }.orEmpty(),
                    defaultBudget = profile.presupuestoMaxCop,
                    defaultModality = profile.modalidadPreferida,
                    objetivos = state.objetivosCatalog,
                    especialidades = state.especialidadesCatalog,
                    onPublish = { o, e, z, h, b, m, d ->
                        viewModel.publishOpenRequest(o, e, z, h, b, m, d)
                        close { publishSheetOpen = false }
                    }
                )
            }
        }
    }

    if (filtersExpanded) {
        ExploreFiltersSheet(
            initialModalidad = filterModality,
            initialBudgetText = maxBudgetText,
            initialDistanceKm = maxDistanceKm,
            initialMinExpYears = minExpYears,
            defaultModalidad = profile.modalidadPreferida,
            defaultBudgetText = profile.presupuestoMaxCop?.toString().orEmpty(),
            onApply = { modalidad, budget, km, yrs ->
                viewModel.modalityOverride = modalidad
                viewModel.modalityFiltered = true
                viewModel.budgetOverride = budget
                viewModel.maxDistanceKm = km
                viewModel.minExpYears = yrs
                filtersExpanded = false
            },
            onDismiss = { filtersExpanded = false }
        )
    }
}
