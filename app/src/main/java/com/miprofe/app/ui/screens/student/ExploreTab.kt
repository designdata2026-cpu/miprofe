package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import com.miprofe.app.domain.matching.CoachMatch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.Session
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.screens.NextSessionCard
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.exploreTab(
    nextSession: Session?,
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    viewModel: StudentViewModel,
    coachPairs: List<Pair<User, CoachProfile>>,
    searchResults: List<CoachSearchResult>,
    activeFiltersCount: Int,
    pendingProposals: List<ConnectionProposal>,
    goTo: (StudentTab) -> Unit,
    onOpenFilters: () -> Unit,
    onContact: (CoachSearchResult) -> Unit,
    onPublish: () -> Unit
) {
    val filterModality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val showDistance = filterModality != TrainingModality.VIRTUAL && studentUser.ubicacionBase.barrio.isNotBlank()
    val filterSpecialty = viewModel.filterSpecialty
    val comparedCoachIds = viewModel.comparedCoachIds

    item {
        Row(
            modifier = Modifier.fillMaxWidth().rise(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeadCircle(publicAvatar(studentUser), 52.dp)
            Column(Modifier.weight(1f)) {
                val firstName = studentUser.nombre.trim().substringBefore(' ')
                Text(
                    if (firstName.isEmpty()) "Hola" else "Hola, $firstName",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MiProfeInk
                )
                val goal = profile.objetivo.takeIf { it.isNotBlank() }?.let { GymCatalogs.objetivoLabel(it) }
                Text(
                    listOfNotNull(
                        (goal ?: "Coaches") + if (showDistance) " en ${studentUser.ubicacionBase.barrio}" else "",
                        profile.presupuestoMaxCop?.let { "hasta ${formatCopShort(it)}" }
                    ).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeTextMuted
                )
            }
        }
    }

    nextSession?.let { session ->
        item { NextSessionCard(state, studentUser, session) }
    }

    pendingProposals.firstOrNull()?.let { proposal ->
        item {
            val sender = state.users.firstOrNull { it.id == proposal.otherId(studentUser.id) }
            val others = pendingProposals.size - 1
            Surface(
                onClick = { goTo(StudentTab.BANDEJA) },
                color = MiProfeSuccessBg,
                contentColor = MiProfeSuccessFg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    sender?.let { HeadCircle(publicAvatar(it), 44.dp) }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${proposal.otherName(studentUser.id).substringBefore(' ')} te propone ${formatCopShort(proposal.ofertaTarifaCop)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            listOfNotNull(
                                Schedule.show(proposal.horarioPropuesto).takeIf { it.isNotBlank() },
                                if (others > 0) "y $others más por responder" else null
                            ).joinToString(" · ").ifEmpty { "Toca para responder" },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Ver bandeja")
                }
            }
        }
    }

    item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filterSpecialty == null,
                        onClick = { viewModel.filterSpecialty = null },
                        label = { Text("Todas") }
                    )
                }
                items(state.especialidadesCatalog) { spec ->
                    val isSelected = filterSpecialty == spec.key
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.filterSpecialty = if (isSelected) null else spec.key },
                        label = { Text(spec.label) }
                    )
                }
            }
            FilterChip(
                selected = activeFiltersCount > 0,
                onClick = onOpenFilters,
                leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, Modifier.size(16.dp)) },
                label = { Text(if (activeFiltersCount > 0) "Filtros ($activeFiltersCount)" else "Filtros") }
            )
        }
    }

    if (searchResults.isEmpty()) {
        item {
            if (coachPairs.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Search,
                    title = "Aún no hay coaches verificados",
                    subtitle = "Publica lo que buscas para que te escriban cuando lleguen",
                    actionLabel = "Publicar solicitud",
                    onAction = onPublish
                )
            } else {
                CharacterEmptyState(
                    avatar = studentUser.avatar,
                    stance = Stance.CRUZADO,
                    speech = "Con esos filtros no hay nadie. ¿Los quitamos?",
                    actionLabel = "Limpiar filtros",
                    onAction = {
                        viewModel.filterSpecialty = null
                        viewModel.minExpYears = 0
                        viewModel.maxDistanceKm = Double.MAX_VALUE
                        viewModel.budgetOverride = ""
                        viewModel.modalityOverride = null
                        viewModel.modalityFiltered = true
                    }
                )
            }
        }
    } else {
        // Primero quien más encaja; el porqué puede nombrar molestias, así que no sale de la pantalla.
        val ranked = searchResults
            .map { it to Suggestions.evaluate(it.user, it.profile, studentUser, profile, state.health) }
            .sortedByDescending { it.second.score }
        itemsIndexed(ranked, key = { _, pair -> pair.first.user.id }) { index, (res, match) ->
            val compared = res.user.id in comparedCoachIds
            CoachEntry(
                res = res,
                match = match,
                featured = index == 0,
                showDistance = showDistance,
                compared = compared,
                canCompare = compared || comparedCoachIds.size < 3,
                onContact = { onContact(res) },
                onCompare = { viewModel.toggleCompared(res.user.id) }
            )
        }
    }
}

