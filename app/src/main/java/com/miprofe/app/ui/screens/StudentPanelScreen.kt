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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.ai.GeminiAssistant
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeLimeText
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.ui.theme.MiProfeWarnBg
import com.miprofe.app.ui.theme.MiProfeWarnFg
import kotlinx.coroutines.launch

private enum class StudentTab(val label: String) {
    EXPLORADOR("Explorar"),
    COMPARADOR("Comparar"),
    TABLON("Tablón"),
    BANDEJA("Bandeja"),
    PERFIL("Perfil")
}

@Composable
fun StudentPanelScreen(
    state: MiProfeUiState,
    studentUser: User,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    onSaveProfile: (StudentProfile, GeoLocation?) -> Unit,
    onPublishRequest: (
        objetivo: String,
        especialidad: String,
        zona: String,
        horario: String,
        presupuestoCop: Int,
        modalidad: TrainingModality,
        descripcion: String
    ) -> Unit,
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
    val profile = state.studentProfiles[studentUser.id] ?: StudentProfile(userId = studentUser.id)
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(StudentTab.EXPLORADOR) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var publishSheetOpen by remember { mutableStateOf(false) }

    var filterModality by remember(profile) { mutableStateOf(profile.modalidadPreferida) }
    var filterSpecialty by remember { mutableStateOf<String?>(null) }
    var maxBudgetText by remember(profile) { mutableStateOf(profile.presupuestoMaxCop.toString()) }
    var minExpYears by remember { mutableIntStateOf(0) }
    var maxDistanceKm by remember { mutableDoubleStateOf(15.0) }

    var comparedCoachIds by remember { mutableStateOf(listOf<String>()) }
    var aiInsights by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loadingInsightFor by remember { mutableStateOf<String?>(null) }
    var proposalTargetCoach by remember { mutableStateOf<CoachSearchResult?>(null) }
    var inboxFilterIndex by remember { mutableIntStateOf(0) }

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
            maxBudgetCop = maxBudgetText.toIntOrNull() ?: 200000,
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MiProfeTopBar(
                user = studentUser,
                subtitle = studentUser.ubicacionBase.barrio,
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
                    selected = selectedTab == StudentTab.EXPLORADOR,
                    onClick = { selectedTab = StudentTab.EXPLORADOR },
                    icon = { Icon(Icons.Default.Search, null) },
                    label = { Text(StudentTab.EXPLORADOR.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.COMPARADOR,
                    onClick = { selectedTab = StudentTab.COMPARADOR },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (comparedCoachIds.isNotEmpty()) {
                                    Badge(
                                        containerColor = MiProfeInk,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = comparedCoachIds.size.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono)
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, null)
                        }
                    },
                    label = { Text(StudentTab.COMPARADOR.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.TABLON,
                    onClick = { selectedTab = StudentTab.TABLON },
                    icon = { Icon(Icons.Default.Campaign, null) },
                    label = { Text(StudentTab.TABLON.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.BANDEJA,
                    onClick = { selectedTab = StudentTab.BANDEJA },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingInboxCount > 0) {
                                    Badge(
                                        containerColor = MiProfeLime,
                                        contentColor = MiProfeInk
                                    ) {
                                        Text(
                                            text = pendingInboxCount.toString(),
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
                    label = { Text(StudentTab.BANDEJA.label, maxLines = 1) },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.PERFIL,
                    onClick = { selectedTab = StudentTab.PERFIL },
                    icon = { Icon(Icons.Default.Person, null) },
                    label = { Text(StudentTab.PERFIL.label, maxLines = 1) },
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
            label = "student_tab_anim"
        ) { tab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    StudentTab.EXPLORADOR -> {
                        item {
                            AnimatedEntrance {
                                MiProfePageHeader(
                                    title = "Coaches cerca de ${studentUser.ubicacionBase.barrio}",
                                    subtitle = "Meta: ${GymCatalogs.objetivoLabel(profile.objetivo)} · ${filterModality.label}",
                                    metrics = listOf(
                                        "Coaches" to searchResults.size.toString(),
                                        "Tope" to formatCopShort(profile.presupuestoMaxCop)
                                    ),
                                    actionLabel = if (comparedCoachIds.isNotEmpty()) {
                                        "Comparar (${comparedCoachIds.size})"
                                    } else {
                                        "Publicar"
                                    },
                                    onAction = {
                                        selectedTab = if (comparedCoachIds.isNotEmpty()) {
                                            StudentTab.COMPARADOR
                                        } else {
                                            StudentTab.TABLON
                                        }
                                    }
                                )
                            }
                        }

                        if (pendingInboxCount > 0) {
                            item {
                                MiProfeAlertBanner(
                                    severity = AlertSeverity.INFO,
                                    title = "Tienes $pendingInboxCount propuesta(s) pendiente(s)",
                                    message = "Revisa tu bandeja para aceptar o responder ofertas",
                                    actionLabel = "Ver bandeja",
                                    onAction = { selectedTab = StudentTab.BANDEJA }
                                )
                            }
                        }

                        // Quick specialty filter chips for instant scanning
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    val allSelected = filterSpecialty == null
                                    FilterChip(
                                        selected = allSelected,
                                        onClick = { filterSpecialty = null },
                                        label = { Text("Todas") },
                                        modifier = Modifier.semantics {
                                            contentDescription = "Mostrar todas las especialidades"
                                            stateDescription = if (allSelected) "Seleccionado" else "No seleccionado"
                                        }
                                    )
                                }
                                items(state.especialidadesCatalog) { spec ->
                                    val isSelected = filterSpecialty == spec.key
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            filterSpecialty = if (isSelected) null else spec.key
                                        },
                                        label = { Text(spec.label) },
                                        modifier = Modifier.semantics {
                                            contentDescription = "Filtrar por especialidad ${spec.label}"
                                            stateDescription = if (isSelected) "Seleccionado" else "No seleccionado"
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Coaches disponibles",
                                count = searchResults.size,
                                trailing = {
                                    MiProfeSecondaryButton(
                                        text = if (activeFiltersCount > 0) "Filtros ($activeFiltersCount)" else "Filtros",
                                        icon = Icons.Default.FilterList,
                                        selected = activeFiltersCount > 0,
                                        height = 38.dp,
                                        onClick = { filtersExpanded = true }
                                    )
                                }
                            )
                        }

                        if (searchResults.isEmpty()) {
                            item {
                                if (coachPairs.isEmpty()) {
                                    EmptyStateCard(
                                        icon = Icons.Default.Search,
                                        title = "Aún no hay coaches verificados",
                                        subtitle = "Cuando un coach complete su perfil y sea aprobado, aparecerá aquí"
                                    )
                                } else {
                                    EmptyStateCard(
                                        icon = Icons.Default.Search,
                                        title = "Ningún coach cumple estos filtros",
                                        subtitle = "Amplía el radio o el presupuesto, o cambia la especialidad",
                                        actionLabel = "Limpiar filtros",
                                        onAction = {
                                            filterSpecialty = null
                                            minExpYears = 0
                                            maxDistanceKm = 25.0
                                            maxBudgetText = "200000"
                                        }
                                    )
                                }
                            }
                        } else {
                            items(searchResults, key = { it.user.id }) { res ->
                                val isCompared = comparedCoachIds.contains(res.user.id)
                                var detailsExpanded by remember { mutableStateOf(false) }
                                val scheduleLabels = remember(res.profile.disponibilidadHoraria) {
                                    res.profile.disponibilidadHoraria.flatMap { ds -> ds.franjas.map { "${ds.dia} $it" } }
                                }

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(
                                        width = if (isCompared) 1.5.dp else 1.dp,
                                        color = if (isCompared) MiProfeInk else MiProfeBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        // Tier 1: Avatar + Name/Badge + Price anchor
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            UserInitialsAvatar(
                                                nombre = res.user.nombre,
                                                fotoUri = res.user.fotoPerfilUri,
                                                size = 46.dp,
                                                accentBorder = if (res.user.estadoVerificacion == VerificationStatus.VERIFICADO) {
                                                    MiProfeLime
                                                } else {
                                                    MiProfeBorder
                                                }
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = res.user.nombre,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    VerificationBadge(res.user.estadoVerificacion)
                                                    Text(
                                                        text = res.profile.nivelTrayectoria.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MiProfeTextMuted,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCopShort(res.tarifaEfectivaCop),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MiProfeMono),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "por sesión",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MiProfeTextMuted,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        // Tier 2: Scannable Meta Row
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item {
                                                MetaTagPill(
                                                    text = "${res.profile.valoracionPromedio} (${res.profile.totalResenas})",
                                                    icon = Icons.Default.Star,
                                                    containerColor = MiProfeWarnBg,
                                                    contentColor = MiProfeWarnFg
                                                )
                                            }
                                            item {
                                                MetaTagPill(
                                                    text = "${res.profile.anosExperiencia} años",
                                                    icon = Icons.Default.WorkHistory
                                                )
                                            }
                                            item {
                                                MetaTagPill(
                                                    text = "${"%.1f".format(res.distanciaKm)} km · ${res.user.ubicacionBase.barrio}",
                                                    icon = Icons.Default.LocationOn
                                                )
                                            }
                                        }

                                        // Tier 3: Specialties + Active promo alert
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(res.profile.especialidades) { esp ->
                                                MetaTagPill(
                                                    text = GymCatalogs.especialidadLabel(esp),
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MiProfeInk
                                                )
                                            }
                                        }

                                        if (res.profile.descuentoActivo.habilitado && res.profile.descuentoActivo.condiciones.isNotBlank()) {
                                            MetaTagPill(
                                                text = "Promo: ${res.profile.descuentoActivo.condiciones}",
                                                containerColor = MiProfeSuccessBg,
                                                contentColor = MiProfeSuccessFg
                                            )
                                        }

                                        // Expandable credentials & AI match
                                        AnimatedVisibility(
                                            visible = detailsExpanded,
                                            enter = fadeIn(tween(170, easing = EmilEaseOut)) + expandVertically(tween(170, easing = EmilEaseOut)),
                                            exit = fadeOut(tween(120, easing = EmilEaseOut)) + shrinkVertically(tween(120, easing = EmilEaseOut))
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, MiProfeBorder.copy(alpha = 0.7f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = res.profile.metodologia,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MiProfeInk
                                                    )
                                                    if (scheduleLabels.isNotEmpty()) {
                                                        SchedulePillsRow(scheduleLabels)
                                                    }
                                                    if (res.profile.estudios.isNotEmpty()) {
                                                        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.7f))
                                                        res.profile.estudios.forEach { est ->
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.School,
                                                                    contentDescription = null,
                                                                    tint = MiProfeInk,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                                Text(
                                                                    text = "${est.titulo} · ${est.institucion} (${est.ano})",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MiProfeTextMuted
                                                                )
                                                            }
                                                        }
                                                    }
                                                    res.profile.casosExito.forEach { caso ->
                                                        Text(
                                                            text = "Caso (${caso.duracionMeses} meses): ${caso.descripcion}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MiProfeSuccessFg
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        aiInsights[res.user.id]?.let { insight ->
                                            MiProfeAlertBanner(
                                                severity = AlertSeverity.INFO,
                                                title = "Análisis Gemini Match",
                                                message = insight,
                                                icon = Icons.Default.Insights
                                            )
                                        }

                                        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.65f))

                                        // Tier 4: Clear Primary + Secondary action row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MiProfePrimaryButton(
                                                text = "Contactar",
                                                height = 44.dp,
                                                onClick = { proposalTargetCoach = res },
                                                modifier = Modifier.weight(1.2f)
                                            )
                                            MiProfeSecondaryButton(
                                                text = if (isCompared) "Comparando" else "Comparar",
                                                icon = if (isCompared) Icons.Default.Check else Icons.AutoMirrored.Filled.CompareArrows,
                                                selected = isCompared,
                                                height = 44.dp,
                                                onClick = {
                                                    comparedCoachIds = if (isCompared) {
                                                        comparedCoachIds - res.user.id
                                                    } else if (comparedCoachIds.size < 3) {
                                                        comparedCoachIds + res.user.id
                                                    } else {
                                                        comparedCoachIds
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        // Quiet utility links row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = { detailsExpanded = !detailsExpanded },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (detailsExpanded) "Ocultar detalles" else "Títulos y casos",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MiProfeTextMuted
                                                )
                                                Icon(
                                                    imageVector = if (detailsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = null,
                                                    tint = MiProfeTextMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            TextButton(
                                                enabled = loadingInsightFor != res.user.id,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                onClick = {
                                                    loadingInsightFor = res.user.id
                                                    scope.launch {
                                                        val reply = GeminiAssistant.suggestMatchInsight(
                                                            studentUser = studentUser,
                                                            studentProfile = profile,
                                                            coachUser = res.user,
                                                            coachProfile = res.profile,
                                                            distanceKm = res.distanciaKm
                                                        )
                                                        aiInsights = aiInsights + (res.user.id to reply.getOrElse {
                                                            "No se pudo consultar Gemini: ${it.message}"
                                                        })
                                                        loadingInsightFor = null
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Insights,
                                                    contentDescription = null,
                                                    tint = MiProfeInk,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (loadingInsightFor == res.user.id) "Analizando" else "Gemini Match",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MiProfeInk
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StudentTab.COMPARADOR -> {
                        item {
                            val compared = searchResults.filter { comparedCoachIds.contains(it.user.id) }
                                .ifEmpty {
                                    coachPairs.filter { comparedCoachIds.contains(it.first.id) }.map { (u, p) ->
                                        CoachSearchResult(
                                            user = u,
                                            profile = p,
                                            distanciaKm = MatchingEngine.haversineKm(u.ubicacionBase, studentUser.ubicacionBase),
                                            cubreZona = true,
                                            coincideHorario = MatchingEngine.hasScheduleOverlap(p.disponibilidadHoraria, profile.horariosDisponibles),
                                            tarifaEfectivaCop = MatchingEngine.effectiveRateCop(p, filterModality)
                                        )
                                    }
                                }

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(
                                    title = "Comparador lado a lado",
                                    count = compared.size,
                                    trailing = if (compared.isNotEmpty()) {
                                        {
                                            TextButton(onClick = { comparedCoachIds = emptyList() }) {
                                                Text("Vaciar", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    } else null
                                )

                                if (compared.isEmpty()) {
                                    EmptyStateCard(
                                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                                        title = "Aún no comparas coaches",
                                        subtitle = "Elige hasta 3 entrenadores en Explorar para comparar precios, experiencia, distancia y títulos",
                                        actionLabel = "Ir a Explorar",
                                        onAction = { selectedTab = StudentTab.EXPLORADOR }
                                    )
                                } else {
                                    if (compared.size < 3) {
                                        MiProfeAlertBanner(
                                            severity = AlertSeverity.INFO,
                                            message = "Puedes añadir hasta ${3 - compared.size} coach(es) más desde Explorar",
                                            actionLabel = "Explorar",
                                            onAction = { selectedTab = StudentTab.EXPLORADOR }
                                        )
                                    }

                                    val bestRate = compared.minOfOrNull { it.tarifaEfectivaCop }
                                    val bestRating = compared.maxOfOrNull { it.profile.valoracionPromedio }
                                    val closestDist = compared.minOfOrNull { it.distanciaKm }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        compared.forEach { item ->
                                            val isBestRate = compared.size > 1 && item.tarifaEfectivaCop == bestRate
                                            val isBestRating = compared.size > 1 && item.profile.valoracionPromedio == bestRating
                                            val isClosest = compared.size > 1 && item.distanciaKm == closestDist

                                            Surface(
                                                modifier = Modifier.width(248.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(
                                                    width = if (isBestRate) 1.5.dp else 1.dp,
                                                    color = if (isBestRate) MiProfeInk else MiProfeBorder
                                                )
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            UserInitialsAvatar(
                                                                nombre = item.user.nombre,
                                                                fotoUri = item.user.fotoPerfilUri,
                                                                size = 38.dp
                                                            )
                                                            Column {
                                                                Text(
                                                                    text = item.user.nombre,
                                                                    style = MaterialTheme.typography.titleSmall,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = MiProfeInk,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = item.user.ubicacionBase.barrio,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MiProfeTextMuted,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = { comparedCoachIds = comparedCoachIds - item.user.id },
                                                            modifier = Modifier.size(36.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = "Quitar de la comparación",
                                                                tint = MiProfeTextMuted,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }

                                                    // Status & winner tags (wrap cleanly inside 248 dp card)
                                                    @OptIn(ExperimentalLayoutApi::class)
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        VerificationBadge(item.user.estadoVerificacion)
                                                        if (isBestRate) {
                                                            MetaTagPill(
                                                                text = "Mejor precio",
                                                                containerColor = MiProfeLime.copy(alpha = 0.35f),
                                                                contentColor = MiProfeInk
                                                            )
                                                        }
                                                    }

                                                    HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.7f))

                                                    CompareMetricRow(
                                                        label = "Sesión",
                                                        value = formatCopShort(item.tarifaEfectivaCop),
                                                        highlight = isBestRate
                                                    )
                                                    CompareMetricRow(
                                                        label = "Mensual",
                                                        value = formatCopShort(item.profile.tarifas.paqueteMensualCop)
                                                    )
                                                    CompareMetricRow(
                                                        label = "Valoración",
                                                        value = "${item.profile.valoracionPromedio} (${item.profile.totalResenas})",
                                                        leadingIcon = Icons.Default.Star,
                                                        highlight = isBestRating
                                                    )
                                                    CompareMetricRow(
                                                        label = "Experiencia",
                                                        value = "${item.profile.anosExperiencia} años"
                                                    )
                                                    CompareMetricRow(
                                                        label = "Distancia",
                                                        value = "${"%.1f".format(item.distanciaKm)} km",
                                                        highlight = isClosest
                                                    )
                                                    CompareMetricRow(
                                                        label = "Horario match",
                                                        value = if (item.coincideHorario) "Compatible" else "Parcial",
                                                        highlight = item.coincideHorario
                                                    )

                                                    HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.7f))

                                                    Column(
                                                        modifier = Modifier.heightIn(min = 58.dp),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            "Título principal",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MiProfeTextMuted
                                                        )
                                                        Text(
                                                            text = item.profile.estudios.firstOrNull()?.titulo ?: "Certificado",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MiProfeInk,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    MiProfePrimaryButton(
                                                        text = "Contactar",
                                                        height = 42.dp,
                                                        onClick = { proposalTargetCoach = item },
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

                    StudentTab.TABLON -> {
                        item {
                            SectionHeader(
                                title = "Mis solicitudes publicadas",
                                count = myOpenRequests.size,
                                trailing = {
                                    MiProfeSecondaryButton(
                                        text = "Nueva solicitud",
                                        icon = Icons.Default.Campaign,
                                        height = 38.dp,
                                        onClick = { publishSheetOpen = true }
                                    )
                                }
                            )
                        }
                        if (myOpenRequests.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Campaign,
                                    title = "Aún no tienes solicitudes activas",
                                    subtitle = "Con «Nueva solicitud» los coaches de tu zona pueden enviarte ofertas",
                                    actionLabel = "Nueva solicitud",
                                    onAction = { publishSheetOpen = true }
                                )
                            }
                        } else {
                            items(myOpenRequests, key = { it.id }) { req ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MiProfeBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = GymCatalogs.objetivoLabel(req.objetivo),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk
                                                )
                                                Text(
                                                    text = GymCatalogs.especialidadLabel(req.especialidad),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MiProfeTextMuted
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCopShort(req.presupuestoCop),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MiProfeMono),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MiProfeInk
                                                )
                                                MetaTagPill(
                                                    text = req.estado.label,
                                                    containerColor = if (req.estado == OpenRequestStatus.ABIERTA) {
                                                        MiProfeSuccessBg
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                    contentColor = if (req.estado == OpenRequestStatus.ABIERTA) {
                                                        MiProfeSuccessFg
                                                    } else {
                                                        MiProfeTextMuted
                                                    }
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
                                            color = MiProfeTextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    StudentTab.BANDEJA -> {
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
                                    "Pendientes" to myProposals.count { it.estado == ProposalStatus.PENDIENTE },
                                    "Aceptadas" to acceptedInboxCount
                                ),
                                selectedIndex = inboxFilterIndex,
                                onSelect = { inboxFilterIndex = it }
                            )
                        }
                        if (filteredProposals.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Inbox,
                                    title = "Sin propuestas en esta vista",
                                    subtitle = "Contacta a un coach en Explorar o publica en el Tablón para recibir ofertas",
                                    actionLabel = "Explorar coaches",
                                    onAction = { selectedTab = StudentTab.EXPLORADOR }
                                )
                            }
                        } else {
                            items(filteredProposals, key = { it.id }) { prop ->
                                val otherId = if (prop.emisorId == studentUser.id) prop.receptorId else prop.emisorId
                                val otherName = if (prop.emisorId == studentUser.id) prop.receptorNombre else prop.emisorNombre
                                val isIncoming = prop.receptorId == studentUser.id
                                val otherUser = state.users.firstOrNull { it.id == otherId }
                                val unlocked = MatchingEngine.isContactUnlocked(studentUser.id, otherId, state.proposals)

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
                                            text = "Descuento: ${prop.descuentoOfrecido}",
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
                                            message = "Teléfono y correo protegidos hasta que ambas partes acepten"
                                        )
                                    }

                                    if (isIncoming && prop.estado == ProposalStatus.PENDIENTE) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MiProfePrimaryButton(
                                                text = "Aceptar propuesta",
                                                height = 44.dp,
                                                onClick = { onRespondProposal(prop.id, true) },
                                                modifier = Modifier.weight(1.3f)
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

                    StudentTab.PERFIL -> {
                        item {
                            DynamicGymAvatar(
                                pesoKg = studentUser.pesoKg,
                                estaturaCm = studentUser.estaturaCm,
                                edad = studentUser.edad,
                                generoCuerpo = studentUser.generoCuerpo,
                                objetivo = profile.objetivo,
                                fotoPerfilUri = studentUser.fotoPerfilUri,
                                title = studentUser.nombre,
                                subtitle = "${studentUser.ubicacionBase.barrio} · ${studentUser.edad} años",
                                compact = false,
                                onEditClick = onOpenAvatarSetup,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            StudentProfileEditor(
                                studentUser = studentUser,
                                profile = profile,
                                objetivos = state.objetivosCatalog,
                                especialidades = state.especialidadesCatalog,
                                onSave = onSaveProfile
                            )
                        }
                    }
                }
            }
        }
    }

    proposalTargetCoach?.let { coachRes ->
        SendProposalDialog(
            targetName = coachRes.user.nombre,
            defaultRate = coachRes.tarifaEfectivaCop,
            defaultSchedule = profile.horariosDisponibles.firstOrNull()?.let { "${it.dia} ${it.franja}" } ?: "LUN 17:00-21:00",
            defaultDiscount = if (coachRes.profile.descuentoActivo.habilitado) coachRes.profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetCoach = null },
            onConfirm = { msg, rate, discount, schedule ->
                onSendProposal(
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
                    defaultBudget = profile.presupuestoMaxCop,
                    defaultModality = profile.modalidadPreferida,
                    objetivos = state.objetivosCatalog,
                    especialidades = state.especialidadesCatalog,
                    onPublish = { o, e, z, h, b, m, d ->
                        onPublishRequest(o, e, z, h, b, m, d)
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
            defaultBudgetText = profile.presupuestoMaxCop.toString(),
            onApply = { modalidad, budget, km, yrs ->
                filterModality = modalidad
                maxBudgetText = budget
                maxDistanceKm = km
                minExpYears = yrs
                filtersExpanded = false
            },
            onDismiss = { filtersExpanded = false }
        )
    }
}

@Composable
private fun ExploreFiltersSheet(
    initialModalidad: TrainingModality,
    initialBudgetText: String,
    initialDistanceKm: Double,
    initialMinExpYears: Int,
    defaultModalidad: TrainingModality,
    defaultBudgetText: String,
    onApply: (TrainingModality, String, Double, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var modalidad by remember { mutableStateOf(initialModalidad) }
    var budgetText by remember { mutableStateOf(initialBudgetText) }
    var distanceKm by remember { mutableDoubleStateOf(initialDistanceKm) }
    var minExp by remember { mutableIntStateOf(initialMinExpYears) }

    MiProfeSheet(onDismissRequest = onDismiss) { close ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filtros",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
                TextButton(onClick = {
                    modalidad = defaultModalidad
                    budgetText = defaultBudgetText
                    distanceKm = 15.0
                    minExp = 0
                }) {
                    Text("Restablecer", color = MiProfeTextMuted)
                }
            }

            Text("Modalidad", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TrainingModality.entries) { mod ->
                    FilterChip(
                        selected = modalidad == mod,
                        onClick = { modalidad = mod },
                        label = { Text(mod.label) }
                    )
                }
            }

            OutlinedTextField(
                value = budgetText,
                onValueChange = { budgetText = it.filter(Char::isDigit) },
                label = { Text("Presupuesto máximo por sesión (COP)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Radio máximo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
                    Text(
                        "${distanceKm.toInt()} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono),
                        color = MiProfeInk
                    )
                }
                MiProfeSlider(
                    value = distanceKm.toFloat(),
                    onValueChange = { distanceKm = it.toDouble() },
                    valueRange = 2f..25f
                )
            }

            Text("Experiencia mínima", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(0, 2, 4, 6)) { yrs ->
                    FilterChip(
                        selected = minExp == yrs,
                        onClick = { minExp = yrs },
                        label = { Text(if (yrs == 0) "Cualquiera" else "$yrs+ años") }
                    )
                }
            }

            MiProfePrimaryButton(
                text = "Aplicar filtros",
                height = 50.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = { close { onApply(modalidad, budgetText, distanceKm, minExp) } }
            )
        }
    }
}

@Composable
private fun CompareMetricRow(
    label: String,
    value: String,
    leadingIcon: ImageVector? = null,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MiProfeTextMuted
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (highlight) MiProfeLimeText else MiProfeTextMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono),
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
                color = if (highlight) MiProfeLimeText else MiProfeInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OpenRequestPublisher(
    defaultObjetivo: String,
    defaultZona: String,
    defaultBudget: Int,
    defaultModality: TrainingModality,
    objetivos: List<CatalogItem>,
    especialidades: List<CatalogItem>,
    onPublish: (String, String, String, String, Int, TrainingModality, String) -> Unit
) {
    var objetivo by remember { mutableStateOf(defaultObjetivo) }
    var especialidad by remember { mutableStateOf(especialidades.firstOrNull()?.key ?: "hipertrofia") }
    var zona by remember { mutableStateOf(defaultZona) }
    var horario by remember { mutableStateOf("LUN y MIE 17:00-21:00") }
    var presupuestoText by remember { mutableStateOf(defaultBudget.toString()) }
    var modalidad by remember { mutableStateOf(defaultModality) }
    var descripcion by remember { mutableStateOf("") }

    SectionCard(
        title = "Publicar solicitud abierta",
        subtitle = "Recibe propuestas directas de coaches en tu zona",
        showHeaderDivider = true
    ) {
        MiProfeAlertBanner(
            severity = AlertSeverity.INFO,
            message = "Tu teléfono y correo permanecen ocultos hasta que aceptes una oferta"
        )

        Text(
            "1. Objetivo y especialidad",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objetivos) { obj ->
                FilterChip(
                    selected = objetivo == obj.key,
                    onClick = { objetivo = obj.key },
                    label = { Text(obj.label) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidades) { esp ->
                FilterChip(
                    selected = especialidad == esp.key,
                    onClick = { especialidad = esp.key },
                    label = { Text(esp.label) }
                )
            }
        }

        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

        Text(
            "2. Zona y modalidad",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.zonasValleAburra) { z ->
                FilterChip(
                    selected = zona == z.nombre,
                    onClick = { zona = z.nombre },
                    label = { Text(z.nombre) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TrainingModality.entries) { m ->
                FilterChip(
                    selected = modalidad == m,
                    onClick = { modalidad = m },
                    label = { Text(m.label) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = horario,
                onValueChange = { horario = it },
                label = { Text("Horario") },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.2f),
                singleLine = true
            )
            OutlinedTextField(
                value = presupuestoText,
                onValueChange = { presupuestoText = it.filter(Char::isDigit) },
                label = { Text("Presupuesto COP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }

        OutlinedTextField(
            value = descripcion,
            onValueChange = { descripcion = it },
            label = { Text("Cuéntanos brevemente tu meta en gimnasio") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        MiProfePrimaryButton(
            text = "Publicar solicitud",
            icon = Icons.Default.Campaign,
            enabled = horario.isNotBlank() && (presupuestoText.toIntOrNull() ?: defaultBudget) > 0,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onPublish(
                    objetivo,
                    especialidad,
                    zona,
                    horario,
                    presupuestoText.toIntOrNull() ?: defaultBudget,
                    modalidad,
                    descripcion.ifBlank { "Busco coach de gimnasio en $zona" }
                )
                descripcion = ""
            }
        )
    }
}

@Composable
private fun StudentProfileEditor(
    studentUser: User,
    profile: StudentProfile,
    objetivos: List<CatalogItem>,
    especialidades: List<CatalogItem>,
    onSave: (StudentProfile, GeoLocation?) -> Unit
) {
    var objetivo by remember(profile) { mutableStateOf(profile.objetivo) }
    var specs by remember(profile) { mutableStateOf(profile.especialidadesInteres.toSet()) }
    var level by remember(profile) { mutableStateOf(profile.nivelExperiencia) }
    var selectedLocation by remember(studentUser) { mutableStateOf(studentUser.ubicacionBase) }
    var budgetText by remember(profile) { mutableStateOf(profile.presupuestoMaxCop.toString()) }
    var modality by remember(profile) { mutableStateOf(profile.modalidadPreferida) }
    var horarios by remember(profile) { mutableStateOf(studentSchedulesToPairs(profile.horariosDisponibles)) }

    SectionCard(
        title = "Preferencias de entrenamiento",
        subtitle = "Actualiza tu meta, presupuesto COP y horarios disponibles",
        showHeaderDivider = true
    ) {
        Text(
            "Objetivo primario",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objetivos) { obj ->
                FilterChip(
                    selected = objetivo == obj.key,
                    onClick = { objetivo = obj.key },
                    label = { Text(obj.label) }
                )
            }
        }
        Text(
            "Especialidades de interés",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidades) { esp ->
                val selected = specs.contains(esp.key)
                FilterChip(
                    selected = selected,
                    onClick = { specs = if (selected) specs - esp.key else specs + esp.key },
                    label = { Text(esp.label) }
                )
            }
        }
        Text(
            "Nivel actual",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudentLevel.entries.forEach { lv ->
                FilterChip(
                    selected = level == lv,
                    onClick = { level = lv },
                    label = { Text(lv.label) }
                )
            }
        }
        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
        LocationPickerField(
            location = selectedLocation,
            label = "Ubicación donde vives / entrenas",
            onLocationSelected = { selectedLocation = it }
        )
        Text(
            "Modalidad preferida",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TrainingModality.entries) { m ->
                FilterChip(
                    selected = modality == m,
                    onClick = { modality = m },
                    label = { Text(m.label) }
                )
            }
        }
        Text(
            "Disponibilidad horaria",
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
        OutlinedTextField(
            value = budgetText,
            onValueChange = { budgetText = it.filter(Char::isDigit) },
            label = { Text("Techo presupuestario por sesión (COP)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        MiProfePrimaryButton(
            text = "Guardar requerimientos",
            icon = Icons.Default.Check,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val updated = profile.copy(
                    objetivo = objetivo,
                    especialidadesInteres = specs.toList().ifEmpty { listOf("hipertrofia") },
                    nivelExperiencia = level,
                    zonasPreferidas = listOf(selectedLocation.barrio),
                    horariosDisponibles = pairsToStudentSchedules(horarios),
                    presupuestoMaxCop = budgetText.toIntOrNull() ?: profile.presupuestoMaxCop,
                    modalidadPreferida = modality
                )
                onSave(updated, selectedLocation)
            }
        )
    }
}
