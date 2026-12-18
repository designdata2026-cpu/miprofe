package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.ProposalStatus
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeNavy
import com.miprofe.app.ui.theme.MiProfeTextMuted

private enum class AdminTab(val label: String) {
    METRICAS("Métricas"),
    VERIFICACION("Verificación"),
    CATALOGOS("Gobernanza")
}

@Composable
fun AdminPanelScreen(
    state: MiProfeUiState,
    adminUser: User,
    onSignOut: () -> Unit,
    onVerifyCoach: (String, VerificationStatus) -> Unit,
    onToggleUserActive: (String) -> Unit,
    onResolveReport: (String) -> Unit,
    onAddSpecialty: (String, String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(AdminTab.METRICAS) }

    val coaches = remember(state.users) { state.users.filter { it.rol == UserRole.COACH } }
    val students = remember(state.users) { state.users.filter { it.rol == UserRole.ALUMNO } }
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
                cp.zonasCobertura.any { it.equals(zone.nombre, ignoreCase = true) }
            }
            val studentDemand = students.count { it.ubicacionBase.barrio.equals(zone.nombre, ignoreCase = true) }
            Triple(zone.nombre, coachSupply, studentDemand)
        }.filter { it.second > 0 || it.third > 0 }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MiProfeTopBar(
                user = adminUser,
                subtitle = if (state.firebaseSynced) "Firestore conectado" else "Modo local / semilla",
                onSignOut = onSignOut
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MiProfeNavy,
                contentColor = Color.White
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MiProfeNavy,
                    selectedTextColor = MiProfeLime,
                    indicatorColor = MiProfeLime,
                    unselectedIconColor = Color(0xFF94A3B8),
                    unselectedTextColor = Color(0xFF94A3B8)
                )
                NavigationBarItem(
                    selected = selectedTab == AdminTab.METRICAS,
                    onClick = { selectedTab = AdminTab.METRICAS },
                    icon = { Icon(Icons.Default.Analytics, null) },
                    label = { Text("Métricas") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == AdminTab.VERIFICACION,
                    onClick = { selectedTab = AdminTab.VERIFICACION },
                    icon = { Icon(Icons.Default.VerifiedUser, null) },
                    label = { Text("Verificación") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == AdminTab.CATALOGOS,
                    onClick = { selectedTab = AdminTab.CATALOGOS },
                    icon = { Icon(Icons.Default.Category, null) },
                    label = { Text("Gobernanza") },
                    colors = navColors
                )
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            label = "admin_tab_anim"
        ) { tab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    AdminTab.METRICAS -> {
                        item {
                            AnimatedEntrance {
                                GymHeroBanner(
                                    title = "Torre de Control · Mi Profe",
                                    subtitle = "Métricas de tracción, verificación y gobernanza en tiempo real",
                                    badgeText = "ADMIN · RED VALLE DE ABURRÁ"
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnimatedKpiCard("Coaches", coaches.size, modifier = Modifier.weight(1f))
                                AnimatedKpiCard("Alumnos", students.size, modifier = Modifier.weight(1f))
                                AnimatedKpiCard("Aceptación", acceptanceRate, suffix = "%", modifier = Modifier.weight(1f))
                            }
                        }

                        item {
                            SectionCard(
                                title = "Especialidades de gimnasio con mayor demanda",
                                subtitle = "Basado en intereses de alumnos y solicitudes abiertas"
                            ) {
                                demandBySpecialty.forEach { (key, count) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(GymCatalogs.especialidadLabel(key), style = MaterialTheme.typography.bodyMedium)
                                        Text("$count solicitudes/intereses", fontWeight = FontWeight.Bold, color = MiProfeNavy)
                                    }
                                }
                            }
                        }

                        item {
                            SectionCard(
                                title = "Balance oferta vs demanda · Valle de Aburrá",
                                subtitle = "Cobertura de coaches vs alumnos por zona"
                            ) {
                                zoneBalance.forEach { (zone, supply, demand) ->
                                    val statusText = when {
                                        demand > supply -> "Déficit de coaches"
                                        supply > 0 && demand == 0 -> "Alta oferta"
                                        else -> "Equilibrado"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(zone, fontWeight = FontWeight.SemiBold)
                                        Text("$supply coaches / $demand alumnos · $statusText", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.VERIFICACION -> {
                        item {
                            Text(
                                text = "Protocolo de verificación de Coaches (${coaches.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeNavy
                            )
                        }
                        items(coaches, key = { it.id }) { coach ->
                            val cp = state.coachProfiles[coach.id]
                            SectionCard(
                                title = "${coach.nombre} · ${coach.ubicacionBase.barrio}",
                                subtitle = "${coach.email} · ${cp?.anosExperiencia ?: 0} años exp."
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VerificationBadge(coach.estadoVerificacion)
                                    Text(
                                        if (coach.activo) "Cuenta activa" else "Suspendida",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiProfeTextMuted
                                    )
                                }
                                cp?.estudios?.forEach { est ->
                                    Text(
                                        "Título: ${est.titulo} (${est.institucion}, ${est.ano})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onVerifyCoach(coach.id, VerificationStatus.VERIFICADO) }) {
                                        Text("Verificar")
                                    }
                                    OutlinedButton(onClick = { onVerifyCoach(coach.id, VerificationStatus.RECHAZADO) }) {
                                        Text("Rechazar")
                                    }
                                    TextButton(onClick = { onToggleUserActive(coach.id) }) {
                                        Text(if (coach.activo) "Suspender" else "Reactivar")
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.CATALOGOS -> {
                        item {
                            var newKey by remember { mutableStateOf("") }
                            var newLabel by remember { mutableStateOf("") }
                            SectionCard(
                                title = "Control maestro de catálogos de gimnasio",
                                subtitle = "Especialidades permitidas en la plataforma"
                            ) {
                                state.especialidadesCatalog.forEach { cat ->
                                    Text("• ${cat.label} (${cat.key})", style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedTextField(
                                    value = newKey,
                                    onValueChange = { newKey = it },
                                    label = { Text("Clave (ej. powerlifting)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = newLabel,
                                    onValueChange = { newLabel = it },
                                    label = { Text("Nombre visible") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Button(onClick = {
                                    onAddSpecialty(newKey, newLabel)
                                    newKey = ""
                                    newLabel = ""
                                }) {
                                    Text("Agregar especialidad")
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Reportes y auditoría de servicio (${state.reports.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeNavy
                            )
                        }
                        items(state.reports, key = { it.id }) { rep ->
                            SectionCard(
                                title = "Reporte sobre ${rep.usuarioReportadoNombre}",
                                subtitle = "Estado: ${rep.estado}"
                            ) {
                                Text(rep.motivo, style = MaterialTheme.typography.bodySmall)
                                if (rep.estado == "abierto") {
                                    Button(onClick = { onResolveReport(rep.id) }) {
                                        Text("Marcar resuelto")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
