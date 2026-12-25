package com.miprofe.app.ui.screens.admin

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.AdminBoard
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.ZoneCount
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelIcons
import com.miprofe.app.ui.navigation.PanelScaffold
import com.miprofe.app.ui.navigation.PanelTab
import com.miprofe.app.ui.navigation.openTab
import com.miprofe.app.ui.panelViewModel
import com.miprofe.app.ui.screens.student.PersonRow

internal enum class AdminTab { RED, VERIFICACION, REPORTES, CATALOGOS }

@Composable
fun AdminPanelScreen(
    state: MiProfeUiState,
    adminUser: User,
    onSignOut: () -> Unit,
    viewModel: AdminViewModel = panelViewModel("admin:${adminUser.id}") { AdminViewModel(it) }
) {
    val navController = rememberNavController()
    var showApp by rememberSaveable { mutableStateOf(false) }
    var openCaseId by rememberSaveable { mutableStateOf<String?>(null) }
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    var rejectingId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmAction by rememberSaveable { mutableStateOf(CoachAction.PAUSE) }
    var confirmId by rememberSaveable { mutableStateOf<String?>(null) }

    val coaches = remember(state.users) { state.users.filter { it.rol == UserRole.COACH } }
    val students = remember(state.users) { state.users.filter { it.rol == UserRole.ALUMNO } }
    val pendingCoaches = remember(coaches) {
        coaches.filter { it.estadoVerificacion == VerificationStatus.PENDIENTE }.sortedBy { it.fechaRegistro }
    }
    val cases = remember(state.reports) { AdminBoard.coachCases(state.reports) }
    val issues = remember(state.reports) { AdminBoard.appIssues(state.reports) }
    val sessions = remember(state.proposals) { state.proposals.count { it.activa } }

    val demand = remember(state.openRequests, state.studentProfiles) {
        (state.openRequests.map { it.especialidad } + state.studentProfiles.values.flatMap { it.especialidadesInteres })
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(4)
            .map { GymCatalogs.especialidadLabel(it.key) to it.value }
    }

    val zones = remember(coaches, students, state.coachProfiles) {
        val visible = coaches.filterNot { it.pausado }.mapNotNull { state.coachProfiles[it.id] }
        GymCatalogs.zonasValleAburra.map { zone ->
            ZoneCount(
                zone.nombre,
                students.count { GymCatalogs.sameZone(it.ubicacionBase.barrio, zone.nombre) },
                visible.count { cp -> cp.zonasCobertura.any { GymCatalogs.sameZone(it, zone.nombre) } }
            )
        }.filter { it.students > 0 || it.coaches > 0 }.sortedByDescending { it.students + it.coaches }
    }

    fun openCase(coachId: String) {
        openCaseId = coachId
    }

    // Primero lo reportado, luego los errores sin atender y al final quien espera verificación.
    val pendings = cases.map { case ->
        val coach = state.users.firstOrNull { it.id == case.key }
        val n = case.reports.size
        Pending(
            title = (if (n == 1) "Un reporte" else "${AdminBoard.word(n).replaceFirstChar { it.uppercase() }} reportes") +
                " sobre ${coach?.nombre ?: "una cuenta eliminada"}",
            detail = (if (case.people == 1) "De un alumno" else "De ${AdminBoard.word(case.people)} alumnos distintos") +
                ", el último ${whenWas(case.latest)}",
            face = publicAvatar(coach),
            urgent = case.key == cases.first().key,
            action = "Revisar"
        ) {
            showApp = false
            navController.openTab(AdminTab.REPORTES)
            openCase(case.key)
        }
    } + issues.filterNot { it.inRepair }.map { issue ->
        Pending(issue.title, "Le pasó a ${AdminBoard.count(issue.people, "persona", "personas")}", null, false, "Ver") {
            showApp = true
            navController.openTab(AdminTab.REPORTES)
        }
    } + pendingCoaches.map { coach ->
        Pending(
            "${coach.nombre.trim().substringBefore(' ')} espera verificación",
            coachLine(state, coach),
            publicAvatar(coach),
            false,
            "Ver"
        ) { navController.openTab(AdminTab.VERIFICACION) }
    }

    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(AdminTab.RED, "Red", PanelIcons.Metricas),
            PanelTab(AdminTab.VERIFICACION, "Verificar", PanelIcons.Verificar, badge = pendingCoaches.size),
            PanelTab(AdminTab.REPORTES, "Reportes", PanelIcons.Reportes, badge = cases.size + issues.size),
            PanelTab(AdminTab.CATALOGOS, "Catálogos", PanelIcons.Catalogos)
        )
    ) { tab ->
        when (tab) {
            AdminTab.RED -> networkTab(pendings, ownAvatar(adminUser), { accountOpen = true }, coaches.size, students.size, sessions, demand, zones)

            AdminTab.VERIFICACION -> verificationTab(state, coaches, viewModel, ownAvatar(adminUser), { rejectingId = it }) { action, id ->
                confirmAction = action
                confirmId = id
            }

            AdminTab.REPORTES -> reportsTab(state, viewModel, ownAvatar(adminUser), cases, issues, showApp, { showApp = it }, ::openCase)

            AdminTab.CATALOGOS -> catalogTab(state, coaches, viewModel)
        }
    }

    openCaseId?.let { id ->
        CaseSheet(state, id, cases.firstOrNull { it.key == id }, viewModel) { openCaseId = null }
    }
    coaches.firstOrNull { it.id == rejectingId }?.let { coach ->
        RejectSheet(coach, viewModel) { rejectingId = null }
    }
    coaches.firstOrNull { it.id == confirmId }?.let { coach ->
        ConfirmCoachDialog(confirmAction, coach, viewModel) { confirmId = null }
    }
    if (accountOpen) {
        AccountSheet(adminUser, dirty = false, onDismiss = { accountOpen = false }, onSignOut = onSignOut, onReport = null) {
            PersonRow(adminUser, adminUser.email)
        }
    }
}
