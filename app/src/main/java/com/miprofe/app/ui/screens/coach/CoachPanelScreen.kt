package com.miprofe.app.ui.screens.coach

import com.miprofe.app.ui.screens.NoticesSheet
import com.miprofe.app.ui.screens.NoticeBell
import com.miprofe.app.domain.matching.Notices
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.miprofe.app.domain.matching.CoachWeek
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.ScheduleFit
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
import com.miprofe.app.domain.matching.CoachVisibility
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
    onPublish: () -> Unit,
    viewModel: CoachViewModel = panelViewModel("coach:${coachUser.id}") { CoachViewModel(it) }
) {
    val profile = state.coachProfiles[coachUser.id] ?: CoachProfile(userId = coachUser.id)
    val navController = rememberNavController()
    var requestTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var studentTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var editSchedule by rememberSaveable { mutableStateOf(false) }
    var recentFirst by rememberSaveable { mutableStateOf(false) }
    var requestModality by rememberSaveable { mutableStateOf<TrainingModality?>(null) }
    var onlyMyZones by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val inbox = viewModel.inbox
    var noticesOpen by rememberSaveable { mutableStateOf(false) }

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
    // Los domicilios se abren con la verificación.
    val reviewed = coachUser.estadoVerificacion == VerificationStatus.VERIFICADO
    // Quien no puede enviar propuestas no recibe sugerencias.
    val suggestedStudents = remember(coachUser, profile, studentPairs, state.proposals) {
        if (!CoachVisibility.canSendProposals(coachUser, profile)) return@remember emptyList()
        val taken = CoachWeek.taken(state.proposals, coachUser.id)
        MatchingEngine.suggestStudentsForCoach(coachUser, profile, studentPairs)
            .filter { it.user.id !in taken && (reviewed || it.profile.modalidadPreferida != TrainingModality.DOMICILIO) }
            .sortedWith(compareByDescending<StudentSuggestion> { it.coincideHorario }.thenByDescending { it.coincideZona })
    }

    val relatedRequests = remember(state.openRequests, profile) {
        state.openRequests.filter { req ->
            req.estado == OpenRequestStatus.ABIERTA &&
                (profile.covers(req) || req.especialidad in profile.especialidades)
        }
    }
    val matchingOpenRequests = remember(relatedRequests, reviewed) {
        relatedRequests.filter { reviewed || it.modalidad != TrainingModality.DOMICILIO }
    }
    val taken = remember(state.proposals, coachUser.id) { CoachWeek.taken(state.proposals, coachUser.id) }
    val shownRequests = remember(matchingOpenRequests, profile, recentFirst, requestModality, onlyMyZones) {
        val filtered = matchingOpenRequests.filter {
            (requestModality == null || it.modalidad == requestModality) && (!onlyMyZones || profile.covers(it))
        }
        val newest = filtered.sortedByDescending { it.fechaCreacion }
        if (recentFirst) newest else bestFirst(newest, profile)
    }

    val proposalTargetRequest = matchingOpenRequests.firstOrNull { it.id == requestTargetId }
    val proposalTargetStudent = suggestedStudents.firstOrNull { it.user.id == studentTargetId }

    val nextSession = rememberNextSession(myProposals, coachUser.id)
    val notices = remember(myProposals, state.reports, state.avisosVistos, state.reportesVistos) {
        Notices.of(myProposals, state.reports, coachUser.id, state.avisosVistos, state.reportesVistos)
    }
    val noticesReady = state.avisosVistos != null && !state.proposalsLoading && !state.reportsLoading
    val bell: @Composable () -> Unit = { NoticeBell(notices, noticesReady) { noticesOpen = true } }

    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(CoachTab.RESUMEN, "Resumen", PanelIcons.Resumen),
            PanelTab(CoachTab.SOLICITUDES, "Solicitudes", PanelIcons.Megafono, badge = matchingOpenRequests.count { it.alumnoId !in taken }),
            PanelTab(CoachTab.PROPUESTAS, "Propuestas", PanelIcons.Bandeja, badge = pendingProposalsCount),
            PanelTab(CoachTab.PERFIL, "Perfil", PanelIcons.Perfil, face = ownAvatar(coachUser))
        ),
        bottomStrip = { RejectStrip(inbox, coachUser.id, navController.isOn(CoachTab.PROPUESTAS)) }
    ) { tab ->
        when (tab) {
            CoachTab.RESUMEN -> summaryTab(
                state, nextSession, coachUser, profile, viewModel, suggestedStudents, activeStudentsCount, myProposals.count { it.estado == ProposalStatus.PENDIENTE },
                goTo = navController::openTab,
                onEditSchedule = { editSchedule = true; navController.openTab(CoachTab.PERFIL) },
                onPropose = { studentTargetId = it.user.id },
                onPublish = onPublish,
                bell = bell
            )

            CoachTab.SOLICITUDES -> requestsTab(
                coachUser, profile, shownRequests, matchingOpenRequests.size, relatedRequests.size - matchingOpenRequests.size, taken, state.users, state.requestsLoading,
                recentFirst = recentFirst,
                onOrder = { recentFirst = it },
                activeFilters = listOf(requestModality != null, onlyMyZones).count { it },
                onFilters = { filtersOpen = true },
                onClearFilters = { requestModality = null; onlyMyZones = false },
                goTo = navController::openTab,
                onSeeProposal = { studentId ->
                    inbox.filter = if (myProposals.any { it.activa && it.otherId(coachUser.id) == studentId }) 1 else 0
                    navController.openTab(CoachTab.PROPUESTAS)
                },
                onApply = { requestTargetId = it.id },
                onPublish = onPublish
            )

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
                                listOf(GymCatalogs.objetivoLabel(req.objetivo), req.zona, "hasta ${formatCopShort(req.presupuestoCop)}")
                                    .filter { it.isNotBlank() }.joinToString()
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
                CoachProfileTab(
                    state, coachUser, profile, viewModel, { inbox.commitReject(); onSignOut() }, onOpenAvatarSetup,
                    openSchedule = editSchedule, onScheduleOpened = { editSchedule = false }
                )
            }
        }
    }

    ProposalFlows(state, coachUser, inbox)

    if (noticesOpen) {
        // Al cerrar quedan vistos los nuevos; los reportes, por su propio campo.
        val markSeen = {
            noticesOpen = false
            val (reports, proposals) = notices.filter { it.isNew }.partition { it.proposal == null }
            viewModel.markNoticesSeen(proposals.map { it.key })
            if (reports.isNotEmpty()) viewModel.markReportsSeen(reports.map { it.key })
        }
        NoticesSheet(notices, coachUser, state.users, onClose = markSeen) { notice ->
            markSeen()
            notice.proposal?.let {
                inbox.filter = Notices.filterFor(it)
                navController.openTab(CoachTab.PROPUESTAS)
            }
        }
    }

    if (filtersOpen) {
        RequestFilters(requestModality, onlyMyZones, onDismiss = { filtersOpen = false }) { modality, zones ->
            requestModality = modality
            onlyMyZones = zones
            filtersOpen = false
        }
    }

    proposalTargetRequest?.let { req ->
        val days = ScheduleFit.days(req.horario, coachSchedulesToPairs(profile.disponibilidadHoraria))
        val otherDay = days != null && days.miss.isNotEmpty()
        SendProposalDialog(
            targetName = req.alumnoNombre,
            avatar = publicAvatar(state.users.firstOrNull { it.id == req.alumnoId }),
            isCoachSender = true,
            scheduleSummary = req.horario,
            budgetCop = req.presupuestoCop,
            defaultRate = MatchingEngine.effectiveRateCop(profile, req.modalidad),
            defaultSchedule = if (days == null || !otherDay) req.horario else {
                if (days.fit.isNotEmpty()) Schedule.write(days.fit)
                else CoachWeek.firstFree(CoachWeek.coachSlots(profile.disponibilidadHoraria))
            },
            otherDay = otherDay,
            diagnostic = profile.ofertaInicial,
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { requestTargetId = null },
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
                requestTargetId = null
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
            defaultRate = MatchingEngine.effectiveRateCop(profile, suggestion.profile.modalidadPreferida ?: profile.modalidades.firstOrNull() ?: TrainingModality.PRESENCIAL),
            defaultSchedule = CoachWeek.proposalSchedule(
                CoachWeek.coachSlots(profile.disponibilidadHoraria),
                CoachWeek.studentSlots(suggestion.profile.horariosDisponibles)
            ),
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { studentTargetId = null },
            otherDay = !suggestion.coincideHorario,
            diagnostic = profile.ofertaInicial,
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
                studentTargetId = null
            }
        )
    }
}
