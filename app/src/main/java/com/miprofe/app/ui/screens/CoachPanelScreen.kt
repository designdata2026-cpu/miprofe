package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

private enum class CoachTab(val label: String) {
    RESUMEN("Resumen"),
    SOLICITUDES("Solicitudes"),
    PROPUESTAS("Propuestas"),
    PERFIL("Perfil")
}

@Composable
fun CoachPanelScreen(
    state: MiProfeUiState,
    coachUser: User,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    onSaveProfile: (CoachProfile, GeoLocation?) -> Unit,
    onSendProposal: (
        receptorId: String,
        receptorNombre: String,
        tipo: ProposalType,
        solicitudOrigenId: String?,
        mensaje: String,
        ofertaTarifaCop: Int,
        descuentoOfrecido: String,
        horarioPropuesto: String
    ) -> Unit,
    onRespondProposal: (String, Boolean) -> Unit
) {
    val profile = state.coachProfiles[coachUser.id] ?: CoachProfile(userId = coachUser.id)
    var selectedTab by remember { mutableStateOf(CoachTab.RESUMEN) }
    var proposalTargetRequest by remember { mutableStateOf<OpenRequest?>(null) }
    var proposalTargetStudent by remember { mutableStateOf<StudentSuggestion?>(null) }
    var proposalsFilterIndex by remember { mutableIntStateOf(0) }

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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MiProfeTopBar(
                user = coachUser,
                subtitle = coachUser.ubicacionBase.barrio,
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
                    selected = selectedTab == CoachTab.RESUMEN,
                    onClick = { selectedTab = CoachTab.RESUMEN },
                    icon = { Icon(Icons.Default.Dashboard, null) },
                    label = { Text(CoachTab.RESUMEN.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.SOLICITUDES,
                    onClick = { selectedTab = CoachTab.SOLICITUDES },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (matchingOpenRequests.isNotEmpty()) {
                                    Badge(
                                        containerColor = MiProfeInk,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = matchingOpenRequests.size.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono)
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Campaign, null)
                        }
                    },
                    label = { Text(CoachTab.SOLICITUDES.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.PROPUESTAS,
                    onClick = { selectedTab = CoachTab.PROPUESTAS },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingProposalsCount > 0) {
                                    Badge(
                                        containerColor = MiProfeLime,
                                        contentColor = MiProfeInk
                                    ) {
                                        Text(
                                            text = pendingProposalsCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Inbox, null)
                        }
                    },
                    label = { Text(CoachTab.PROPUESTAS.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.PERFIL,
                    onClick = { selectedTab = CoachTab.PERFIL },
                    icon = { Icon(Icons.Default.Person, null) },
                    label = { Text(CoachTab.PERFIL.label, maxLines = 1) },
                    colors = navColors
                )
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(tween(durationMillis = 180, easing = EmilEaseOut)) togetherWith
                    fadeOut(tween(durationMillis = 130, easing = EmilEaseOut))
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            label = "coach_tab_anim"
        ) { tab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    CoachTab.RESUMEN -> {
                        item {
                            AnimatedEntrance {
                                MiProfePageHeader(
                                    title = "Resumen",
                                    subtitle = "Especialidades: ${profile.especialidades.joinToString { GymCatalogs.especialidadLabel(it) }}",
                                    metrics = listOf(
                                        "Tarifa" to formatCopShort(profile.tarifas.sesionPresencialCop),
                                        "Tablón" to matchingOpenRequests.size.toString()
                                    ),
                                    actionLabel = if (matchingOpenRequests.isNotEmpty()) "Solicitudes" else "Mi perfil",
                                    onAction = {
                                        selectedTab = if (matchingOpenRequests.isNotEmpty()) {
                                            CoachTab.SOLICITUDES
                                        } else {
                                            CoachTab.PERFIL
                                        }
                                    }
                                )
                            }
                        }

                        if (coachUser.estadoVerificacion != VerificationStatus.VERIFICADO) {
                            item {
                                MiProfeAlertBanner(
                                    severity = if (coachUser.estadoVerificacion == VerificationStatus.PENDIENTE) {
                                        AlertSeverity.WARNING
                                    } else {
                                        AlertSeverity.ERROR
                                    },
                                    title = "Estado de cuenta: ${coachUser.estadoVerificacion.label}",
                                    message = if (coachUser.estadoVerificacion == VerificationStatus.PENDIENTE) {
                                        "Tu perfil está en revisión por el equipo Mi Profe. Mientras tanto puedes configurar tus horarios y tarifas."
                                    } else {
                                        "Tu verificación requiere revisión. Actualiza tus credenciales o contacta al administrador."
                                    }
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnimatedKpiCard(
                                    label = "Activos",
                                    targetValue = activeStudentsCount,
                                    onClick = { proposalsFilterIndex = 2; selectedTab = CoachTab.PROPUESTAS },
                                    modifier = Modifier.weight(1f)
                                )
                                AnimatedKpiCard(
                                    label = "Pendientes",
                                    targetValue = pendingProposalsCount,
                                    highlight = pendingProposalsCount > 0,
                                    onClick = { proposalsFilterIndex = 1; selectedTab = CoachTab.PROPUESTAS },
                                    modifier = Modifier.weight(1f)
                                )
                                AnimatedKpiCard(
                                    label = "Franjas/sem.",
                                    targetValue = profile.disponibilidadHoraria.sumOf { it.franjas.size },
                                    onClick = { selectedTab = CoachTab.PERFIL },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Alumnos sugeridos",
                                count = suggestedStudents.size,
                                trailing = { VerificationBadge(coachUser.estadoVerificacion) }
                            )
                        }

                        if (suggestedStudents.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Person,
                                    title = "Sin sugerencias nuevas",
                                    subtitle = "Amplía tus especialidades o zonas de cobertura en tu perfil para conectar con más alumnos",
                                    actionLabel = "Editar perfil",
                                    onAction = { selectedTab = CoachTab.PERFIL }
                                )
                            }
                        } else {
                            items(suggestedStudents, key = { it.user.id }) { suggestion ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MiProfeBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            UserInitialsAvatar(
                                                nombre = suggestion.user.nombre,
                                                fotoUri = suggestion.user.fotoPerfilUri,
                                                size = 44.dp
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = suggestion.user.nombre,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${suggestion.profile.nivelExperiencia.label} · ${suggestion.user.pesoKg.toInt()} kg · ${suggestion.user.estaturaCm} cm",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MiProfeTextMuted,
                                                    maxLines = 1
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCopShort(suggestion.profile.presupuestoMaxCop),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MiProfeMono),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "presupuesto",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MiProfeTextMuted,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item {
                                                MetaTagPill(
                                                    text = "Meta: ${GymCatalogs.objetivoLabel(suggestion.profile.objetivo)}",
                                                    containerColor = MiProfeLime.copy(alpha = 0.28f),
                                                    contentColor = MiProfeInk
                                                )
                                            }
                                            item {
                                                MetaTagPill(
                                                    text = suggestion.user.ubicacionBase.barrio,
                                                    icon = Icons.Default.LocationOn
                                                )
                                            }
                                            if (suggestion.coincideZona) {
                                                item {
                                                    MetaTagPill(
                                                        text = "En tu zona",
                                                        icon = Icons.Default.Check,
                                                        containerColor = MiProfeSuccessBg,
                                                        contentColor = MiProfeSuccessFg
                                                    )
                                                }
                                            }
                                            if (suggestion.coincideHorario) {
                                                item {
                                                    MetaTagPill(
                                                        text = "Horario",
                                                        icon = Icons.Default.Check,
                                                        containerColor = MiProfeSuccessBg,
                                                        contentColor = MiProfeSuccessFg
                                                    )
                                                }
                                            }
                                        }

                                        if (suggestion.especialidadesComunes.isNotEmpty()) {
                                            Text(
                                                text = "Coincide en: ${suggestion.especialidadesComunes.joinToString { GymCatalogs.especialidadLabel(it) }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MiProfeTextMuted
                                            )
                                        }

                                        MiProfePrimaryButton(
                                            text = "Enviar propuesta directa",
                                            height = 44.dp,
                                            onClick = { proposalTargetStudent = suggestion },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CoachTab.SOLICITUDES -> {
                        item {
                            SectionHeader(
                                title = "Solicitudes en tus zonas",
                                count = matchingOpenRequests.size
                            )
                        }
                        if (matchingOpenRequests.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Campaign,
                                    title = "No hay solicitudes abiertas aún",
                                    subtitle = "Amplía tus zonas de cobertura o especialidades en tu perfil para recibir más oportunidades",
                                    actionLabel = "Ajustar cobertura",
                                    onAction = { selectedTab = CoachTab.PERFIL }
                                )
                            }
                        } else {
                            items(matchingOpenRequests, key = { it.id }) { req ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MiProfeBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                UserInitialsAvatar(nombre = req.alumnoNombre, size = 40.dp)
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = req.alumnoNombre,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MiProfeInk,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${GymCatalogs.objetivoLabel(req.objetivo)} · ${GymCatalogs.especialidadLabel(req.especialidad)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MiProfeTextMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCopShort(req.presupuestoCop),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MiProfeMono),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk
                                                )
                                                Text(
                                                    text = "por sesión",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MiProfeTextMuted
                                                )
                                            }
                                        }

                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item { MetaTagPill(req.zona, icon = Icons.Default.LocationOn) }
                                            item { MetaTagPill(req.horario, icon = Icons.Default.AccessTime) }
                                            item { MetaTagPill(req.modalidad.label) }
                                        }

                                        Text(
                                            text = req.descripcion,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MiProfeInk
                                        )

                                        MiProfePrimaryButton(
                                            text = "Postularme con oferta",
                                            height = 44.dp,
                                            onClick = { proposalTargetRequest = req },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CoachTab.PROPUESTAS -> {
                        item {
                            SectionHeader(
                                title = "Bandeja de propuestas",
                                count = myProposals.size
                            )
                        }
                        item {
                            SegmentedFilterRow(
                                options = listOf(
                                    "Todas" to myProposals.size,
                                    "Pendientes" to pendingProposalsCount,
                                    "Aceptadas" to activeStudentsCount
                                ),
                                selectedIndex = proposalsFilterIndex,
                                onSelect = { proposalsFilterIndex = it }
                            )
                        }
                        if (filteredProposals.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Inbox,
                                    title = "Sin propuestas en esta vista",
                                    subtitle = "Postúlate a solicitudes abiertas en el tablón o contacta alumnos sugeridos",
                                    actionLabel = "Ver solicitudes",
                                    onAction = { selectedTab = CoachTab.SOLICITUDES }
                                )
                            }
                        } else {
                            items(filteredProposals, key = { it.id }) { prop ->
                                val otherUserId = if (prop.emisorId == coachUser.id) prop.receptorId else prop.emisorId
                                val otherName = if (prop.emisorId == coachUser.id) prop.receptorNombre else prop.emisorNombre
                                val isIncoming = prop.receptorId == coachUser.id
                                val otherUser = state.users.firstOrNull { it.id == otherUserId }
                                val unlocked = MatchingEngine.isContactUnlocked(coachUser.id, otherUserId, state.proposals)

                                SectionCard(
                                    title = otherName,
                                    subtitle = "${if (isIncoming) "Recibida" else "Enviada"} · ${prop.horarioPropuesto}",
                                    headerTrailing = {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = formatCopShort(prop.ofertaTarifaCop),
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MiProfeMono),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MiProfeInk
                                            )
                                            ProposalStatusBadge(prop.estado)
                                        }
                                    }
                                ) {
                                    if (prop.descuentoOfrecido.isNotBlank()) {
                                        MetaTagPill(
                                            text = "Bonificación: ${prop.descuentoOfrecido}",
                                            containerColor = MiProfeSuccessBg,
                                            contentColor = MiProfeSuccessFg
                                        )
                                    }
                                    Text(
                                        text = prop.mensaje,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MiProfeInk
                                    )

                                    if (unlocked && otherUser != null) {
                                        MiProfeAlertBanner(
                                            severity = AlertSeverity.SUCCESS,
                                            title = "Contacto desbloqueado",
                                            message = "${otherUser.telefonoContacto} · ${otherUser.email}"
                                        )
                                    } else {
                                        MiProfeAlertBanner(
                                            severity = AlertSeverity.INFO,
                                            icon = Icons.Default.Lock,
                                            message = "Datos de contacto protegidos hasta aceptar la propuesta"
                                        )
                                    }

                                    if (isIncoming && prop.estado == ProposalStatus.PENDIENTE) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MiProfePrimaryButton(
                                                text = "Aceptar",
                                                height = 44.dp,
                                                onClick = { onRespondProposal(prop.id, true) },
                                                modifier = Modifier.weight(1.2f)
                                            )
                                            MiProfeSecondaryButton(
                                                text = "Rechazar",
                                                height = 44.dp,
                                                onClick = { onRespondProposal(prop.id, false) },
                                                modifier = Modifier.weight(0.9f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CoachTab.PERFIL -> {
                        item {
                            DynamicGymAvatar(
                                pesoKg = coachUser.pesoKg,
                                estaturaCm = coachUser.estaturaCm,
                                edad = coachUser.edad,
                                generoCuerpo = coachUser.generoCuerpo,
                                objetivo = profile.especialidades.firstOrNull() ?: "hipertrofia",
                                fotoPerfilUri = coachUser.fotoPerfilUri,
                                title = coachUser.nombre,
                                subtitle = "${coachUser.ubicacionBase.barrio} · ${profile.anosExperiencia} años exp.",
                                compact = false,
                                onEditClick = onOpenAvatarSetup,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            CoachProfileEditor(
                                coachUser = coachUser,
                                profile = profile,
                                especialidadesCatalog = state.especialidadesCatalog,
                                onSave = onSaveProfile
                            )
                        }
                    }
                }
            }
        }
    }

    proposalTargetRequest?.let { req ->
        SendProposalDialog(
            targetName = req.alumnoNombre,
            defaultRate = MatchingEngine.effectiveRateCop(profile, req.modalidad),
            defaultSchedule = req.horario,
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetRequest = null },
            onConfirm = { msg, rate, discount, schedule ->
                onSendProposal(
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
            defaultRate = MatchingEngine.effectiveRateCop(profile, suggestion.profile.modalidadPreferida),
            defaultSchedule = suggestion.profile.horariosDisponibles.firstOrNull()?.let { "${it.dia} ${it.franja}" } ?: "LUN 17:00-21:00",
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetStudent = null },
            onConfirm = { msg, rate, discount, schedule ->
                onSendProposal(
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

@Composable
private fun CoachProfileEditor(
    coachUser: User,
    profile: CoachProfile,
    especialidadesCatalog: List<CatalogItem>,
    onSave: (CoachProfile, GeoLocation?) -> Unit
) {
    var selectedSpecs by remember(profile) { mutableStateOf(profile.especialidades.toSet()) }
    var selectedZones by remember(profile) { mutableStateOf(profile.zonasCobertura.toSet()) }
    var baseLocation by remember(coachUser) { mutableStateOf(coachUser.ubicacionBase) }
    var yearsText by remember(profile) { mutableStateOf(profile.anosExperiencia.toString()) }
    var presencialRateText by remember(profile) { mutableStateOf(profile.tarifas.sesionPresencialCop.toString()) }
    var monthlyRateText by remember(profile) { mutableStateOf(profile.tarifas.paqueteMensualCop.toString()) }
    var virtualRateText by remember(profile) { mutableStateOf(profile.tarifas.asesoriaVirtualCop.toString()) }
    var discountEnabled by remember(profile) { mutableStateOf(profile.descuentoActivo.habilitado) }
    var discountType by remember(profile) { mutableStateOf(profile.descuentoActivo.tipo) }
    var discountValText by remember(profile) { mutableStateOf(profile.descuentoActivo.valor.toInt().toString()) }
    var discountCond by remember(profile) { mutableStateOf(profile.descuentoActivo.condiciones) }
    var metodologia by remember(profile) { mutableStateOf(profile.metodologia) }
    var horarios by remember(profile) { mutableStateOf(coachSchedulesToPairs(profile.disponibilidadHoraria)) }

    SectionCard(
        title = "Perfil profesional y comercial",
        subtitle = "Especialidades, tarifas COP, promociones y cobertura",
        showHeaderDivider = true
    ) {
        Text(
            "Especialidades de gimnasio",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidadesCatalog) { item ->
                val selected = selectedSpecs.contains(item.key)
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedSpecs = if (selected) selectedSpecs - item.key else selectedSpecs + item.key
                    },
                    label = { Text(item.label) },
                    modifier = Modifier.semantics {
                        contentDescription = "Especialidad ${item.label}"
                        stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                    }
                )
            }
        }

        OutlinedTextField(
            value = yearsText,
            onValueChange = { yearsText = it.filter(Char::isDigit) },
            label = { Text("Años de experiencia") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = metodologia,
            onValueChange = { metodologia = it },
            label = { Text("Metodología de entrenamiento") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

        LocationPickerField(
            location = baseLocation,
            label = "Punto base / gimnasio sede en el mapa",
            onLocationSelected = { baseLocation = it }
        )

        Text(
            "Zonas de cobertura (Valle de Aburrá)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.zonasValleAburra) { z ->
                val selected = selectedZones.contains(z.nombre)
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedZones = if (selected) selectedZones - z.nombre else selectedZones + z.nombre
                    },
                    label = { Text(z.nombre) }
                )
            }
        }

        Text(
            "Disponibilidad horaria semanal",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        ScheduleMatrixPicker(
            selectedSlots = horarios,
            onToggleSlot = { day, slot ->
                val pair = day to slot
                horarios = if (horarios.contains(pair)) horarios - pair else horarios + pair
            }
        )

        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

        Text(
            "Tarifas (COP)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = presencialRateText,
                onValueChange = { presencialRateText = it.filter(Char::isDigit) },
                label = { Text("Presencial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = virtualRateText,
                onValueChange = { virtualRateText = it.filter(Char::isDigit) },
                label = { Text("Virtual") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        OutlinedTextField(
            value = monthlyRateText,
            onValueChange = { monthlyRateText = it.filter(Char::isDigit) },
            label = { Text("Paquete mensual (COP)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MiProfeBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Promoción activa",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MiProfeInk
                        )
                        Text(
                            "Se destaca en tus tarjetas de búsqueda",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiProfeTextMuted
                        )
                    }
                    Switch(checked = discountEnabled, onCheckedChange = { discountEnabled = it })
                }

                AnimatedVisibility(
                    visible = discountEnabled,
                    enter = fadeIn(tween(170, easing = EmilEaseOut)) + expandVertically(tween(170, easing = EmilEaseOut)),
                    exit = fadeOut(tween(120, easing = EmilEaseOut)) + shrinkVertically(tween(120, easing = EmilEaseOut))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiscountType.entries.forEach { dt ->
                                FilterChip(
                                    selected = discountType == dt,
                                    onClick = { discountType = dt },
                                    label = { Text(dt.label) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = discountValText,
                            onValueChange = { discountValText = it.filter(Char::isDigit) },
                            label = {
                                Text(
                                    if (discountType == DiscountType.PORCENTAJE) "Porcentaje (%)" else "Valor descuento (COP)"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = discountCond,
                            onValueChange = { discountCond = it },
                            label = { Text("Condiciones de la promoción") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        MiProfePrimaryButton(
            text = "Guardar perfil comercial",
            icon = Icons.Default.Check,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val updated = profile.copy(
                    especialidades = selectedSpecs.toList().ifEmpty { listOf("hipertrofia") },
                    anosExperiencia = yearsText.toIntOrNull() ?: profile.anosExperiencia,
                    nivelTrayectoria = if ((yearsText.toIntOrNull() ?: 1) >= 4) CoachTrajectory.EXPERIMENTADO else CoachTrajectory.EMERGENTE,
                    metodologia = metodologia,
                    disponibilidadHoraria = pairsToCoachSchedules(horarios),
                    zonasCobertura = selectedZones.toList().ifEmpty { listOf(baseLocation.barrio) },
                    tarifas = CoachRates(
                        sesionPresencialCop = presencialRateText.toIntOrNull() ?: profile.tarifas.sesionPresencialCop,
                        paqueteMensualCop = monthlyRateText.toIntOrNull() ?: profile.tarifas.paqueteMensualCop,
                        asesoriaVirtualCop = virtualRateText.toIntOrNull() ?: profile.tarifas.asesoriaVirtualCop
                    ),
                    descuentoActivo = profile.descuentoActivo.copy(
                        habilitado = discountEnabled,
                        tipo = discountType,
                        valor = discountValText.toDoubleOrNull() ?: 0.0,
                        condiciones = discountCond
                    )
                )
                onSave(updated, baseLocation)
            }
        )
    }
}

@Composable
fun SendProposalDialog(
    targetName: String,
    defaultRate: Int,
    defaultSchedule: String,
    defaultDiscount: String,
    onDismiss: () -> Unit,
    onConfirm: (mensaje: String, tarifaCop: Int, descuento: String, horario: String) -> Unit
) {
    var mensaje by remember { mutableStateOf("Hola $targetName, tengo disponibilidad en tu horario para iniciar tu plan de gimnasio.") }
    var tarifaText by remember { mutableStateOf(defaultRate.toString()) }
    var descuento by remember { mutableStateOf(defaultDiscount) }
    var horario by remember { mutableStateOf(defaultSchedule) }
    var attempted by remember { mutableStateOf(false) }
    val tarifa = tarifaText.toIntOrNull() ?: 0
    val tarifaError = attempted && tarifa <= 0
    val horarioError = attempted && horario.isBlank()

    MiProfeDialog(onDismissRequest = onDismiss) { close ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Propuesta para",
                style = MaterialTheme.typography.labelMedium,
                color = MiProfeTextMuted
            )
            Text(
                text = targetName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MiProfeInk
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
                MiProfeAlertBanner(
                    severity = AlertSeverity.INFO,
                    icon = Icons.Default.Lock,
                    message = "Tu contacto se comparte solo si la otra persona acepta"
                )
                OutlinedTextField(
                    value = tarifaText,
                    onValueChange = { tarifaText = it.filter(Char::isDigit) },
                    label = { Text("Tarifa por sesión (COP)") },
                    isError = tarifaError,
                    supportingText = if (tarifaError) {
                        { Text("Escribe una tarifa mayor a cero", color = MiProfeErrorFg) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = horario,
                    onValueChange = { horario = it },
                    label = { Text("Horario propuesto") },
                    isError = horarioError,
                    supportingText = if (horarioError) {
                        { Text("Indica cuándo puedes entrenar", color = MiProfeErrorFg) }
                    } else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = descuento,
                    onValueChange = { descuento = it },
                    label = { Text("Descuento o bonificación (opcional)") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = mensaje,
                    onValueChange = { mensaje = it },
                    label = { Text("Mensaje") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { close(onDismiss) }) {
                Text("Cancelar", color = MiProfeTextMuted, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            MiProfePrimaryButton(
                text = "Enviar propuesta",
                height = 42.dp,
                onClick = {
                    attempted = true
                    if (tarifa > 0 && horario.isNotBlank()) {
                        close { onConfirm(mensaje, tarifa, descuento, horario) }
                    }
                }
            )
        }
    }
}
