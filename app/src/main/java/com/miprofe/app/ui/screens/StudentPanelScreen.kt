package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.ai.GeminiAssistant
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBlue
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeNavy
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.launch

private enum class StudentTab(val label: String) {
    EXPLORADOR("Explorar"),
    COMPARADOR("Comparar"),
    TABLON("Tablón"),
    BANDEJA("Bandeja"),
    PERFIL("Perfil")
}

@OptIn(ExperimentalLayoutApi::class)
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

    var filterModality by remember(profile) { mutableStateOf(profile.modalidadPreferida) }
    var filterSpecialty by remember { mutableStateOf<String?>(null) }
    var maxBudgetText by remember(profile) { mutableStateOf(profile.presupuestoMaxCop.toString()) }
    var minExpYears by remember { mutableIntStateOf(0) }
    var maxDistanceKm by remember { mutableDoubleStateOf(15.0) }

    var comparedCoachIds by remember { mutableStateOf(listOf<String>()) }
    var aiInsights by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loadingInsightFor by remember { mutableStateOf<String?>(null) }
    var proposalTargetCoach by remember { mutableStateOf<CoachSearchResult?>(null) }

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

    val myOpenRequests = remember(state.openRequests, studentUser.id) {
        state.openRequests.filter { it.alumnoId == studentUser.id }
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
                    selected = selectedTab == StudentTab.EXPLORADOR,
                    onClick = { selectedTab = StudentTab.EXPLORADOR },
                    icon = { Icon(Icons.Default.Search, null) },
                    label = { Text("Explorar") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.COMPARADOR,
                    onClick = { selectedTab = StudentTab.COMPARADOR },
                    icon = { Icon(Icons.AutoMirrored.Filled.CompareArrows, null) },
                    label = { Text("Comparar (${comparedCoachIds.size})") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.TABLON,
                    onClick = { selectedTab = StudentTab.TABLON },
                    icon = { Icon(Icons.Default.Campaign, null) },
                    label = { Text("Tablón") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.BANDEJA,
                    onClick = { selectedTab = StudentTab.BANDEJA },
                    icon = { Icon(Icons.Default.Inbox, null) },
                    label = { Text("Bandeja") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == StudentTab.PERFIL,
                    onClick = { selectedTab = StudentTab.PERFIL },
                    icon = { Icon(Icons.Default.Person, null) },
                    label = { Text("Perfil") },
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
                                GymHeroBanner(
                                    title = "Encuentra tu Coach de Gimnasio",
                                    subtitle = "Objetivo actual: ${GymCatalogs.objetivoLabel(profile.objetivo)} · Máx. ${formatCop(profile.presupuestoMaxCop)}"
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${searchResults.size} coaches disponibles",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MiProfeNavy
                                )
                                FilledTonalButton(onClick = { filtersExpanded = !filtersExpanded }) {
                                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (filtersExpanded) "Ocultar filtros" else "Filtrar búsqueda")
                                }
                            }
                        }

                        item {
                            AnimatedVisibility(visible = filtersExpanded) {
                                SectionCard(
                                    title = "Filtros cruzados",
                                    subtitle = "Modalidad, especialidad, presupuesto COP y radio Haversine"
                                ) {
                                    Text("Modalidad:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(TrainingModality.entries) { mod ->
                                            FilterChip(
                                                selected = filterModality == mod,
                                                onClick = { filterModality = mod },
                                                label = { Text(mod.label) }
                                            )
                                        }
                                    }

                                    Text("Especialidad:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = filterSpecialty == null,
                                                onClick = { filterSpecialty = null },
                                                label = { Text("Todas") }
                                            )
                                        }
                                        items(state.especialidadesCatalog) { spec ->
                                            FilterChip(
                                                selected = filterSpecialty == spec.key,
                                                onClick = { filterSpecialty = spec.key },
                                                label = { Text(spec.label) }
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = maxBudgetText,
                                            onValueChange = { maxBudgetText = it.filter(Char::isDigit) },
                                            label = { Text("Presupuesto máx. COP") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Radio máx.: ${maxDistanceKm.toInt()} km",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                            Slider(
                                                value = maxDistanceKm.toFloat(),
                                                onValueChange = { maxDistanceKm = it.toDouble() },
                                                valueRange = 2f..25f
                                            )
                                        }
                                    }

                                    Text("Experiencia mínima:", style = MaterialTheme.typography.labelMedium)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(listOf(0, 2, 4, 6)) { yrs ->
                                            FilterChip(
                                                selected = minExpYears == yrs,
                                                onClick = { minExpYears = yrs },
                                                label = { Text(if (yrs == 0) "Cualquiera" else "${yrs}+ años") }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(searchResults, key = { it.user.id }) { res ->
                            val isCompared = comparedCoachIds.contains(res.user.id)
                            var detailsExpanded by remember { mutableStateOf(false) }
                            val scheduleLabels = remember(res.profile.disponibilidadHoraria) {
                                res.profile.disponibilidadHoraria.flatMap { ds -> ds.franjas.map { "${ds.dia} $it" } }
                            }
                            AnimatedEntrance {
                                SectionCard(
                                    title = "${res.user.nombre} · ${res.user.ubicacionBase.barrio}",
                                    subtitle = "${res.profile.nivelTrayectoria.label} · ${res.profile.anosExperiencia} años exp. · ★ ${res.profile.valoracionPromedio} (${res.profile.totalResenas}) · ${"%.1f".format(res.distanciaKm)} km"
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        VerificationBadge(res.user.estadoVerificacion)
                                        Surface(
                                            color = MiProfeBlue.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = formatCop(res.tarifaEfectivaCop) + " / sesión",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MiProfeBlue,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(res.profile.especialidades) { esp ->
                                            Surface(
                                                color = MiProfeNavy.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = GymCatalogs.especialidadLabel(esp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MiProfeNavy,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Horarios disponibles:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiProfeTextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                    SchedulePillsRow(scheduleLabels)

                                    if (res.profile.descuentoActivo.habilitado) {
                                        Surface(
                                            color = MiProfeLime.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "Promo: ${res.profile.descuentoActivo.condiciones}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MiProfeNavy,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (res.coincideHorario) {
                                        Text(
                                            text = "✓ Coincide con tu disponibilidad horaria",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF15803D),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    AnimatedVisibility(visible = detailsExpanded) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            HorizontalDivider()
                                            if (res.profile.metodologia.isNotBlank()) {
                                                Text(
                                                    text = "Metodología: ${res.profile.metodologia}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MiProfeNavy
                                                )
                                            }
                                            res.profile.estudios.forEach { est ->
                                                Text(
                                                    text = "• ${est.titulo} — ${est.institucion} (${est.ano})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MiProfeTextMuted
                                                )
                                            }
                                            res.profile.casosExito.forEach { caso ->
                                                Text(
                                                    text = "Caso de éxito (${caso.duracionMeses} meses): ${caso.descripcion}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF15803D)
                                                )
                                            }
                                        }
                                    }

                                    aiInsights[res.user.id]?.let { insight ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "Gemini Match: $insight",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { proposalTargetCoach = res }) {
                                            Text("Contactar")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                comparedCoachIds = if (isCompared) {
                                                    comparedCoachIds - res.user.id
                                                } else if (comparedCoachIds.size < 3) {
                                                    comparedCoachIds + res.user.id
                                                } else {
                                                    comparedCoachIds
                                                }
                                            }
                                        ) {
                                            Text(if (isCompared) "En comparador ✓" else "Comparar")
                                        }
                                        TextButton(onClick = { detailsExpanded = !detailsExpanded }) {
                                            Text(if (detailsExpanded) "Menos detalles" else "Ver títulos y casos")
                                        }
                                        TextButton(
                                            enabled = loadingInsightFor != res.user.id,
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
                                            Text(if (loadingInsightFor == res.user.id) "Analizando..." else "Gemini Match")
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

                            SectionCard(
                                title = "Módulo de comparación simultánea",
                                subtitle = "Matriz lado a lado de hasta 3 coaches (tarifa, valoración, títulos y horarios)"
                            ) {
                                if (compared.isEmpty()) {
                                    Text(
                                        "Selecciona hasta 3 coaches en 'Explorar' usando el botón 'Comparar'.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MiProfeTextMuted
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        compared.forEach { item ->
                                            Card(
                                                modifier = Modifier.width(220.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(item.user.nombre, fontWeight = FontWeight.Bold, color = MiProfeNavy)
                                                    VerificationBadge(item.user.estadoVerificacion)
                                                    HorizontalDivider()
                                                    Text("Sesión: ${formatCop(item.tarifaEfectivaCop)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                    Text("Mensual: ${formatCop(item.profile.tarifas.paqueteMensualCop)}", style = MaterialTheme.typography.bodySmall)
                                                    Text("Valoración: ★ ${item.profile.valoracionPromedio} (${item.profile.totalResenas})", style = MaterialTheme.typography.bodySmall)
                                                    Text("Experiencia: ${item.profile.anosExperiencia} años", style = MaterialTheme.typography.bodySmall)
                                                    Text("Distancia: ${"%.1f".format(item.distanciaKm)} km (${item.user.ubicacionBase.barrio})", style = MaterialTheme.typography.bodySmall)
                                                    Text(
                                                        "Título: ${item.profile.estudios.firstOrNull()?.titulo ?: "Certificado"}",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    Text(
                                                        "Horarios: ${item.profile.disponibilidadHoraria.joinToString { "${it.dia} ${it.franjas.joinToString()}" }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MiProfeTextMuted
                                                    )
                                                    TextButton(onClick = { comparedCoachIds = comparedCoachIds - item.user.id }) {
                                                        Text("Quitar")
                                                    }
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
                            OpenRequestPublisher(
                                defaultObjetivo = profile.objetivo,
                                defaultZona = studentUser.ubicacionBase.barrio,
                                defaultBudget = profile.presupuestoMaxCop,
                                defaultModality = profile.modalidadPreferida,
                                objetivos = state.objetivosCatalog,
                                especialidades = state.especialidadesCatalog,
                                onPublish = onPublishRequest
                            )
                        }
                        item {
                            Text(
                                text = "Mis solicitudes publicadas (${myOpenRequests.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeNavy
                            )
                        }
                        items(myOpenRequests, key = { it.id }) { req ->
                            SectionCard(
                                title = "${GymCatalogs.objetivoLabel(req.objetivo)} · ${req.zona}",
                                subtitle = "${req.estado.label} · Presupuesto: ${formatCop(req.presupuestoCop)}"
                            ) {
                                Text("Horario: ${req.horario} · ${req.modalidad.label}", style = MaterialTheme.typography.bodySmall)
                                Text(req.descripcion, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                            }
                        }
                    }

                    StudentTab.BANDEJA -> {
                        item {
                            Text(
                                text = "Bandeja de interacciones y sesiones (${myProposals.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeNavy
                            )
                        }
                        items(myProposals, key = { it.id }) { prop ->
                            val otherId = if (prop.emisorId == studentUser.id) prop.receptorId else prop.emisorId
                            val otherUser = state.users.firstOrNull { it.id == otherId }
                            val unlocked = MatchingEngine.isContactUnlocked(studentUser.id, otherId, state.proposals)

                            SectionCard(
                                title = "${prop.emisorNombre} → ${prop.receptorNombre}",
                                subtitle = "${prop.tipo.label} · ${formatCop(prop.ofertaTarifaCop)}"
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Horario: ${prop.horarioPropuesto}", style = MaterialTheme.typography.bodySmall)
                                    ProposalStatusBadge(prop.estado)
                                }
                                if (prop.descuentoOfrecido.isNotBlank()) {
                                    Text("Descuento: ${prop.descuentoOfrecido}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(prop.mensaje, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)

                                if (unlocked && otherUser != null) {
                                    HorizontalDivider()
                                    Text(
                                        text = "Contacto desbloqueado: ${otherUser.telefonoContacto} · ${otherUser.email}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MiProfeNavy
                                    )
                                } else {
                                    Text(
                                        text = "Teléfono y correo bloqueados hasta aceptar la propuesta.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiProfeTextMuted
                                    )
                                }

                                if (prop.receptorId == studentUser.id && prop.estado == ProposalStatus.PENDIENTE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onRespondProposal(prop.id, true) }) {
                                            Text("Aceptar propuesta")
                                        }
                                        OutlinedButton(onClick = { onRespondProposal(prop.id, false) }) {
                                            Text("Rechazar")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StudentTab.PERFIL -> {
                        item {
                            SectionCard(
                                title = "Mi Personaje, Foto y Medidas",
                                subtitle = "${studentUser.pesoKg.toInt()} kg · ${studentUser.estaturaCm} cm · ${studentUser.edad} años"
                            ) {
                                Button(
                                    onClick = onOpenAvatarSetup,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Editar personaje, foto y ubicación en mapa")
                                }
                            }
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
}

@OptIn(ExperimentalLayoutApi::class)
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
        subtitle = "Los coaches en tu zona podrán postularse con su oferta económica y horario"
    ) {
        Text("Objetivo:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objetivos) { obj ->
                FilterChip(
                    selected = objetivo == obj.key,
                    onClick = { objetivo = obj.key },
                    label = { Text(obj.label) }
                )
            }
        }
        Text("Especialidad buscada:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidades) { esp ->
                FilterChip(
                    selected = especialidad == esp.key,
                    onClick = { especialidad = esp.key },
                    label = { Text(esp.label) }
                )
            }
        }
        Text("Zona:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
        OutlinedTextField(
            value = horario,
            onValueChange = { horario = it },
            label = { Text("Disponibilidad horaria") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = presupuestoText,
            onValueChange = { presupuestoText = it.filter(Char::isDigit) },
            label = { Text("Presupuesto estimado por sesión (COP)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = descripcion,
            onValueChange = { descripcion = it },
            label = { Text("Descripción de tu meta en gimnasio") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
        Button(
            onClick = {
                onPublish(
                    objetivo,
                    especialidad,
                    zona,
                    horario,
                    presupuestoText.toIntOrNull() ?: defaultBudget,
                    modalidad,
                    descripcion.ifBlank { "Busco coach de gimnasio en $zona." }
                )
                descripcion = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Publicar en tablón abierto")
        }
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
        title = "Perfil y requerimientos de gimnasio",
        subtitle = "Personaliza tu objetivo, presupuesto en COP y zona en el Valle de Aburrá"
    ) {
        Text("Objetivo primario:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objetivos) { obj ->
                FilterChip(
                    selected = objetivo == obj.key,
                    onClick = { objetivo = obj.key },
                    label = { Text(obj.label) }
                )
            }
        }
        Text("Especialidades de interés:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
        Text("Nivel actual:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudentLevel.entries.forEach { lv ->
                FilterChip(
                    selected = level == lv,
                    onClick = { level = lv },
                    label = { Text(lv.label) }
                )
            }
        }
        LocationPickerField(
            location = selectedLocation,
            label = "Ubicación donde vives / entrenas",
            onLocationSelected = { selectedLocation = it }
        )
        Text("Modalidad preferida:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TrainingModality.entries) { m ->
                FilterChip(
                    selected = modality == m,
                    onClick = { modality = m },
                    label = { Text(m.label) }
                )
            }
        }
        Text("Disponibilidad horaria:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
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
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Guardar requerimientos")
        }
    }
}
