package com.miprofe.app.ui.screens.student

import com.miprofe.app.ui.screens.NoticesSheet
import com.miprofe.app.ui.screens.NoticeBell
import com.miprofe.app.domain.matching.Notices
import com.miprofe.app.ui.components.ownAvatar
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.saveable.rememberSaveable
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.ui.navigation.isOn
import com.miprofe.app.ui.screens.ProposalFlows
import com.miprofe.app.ui.screens.RejectStrip
import com.miprofe.app.ui.screens.SendProposalDialog
import com.miprofe.app.ui.screens.rememberNextSession
import com.miprofe.app.ui.screens.proposalList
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
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.matching.CoachVisibility
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelScaffold
import com.miprofe.app.ui.navigation.PanelIcons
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
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var publishSheetOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var openCoachId by rememberSaveable { mutableStateOf<String?>(null) }
    var openCoachFace by remember { mutableStateOf<Rect?>(null) }
    val touch = remember { TouchOrigin() }
    var closingRequest by remember { mutableStateOf<OpenRequest?>(null) }
    var proposalCoachId by rememberSaveable { mutableStateOf<String?>(null) }

    val filterModality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val maxBudgetText = viewModel.budgetOverride ?: profile.presupuestoMaxCop?.toString().orEmpty()
    val filterSpecialty = viewModel.filterSpecialty
    val minExpYears = viewModel.minExpYears
    val maxDistanceKm = viewModel.maxDistanceKm
    val comparedCoachIds = viewModel.comparedCoachIds
    val inbox = viewModel.inbox
    var noticesOpen by rememberSaveable { mutableStateOf(false) }

    val coachPairs = remember(state.users, state.coachProfiles) {
        CoachVisibility.visibleCoaches(state.users, state.coachProfiles)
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

    // Se guarda el id: la hoja sigue abierta al girar, también si los filtros ya no lo muestran.
    val proposalTargetCoach = proposalCoachId?.let { id ->
        searchResults.firstOrNull { it.user.id == id }
            ?: MatchingEngine.searchCoaches(
                coaches = coachPairs.filter { it.first.id == id },
                studentLocation = studentUser.ubicacionBase,
                studentSchedules = profile.horariosDisponibles,
                specialtyFilter = null,
                modality = null,
                maxBudgetCop = Int.MAX_VALUE,
                minExperienceYears = 0,
                maxDistanceKm = Double.MAX_VALUE
            ).firstOrNull()
    }

    val rejectingId = inbox.rejecting?.id
    val myProposals = remember(state.proposals, studentUser.id, rejectingId) {
        state.proposals.filter { it.id != rejectingId && (it.emisorId == studentUser.id || it.receptorId == studentUser.id) }
    }
    val pendingProposals = remember(myProposals, studentUser.id) {
        myProposals.filter { it.awaits(studentUser.id) }
            .sortedByDescending { it.fechaCreacion }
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

    val nextSession = rememberNextSession(myProposals, studentUser.id)
    val notices = remember(myProposals, state.reports, state.avisosVistos, state.reportesVistos) {
        Notices.of(myProposals, state.reports, studentUser.id, state.avisosVistos, state.reportesVistos)
    }
    val noticesReady = state.avisosVistos != null && !state.proposalsLoading && !state.reportsLoading
    val bell: @Composable () -> Unit = { NoticeBell(notices, noticesReady) { noticesOpen = true } }

    Box(touch.modifier) {
    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(StudentTab.EXPLORADOR, "Explorar", PanelIcons.Explorar),
            PanelTab(StudentTab.COMPARADOR, "Comparar", PanelIcons.Comparar, badge = comparedCoachIds.size),
            PanelTab(StudentTab.TABLON, "Tablón", PanelIcons.Megafono),
            PanelTab(StudentTab.BANDEJA, "Bandeja", PanelIcons.Bandeja, badge = pendingProposals.size),
            PanelTab(StudentTab.PERFIL, "Perfil", PanelIcons.Perfil, face = ownAvatar(studentUser))
        ),
        bottomStrip = { RejectStrip(inbox, studentUser.id, navController.isOn(StudentTab.BANDEJA)) }
    ) { tab ->
        when (tab) {
            StudentTab.EXPLORADOR -> exploreTab(nextSession, state, studentUser, profile, viewModel, coachPairs, searchResults, activeFiltersCount, pendingProposals, navController::openTab, { filtersExpanded = true }, { proposalCoachId = it.user.id }, { publishSheetOpen = true }, bell, { id, face -> openCoachFace = face; openCoachId = id })

            StudentTab.COMPARADOR -> compareTab(state, studentUser, profile, viewModel, coachPairs, navController::openTab, { proposalCoachId = it.user.id })

            StudentTab.TABLON -> boardTab(state, studentUser, profile, coachPairs, myOpenRequests, navController::openTab, { publishSheetOpen = true }, { editingId = it.id }, { closingRequest = it }, { proposalCoachId = it.user.id })

            StudentTab.BANDEJA -> proposalList(
                state, studentUser, inbox, myProposals,
                empty = {
                    CharacterEmptyState(
                        avatar = ownAvatar(studentUser),
                        stance = Stance.MANCUERNA,
                        speech = "Todavía nadie escribe. Mientras tanto, caliento",
                        actionLabel = "Explorar coaches",
                        onAction = { navController.openTab(StudentTab.EXPLORADOR) }
                    )
                },
                waiting = {
                    val asked = myProposals.map { if (it.emisorId == studentUser.id) it.receptorId else it.emisorId }.toSet()
                    val others = Suggestions.suggest(coachPairs, studentUser, profile, state.health).matches
                        .filter { it.user.id !in asked }.take(2)
                    if (others.isEmpty()) {
                        MiProfeSecondaryButton(
                            text = "Buscar otros coaches",
                            onClick = { navController.openTab(StudentTab.EXPLORADOR) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        others.forEach { match ->
                            PersonRow(match.user, match.reason, badge = true) {
                                MiProfeSecondaryButton(
                                    text = "Ver",
                                    height = 40.dp,
                                    onClick = { navController.openTab(StudentTab.EXPLORADOR) }
                                )
                            }
                        }
                    }
                }
            )

            StudentTab.PERFIL -> item {
                StudentProfileTab(state, studentUser, profile, viewModel, { inbox.commitReject(); onSignOut() }, onOpenAvatarSetup, onOpenStep)
            }
        }
    }

    }

    ProposalFlows(state, studentUser, inbox)

    if (noticesOpen) {
        // Al cerrar quedan vistos los nuevos; los reportes, por su propio campo.
        val markSeen = {
            noticesOpen = false
            val (reports, proposals) = notices.filter { it.isNew }.partition { it.proposal == null }
            viewModel.markNoticesSeen(proposals.map { it.key })
            if (reports.isNotEmpty()) viewModel.markReportsSeen(reports.map { it.key })
        }
        NoticesSheet(notices, studentUser, state.users, onClose = markSeen) { notice ->
            markSeen()
            notice.proposal?.let {
                inbox.filter = Notices.filterFor(it)
                navController.openTab(StudentTab.BANDEJA)
            }
        }
    }

    // Antes de la propuesta: así "Contactar" la abre encima del coach.
    searchResults.firstOrNull { it.user.id == openCoachId }?.let { res ->
        val compared = res.user.id in comparedCoachIds
        CoachScreen(
            res = res,
            match = Suggestions.evaluate(res.user, res.profile, studentUser, profile, state.health),
            showDistance = filterModality != TrainingModality.VIRTUAL && studentUser.ubicacionBase.barrio.isNotBlank(),
            compared = compared,
            canCompare = compared || comparedCoachIds.size < 3,
            face = openCoachFace,
            onContact = { proposalCoachId = res.user.id },
            onCompare = { viewModel.toggleCompared(res.user.id) },
            onDismiss = { openCoachId = null }
        )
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
            diagnostic = coachRes.profile.ofertaInicial,
            onDismiss = { proposalCoachId = null },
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
                proposalCoachId = null
            }
        )
    }

    if (publishSheetOpen) {
        PublishRequestSheet(state, studentUser, profile, viewModel.publishOpenRequest, origin = touch.last) { publishSheetOpen = false }
    }

    myOpenRequests.firstOrNull { it.id == editingId }?.let { req ->
        PublishRequestSheet(
            state, studentUser, profile,
            onPublish = { o, e, z, h, b, m, d ->
                viewModel.updateOpenRequest(
                    req.copy(objetivo = o, especialidad = e, zona = z, horario = h, presupuestoCop = b, modalidad = m, descripcion = d)
                )
            },
            editing = req,
            origin = touch.last
        ) { editingId = null }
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