/** El primer coach va grande y abierto; los demás son filas que se abren al tocarlas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachEntry(
    res: CoachSearchResult,
    match: CoachMatch,
    featured: Boolean,
    showDistance: Boolean,
    compared: Boolean,
    canCompare: Boolean,
    onContact: () -> Unit,
    onCompare: () -> Unit
) {
    var open by rememberSaveable(res.user.id) { mutableStateOf(false) }
    var credentials by rememberSaveable(res.user.id) { mutableStateOf(false) }
    val coach = res.profile
    val specialties = coach.especialidades.joinToString(", ") { GymCatalogs.especialidadLabel(it) }
    val distance = "%.1f km".format(res.distanciaKm).takeIf { showDistance }

    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MatchReason(match)
            if (match.asked > 0) {
                Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(match.asked) { i ->
                        Box(
                            Modifier
                                .size(width = 18.dp, height = 7.dp)
                                .background(if (i < match.met) MiProfeLime else MiProfeBorder, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOfNotNull(
                    "★ ${coach.ratingLabel}",
                    "${coach.anosExperiencia} años",
                    distance,
                    res.user.ubicacionBase.barrio.takeIf { it.isNotBlank() }
                ).forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                }
            }
            if (specialties.isNotEmpty()) {
                Text(specialties, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
            }
            Text(
                "${formatCopShort(res.tarifaEfectivaCop)} por sesión",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MiProfeInk
            )
            if (coach.descuentoActivo.habilitado && coach.descuentoActivo.condiciones.isNotBlank()) {
                Surface(color = MiProfeSuccessBg, contentColor = MiProfeSuccessFg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "Promo: ${coach.descuentoActivo.condiciones}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiProfePrimaryButton(text = "Contactar", onClick = onContact, modifier = Modifier.weight(1f))
                MiProfeSecondaryButton(
                    text = if (compared) "Comparando" else "Comparar",
                    icon = if (compared) Icons.Default.Check else null,
                    selected = compared,
                    enabled = canCompare,
                    onClick = onCompare,
                    modifier = Modifier.weight(1f)
                )
            }
            TextButton(onClick = { credentials = !credentials }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(
                    if (credentials) "Ocultar detalles" else "Títulos y casos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MiProfeTextMuted
                )
            }
            AnimatedVisibility(
                visible = credentials,
                enter = fadeIn(tween(170, easing = EmilEaseOut)) + expandVertically(tween(170, easing = EmilEaseOut)),
                exit = fadeOut(tween(120, easing = EmilEaseOut)) + shrinkVertically(tween(120, easing = EmilEaseOut))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(coach.metodologia, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
                    val slots = coach.disponibilidadHoraria.flatMap { ds -> ds.franjas.map { "${ds.dia} $it" } }
                    if (slots.isNotEmpty()) SchedulePillsRow(slots)
                    coach.estudios.forEach {
                        Text(
                            "${it.titulo} · ${it.institucion} (${it.ano})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiProfeTextMuted
                        )
                    }
                    coach.casosExito.forEach {
                        Text(
                            "Caso (${it.duracionMeses} meses): ${it.descripcion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiProfeSuccessFg
                        )
                    }
                }
            }
        }
    }

    if (featured) {
        Surface(
            modifier = Modifier.fillMaxWidth().rise(delayMs = 60),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(if (compared) 1.5.dp else 1.dp, if (compared) MiProfeInk else MiProfeBorder)
        ) {
            Column {
                Box(Modifier.fillMaxWidth().background(MiProfeLime).padding(top = 8.dp)) {
                    AvatarFigure(publicAvatar(res.user), Stance.CADERA, Modifier.fillMaxWidth().height(170.dp))
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoachName(res.user, MaterialTheme.typography.titleLarge)
                    body()
                }
            }
        }
    } else {
        Column(Modifier.fillMaxWidth().animateContentSize()) {
            PersonRow(
                user = res.user,
                subtitle = listOfNotNull(specialties.takeIf { it.isNotEmpty() }, distance).joinToString(", "),
                onClick = { open = !open }
            ) {
                Text(
                    formatCopShort(res.tarifaEfectivaCop),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
            }
            if (open) {
                Box(Modifier.padding(bottom = 8.dp)) { body() }
            }
            HorizontalDivider(color = MiProfeBorder)
        }
    }
}

@Composable
private fun CoachName(user: User, style: TextStyle) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(user.nombre, style = style, fontWeight = FontWeight.SemiBold, color = MiProfeInk, modifier = Modifier.weight(1f, fill = false))
        if (user.estadoVerificacion == VerificationStatus.VERIFICADO) {
            Icon(Icons.Default.VerifiedUser, contentDescription = "Verificado", tint = MiProfeSuccessFg, modifier = Modifier.size(18.dp))
        }
    }
}


@Composable
internal fun ExploreFiltersSheet(
    initialModalidad: TrainingModality?,
    initialBudgetText: String,
    initialDistanceKm: Double,
    initialMinExpYears: Int,
    defaultModalidad: TrainingModality?,
    defaultBudgetText: String,
    onApply: (TrainingModality?, String, Double, Int) -> Unit,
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
                .verticalScroll(rememberScrollState())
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
                        onClick = { modalidad = mod.takeIf { it != modalidad } },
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
                        if (distanceKm > 25) "Sin límite" else "${distanceKm.toInt()} km",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono),
                        color = MiProfeInk
                    )
                }
                MiProfeSlider(
                    value = distanceKm.coerceAtMost(25.0).toFloat(),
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
