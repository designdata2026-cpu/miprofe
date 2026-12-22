package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.ProposalStatus
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.panelViewModel
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeErrorBg
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.ui.theme.MiProfeWarnBg
import com.miprofe.app.ui.theme.MiProfeWarnFg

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
    viewModel: AdminViewModel = panelViewModel("admin:${adminUser.id}") { AdminViewModel(it) }
) {
    var selectedTab by remember { mutableStateOf(AdminTab.METRICAS) }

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
            NavigationBar(containerColor = MiProfeCard, contentColor = MiProfeInk, tonalElevation = 0.dp) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MiProfeInk,
                    selectedTextColor = MiProfeInk,
                    indicatorColor = MiProfeLime,
                    unselectedIconColor = MiProfeTextMuted,
                    unselectedTextColor = MiProfeTextMuted
                )
                NavigationBarItem(
                    selected = selectedTab == AdminTab.METRICAS,
                    onClick = { selectedTab = AdminTab.METRICAS },
                    icon = { Icon(Icons.Default.Analytics, null) },
                    label = { Text(AdminTab.METRICAS.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == AdminTab.VERIFICACION,
                    onClick = { selectedTab = AdminTab.VERIFICACION },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingCoachesCount > 0) {
                                    Badge(
                                        containerColor = MiProfeLime,
                                        contentColor = MiProfeInk
                                    ) {
                                        Text(
                                            text = pendingCoachesCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.VerifiedUser, null)
                        }
                    },
                    label = { Text(AdminTab.VERIFICACION.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == AdminTab.CATALOGOS,
                    onClick = { selectedTab = AdminTab.CATALOGOS },
                    icon = { Icon(Icons.Default.Category, null) },
                    label = { Text(AdminTab.CATALOGOS.label, maxLines = 1) },
                    colors = navColors
                )
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(tween(180, easing = EmilEaseOut)) togetherWith
                    fadeOut(tween(130, easing = EmilEaseOut))
            },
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
                                MiProfePageHeader(
                                    title = "Resumen de la red",
                                    subtitle = "Coaches por verificar, usuarios y reportes abiertos",
                                    actionLabel = if (pendingCoachesCount > 0) "Revisar ($pendingCoachesCount)" else null,
                                    onAction = if (pendingCoachesCount > 0) {
                                        { selectedTab = AdminTab.VERIFICACION }
                                    } else null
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
                                title = "Especialidades con mayor demanda",
                                subtitle = "Intereses de alumnos y solicitudes abiertas",
                                showHeaderDivider = true
                            ) {
                                if (demandBySpecialty.isEmpty()) {
                                    Text(
                                        text = "Aún no hay demanda registrada",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MiProfeTextMuted
                                    )
                                } else {
                                    val maxDemand = demandBySpecialty.maxOf { it.value }.coerceAtLeast(1)
                                    demandBySpecialty.forEachIndexed { index, (key, count) ->
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = GymCatalogs.especialidadLabel(key),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MiProfeInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = count.toString(),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono),
                                                    color = if (index == 0) MiProfeInk else MiProfeTextMuted
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(MiProfeRaised)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(count.toFloat() / maxDemand.toFloat())
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(if (index == 0) MiProfeInk else MiProfeTextMuted.copy(alpha = 0.45f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SectionCard(
                                title = "Balance oferta vs demanda",
                                subtitle = "Cobertura de coaches vs alumnos por zona",
                                showHeaderDivider = true
                            ) {
                                if (zoneBalance.isEmpty()) {
                                    Text(
                                        text = "Sin zonas con actividad aún",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MiProfeTextMuted
                                    )
                                } else {
                                    zoneBalance.forEachIndexed { index, (zone, supply, demand) ->
                                        if (index > 0) {
                                            HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
                                        }
                                        val (statusText, bg, fg) = when {
                                            demand > supply -> Triple("Déficit", MiProfeErrorBg, MiProfeErrorFg)
                                            supply > 0 && demand == 0 -> Triple("Alta oferta", MiProfeSuccessBg, MiProfeSuccessFg)
                                            else -> Triple("Equilibrado", MiProfeRaised, MiProfeInk)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = zone,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MiProfeInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$supply ${if (supply == 1) "coach" else "coaches"} · $demand ${if (demand == 1) "alumno" else "alumnos"}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                                    color = MiProfeTextMuted
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            MetaTagPill(text = statusText, containerColor = bg, contentColor = fg)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.VERIFICACION -> {
                        item {
                            SectionHeader(
                                title = "Verificación de coaches",
                                count = coaches.size
                            )
                        }
                        if (coaches.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.VerifiedUser,
                                    title = "No hay coaches registrados",
                                    subtitle = "Cuando un coach cree su cuenta aparecerá aquí para revisión"
                                )
                            }
                        } else {
                            items(coaches, key = { it.id }) { coach ->
                                val cp = state.coachProfiles[coach.id]
                                SectionCard(
                                    title = coach.nombre,
                                    subtitle = "${coach.ubicacionBase.barrio} · ${cp?.anosExperiencia ?: 0} años exp.",
                                    headerTrailing = { VerificationBadge(coach.estadoVerificacion) },
                                    showHeaderDivider = true
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = coach.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MiProfeTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        MetaTagPill(
                                            text = if (coach.activo) "Activa" else "Suspendida",
                                            containerColor = if (coach.activo) MiProfeSuccessBg else MiProfeErrorBg,
                                            contentColor = if (coach.activo) MiProfeSuccessFg else MiProfeErrorFg
                                        )
                                    }
                                    cp?.estudios?.forEach { est ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.School,
                                                contentDescription = null,
                                                tint = MiProfeTextMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${est.titulo} · ${est.institucion} (${est.ano})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MiProfeInk
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        MiProfePrimaryButton(
                                            text = "Verificar",
                                            icon = Icons.Default.Check,
                                            enabled = coach.estadoVerificacion != VerificationStatus.VERIFICADO,
                                            height = 42.dp,
                                            onClick = { viewModel.verifyCoach(coach.id, VerificationStatus.VERIFICADO) },
                                            modifier = Modifier.weight(1.2f)
                                        )
                                        MiProfeSecondaryButton(
                                            text = "Rechazar",
                                            enabled = coach.estadoVerificacion != VerificationStatus.RECHAZADO,
                                            height = 42.dp,
                                            onClick = { viewModel.verifyCoach(coach.id, VerificationStatus.RECHAZADO) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    TextButton(
                                        onClick = { viewModel.toggleUserActive(coach.id) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (coach.activo) "Suspender cuenta" else "Reactivar cuenta",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (coach.activo) MiProfeErrorFg else MiProfeInk
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AdminTab.CATALOGOS -> {
                        item {
                            var newKey by remember { mutableStateOf("") }
                            var newLabel by remember { mutableStateOf("") }
                            val normalizedKey = newKey.trim().lowercase().replace(Regex("\\s+"), "_")
                            val keyExists = normalizedKey.isNotEmpty() && state.especialidadesCatalog.any { it.key == normalizedKey }
                            SectionCard(
                                title = "Control maestro de catálogos",
                                subtitle = "Especialidades permitidas en la plataforma",
                                showHeaderDivider = true
                            ) {
                                state.especialidadesCatalog.forEachIndexed { index, cat ->
                                    if (index > 0) {
                                        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.5f))
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MiProfeInk
                                        )
                                        Text(
                                            text = cat.key,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                            color = MiProfeTextMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                                HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
                                OutlinedTextField(
                                    value = newKey,
                                    onValueChange = { newKey = it },
                                    label = { Text("Clave (ej. powerlifting)") },
                                    isError = keyExists,
                                    supportingText = if (keyExists) {
                                        { Text("Esa clave ya existe en el catálogo", color = MiProfeErrorFg) }
                                    } else null,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = newLabel,
                                    onValueChange = { newLabel = it },
                                    label = { Text("Nombre visible") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                MiProfePrimaryButton(
                                    text = "Agregar especialidad",
                                    enabled = normalizedKey.isNotEmpty() && newLabel.isNotBlank() && !keyExists,
                                    height = 46.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        viewModel.addCatalogSpecialty(normalizedKey, newLabel.trim())
                                        newKey = ""
                                        newLabel = ""
                                    }
                                )
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Reportes y auditoría",
                                count = state.reports.size
                            )
                        }
                        if (state.reports.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.VerifiedUser,
                                    title = "Sin reportes pendientes",
                                    subtitle = "No hay incidencias activas que requieran revisión"
                                )
                            }
                        } else {
                            items(state.reports, key = { it.id }) { rep ->
                                SectionCard(
                                    title = "Reporte sobre ${rep.usuarioReportadoNombre}",
                                    headerTrailing = {
                                        MetaTagPill(
                                            text = rep.estado.replaceFirstChar { it.uppercase() },
                                            containerColor = if (rep.estado == "abierto") MiProfeWarnBg else MiProfeSuccessBg,
                                            contentColor = if (rep.estado == "abierto") MiProfeWarnFg else MiProfeSuccessFg
                                        )
                                    }
                                ) {
                                    Text(rep.motivo, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
                                    if (rep.estado == "abierto") {
                                        MiProfePrimaryButton(
                                            text = "Marcar resuelto",
                                            height = 42.dp,
                                            onClick = { viewModel.resolveReport(rep.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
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
