package com.miprofe.app.ui.screens.student

import com.miprofe.app.ui.screens.SendProposalDialog
import androidx.compose.foundation.layout.*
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
import androidx.navigation.compose.currentBackStackEntryAsState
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
    var editingRequest by remember { mutableStateOf<OpenRequest?>(null) }
    var closingRequest by remember { mutableStateOf<OpenRequest?>(null) }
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
    val pendingProposals = remember(myProposals, studentUser.id) {
        myProposals.filter { it.receptorId == studentUser.id && it.estado == ProposalStatus.PENDIENTE }
            .sortedByDescending { it.fechaCreacion }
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
            PanelTab(StudentTab.BANDEJA, "Bandeja", Icons.Default.Inbox, badge = pendingProposals.size, highlight = true),
            PanelTab(StudentTab.PERFIL, "Perfil", Icons.Default.Person)
        ),
        topBar = {
            // Explorar, Comparar y Tablón llevan su propio encabezado.
            val route = navController.currentBackStackEntryAsState().value?.destination?.route
            if (route == StudentTab.BANDEJA.name || route == StudentTab.PERFIL.name) {
                MiProfeTopBar(
                    user = studentUser,
                    subtitle = studentUser.ubicacionBase.barrio.ifBlank { profile.ciudad },
                    onSignOut = onSignOut
                )
            }
        }
    ) { tab ->
        when (tab) {
            StudentTab.EXPLORADOR -> exploreTab(state, studentUser, profile, viewModel, coachPairs, searchResults, activeFiltersCount, pendingProposals, navController::openTab, { filtersExpanded = true }, { proposalTargetCoach = it }, { publishSheetOpen = true })

            StudentTab.COMPARADOR -> compareTab(state, studentUser, profile, viewModel, coachPairs, navController::openTab, { proposalTargetCoach = it })

            StudentTab.TABLON -> boardTab(state, studentUser, profile, coachPairs, myOpenRequests, navController::openTab, { publishSheetOpen = true }, { editingRequest = it }, { closingRequest = it }, { proposalTargetCoach = it })

            StudentTab.BANDEJA -> inboxTab(state, studentUser, viewModel, myProposals, filteredProposals, acceptedInboxCount, navController::openTab)

            StudentTab.PERFIL -> profileTab(state, studentUser, profile, viewModel, onOpenAvatarSetup, onOpenStep)
        }
    }

    proposalTargetCoach?.let { coachRes ->
        SendProposalDialog(
            targetName = coachRes.user.nombre,
            avatar = publicAvatar(coachRes.user),
            isCoachSender = false,
            scheduleSummary = profile.horariosDisponibles.joinToString(", ") { "${it.dia} ${it.franja}" },
            budgetCop = profile.presupuestoMaxCop,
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
        PublishRequestSheet(state, studentUser, profile, viewModel.publishOpenRequest) { publishSheetOpen = false }
    }

    editingRequest?.let { req ->
        PublishRequestSheet(
            state, studentUser, profile,
            onPublish = { o, e, z, h, b, m, d ->
                viewModel.updateOpenRequest(
                    req.copy(objetivo = o, especialidad = e, zona = z, horario = h, presupuestoCop = b, modalidad = m, descripcion = d)
                )
            },
            editing = req
        ) { editingRequest = null }
    }

    closingRequest?.let { req ->
        MiProfeDialog(onDismissRequest = { closingRequest = null }) { close ->
            Text("¿Cerrar este aviso?", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text("Los profes dejan de verlo y no lo puedes reabrir.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            MiProfePrimaryButton(
                text = "Cerrar aviso",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    close {
                        viewModel.closeOpenRequest(req.id)
                        closingRequest = null
                    }
                }
            )
            TextButton(onClick = { close { closingRequest = null } }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancelar")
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
