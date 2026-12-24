package com.miprofe.app.ui.screens.admin

import com.miprofe.app.ui.components.ownAvatar
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.ProposalStatus
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelScaffold
import com.miprofe.app.ui.navigation.PanelIcons
import com.miprofe.app.ui.navigation.PanelTab
import com.miprofe.app.ui.navigation.openTab
import com.miprofe.app.ui.panelViewModel

internal enum class AdminTab { METRICAS, VERIFICACION, CATALOGOS }

@Composable
fun AdminPanelScreen(
    state: MiProfeUiState,
    adminUser: User,
    onSignOut: () -> Unit,
    viewModel: AdminViewModel = panelViewModel("admin:${adminUser.id}") { AdminViewModel(it) }
) {
    val navController = rememberNavController()

    val coaches = remember(state.users) { state.users.filter { it.rol == UserRole.COACH } }
    val students = remember(state.users) { state.users.filter { it.rol == UserRole.ALUMNO } }
    val pendingCoachesCount = remember(coaches) {
        coaches.count { it.estadoVerificacion == VerificationStatus.PENDIENTE }
    }
    val acceptedCount = remember(state.proposals) { state.proposals.count { it.estado == ProposalStatus.ACEPTADA } }
    val acceptanceRate = remember(state.proposals, acceptedCount) {
        if (state.proposals.isEmpty()) 0 else (acceptedCount * 100 / state.proposals.size)
    }

    val demandBySpecialty = remember(state.openRequests, state.studentProfiles) {
        val counts = mutableMapOf<String, Int>()
        state.openRequests.forEach { counts[it.especialidad] = (counts[it.especialidad] ?: 0) + 1 }
        state.studentProfiles.values.forEach { sp ->
            sp.especialidadesInteres.forEach { esp -> counts[esp] = (counts[esp] ?: 0) + 1 }
        }
        counts.entries.sortedByDescending { it.value }
    }

    val zoneBalance = remember(coaches, students, state.coachProfiles) {
        GymCatalogs.zonasValleAburra.map { zone ->
            val coachSupply = state.coachProfiles.values.count { cp ->
                cp.zonasCobertura.any { GymCatalogs.sameZone(it, zone.nombre) }
            }
            val studentDemand = students.count { GymCatalogs.sameZone(it.ubicacionBase.barrio, zone.nombre) }
            Triple(zone.nombre, coachSupply, studentDemand)
        }.filter { it.second > 0 || it.third > 0 }
    }

    PanelScaffold(
        navController = navController,
        tabs = listOf(
            PanelTab(AdminTab.METRICAS, "Métricas", PanelIcons.Metricas),
            PanelTab(AdminTab.VERIFICACION, "Verificación", PanelIcons.Verificar, badge = pendingCoachesCount, highlight = true),
            PanelTab(AdminTab.CATALOGOS, "Gobernanza", PanelIcons.Catalogos)
        ),
        topBar = {
            MiProfeTopBar(
                user = adminUser,
                subtitle = if (state.firebaseSynced) "Firestore conectado" else "Modo local / semilla",
                onSignOut = onSignOut
            )
        }
    ) { tab ->
        when (tab) {
            AdminTab.METRICAS -> metricsTab(coaches, students, pendingCoachesCount, acceptanceRate, demandBySpecialty, zoneBalance, navController::openTab)

            AdminTab.VERIFICACION -> verificationTab(state, coaches, viewModel)

            AdminTab.CATALOGOS -> catalogTab(state, viewModel, ownAvatar(adminUser))
        }
    }
}
