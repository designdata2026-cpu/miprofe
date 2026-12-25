package com.miprofe.app.ui.screens.student

import androidx.compose.runtime.Composable
import com.miprofe.app.ui.components.ReviewedReportNotice
import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.ui.components.coachSchedulesToPairs
import com.miprofe.app.ui.components.slotsSentence
import com.miprofe.app.ui.components.enterOnce
import com.miprofe.app.ui.components.CardSkeletons
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.CharacterEmptyState
import com.miprofe.app.ui.components.ownAvatar
import kotlin.math.roundToInt
import com.miprofe.app.domain.matching.CoachVisibility
import com.miprofe.app.domain.matching.CoachTextSearch
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.miprofe.app.domain.matching.MatchingEngine
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.Session
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.screens.NextSessionCard
import com.miprofe.app.ui.screens.Sessions
import com.miprofe.app.ui.screens.WeekSessions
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
    sessions: Sessions,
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
    onPublish: () -> Unit,
    bell: @Composable () -> Unit,
    onOpenCoach: (id: String, face: Rect) -> Unit
) {
    val filterModality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val showDistance = filterModality != TrainingModality.VIRTUAL && studentUser.ubicacionBase.barrio.isNotBlank()
    val filterSpecialty = viewModel.filterSpecialty
    val comparedCoachIds = viewModel.comparedCoachIds

    // Buscando solo quedan el saludo, el campo, los chips y los resultados.
    val query = viewModel.searchText
    val searching = query.isNotBlank()
    val found = if (searching) searchResults.filter { CoachTextSearch.matches(it.user, it.profile, query) } else searchResults

    val reviewed = Reports.unseen(state.reports, studentUser.id, state.reportesVistos)
    if (!searching && reviewed.isNotEmpty()) item { ReviewedReportNotice { viewModel.markReportsSeen(reviewed) } }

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
            bell()
        }
    }

    // Con key fija el campo no pierde el foco cuando lo de alrededor aparece o desaparece.
    item(key = "buscador") {
        val focus = LocalFocusManager.current
        OutlinedTextField(
            value = viewModel.searchText,
            onValueChange = { viewModel.searchText = it },
            placeholder = { Text("Nombre, especialidad o barrio", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (viewModel.searchText.isEmpty()) null else {
                {
                    IconButton(onClick = { viewModel.searchText = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Borrar búsqueda")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (!searching) sessions.next?.let { session ->
        item { NextSessionCard(state, studentUser, session) }
    }

    if (!searching && sessions.rest.isNotEmpty()) item {
        WeekSessions(state, studentUser, sessions.rest) {
            viewModel.inbox.filter = 1
            goTo(StudentTab.BANDEJA)
        }
    }

    if (!searching) pendingProposals.firstOrNull()?.let { proposal ->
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

    if (searching && !(coachPairs.isEmpty() && state.coachesLoading)) {
        item(key = "cuantos") {
            Text(
                when (found.size) { 0 -> "Sin resultados"; 1 -> "1 resultado"; else -> "${found.size} resultados" },
                style = MaterialTheme.typography.labelMedium,
                color = MiProfeTextMuted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }

    // Quien coincide con el texto pero no pasa los filtros.
    val outside = if (!searching) 0 else coachPairs.count {
        it.second.modalidades.isNotEmpty() && CoachTextSearch.matches(it.first, it.second, query)
    } - found.size

    if (coachPairs.isEmpty() && state.coachesLoading) {
        item { CardSkeletons() }
    } else if (found.isEmpty() && searching) {
        if (outside == 0) item {
            CharacterEmptyState(
                avatar = ownAvatar(studentUser),
                stance = Stance.CRUZADO,
                speech = "Nadie coincide con «${query.trim()}»",
                actionLabel = "Borrar búsqueda",
                onAction = { viewModel.searchText = "" }
            )
        }
    } else if (found.isEmpty()) {
        item {
            if (coachPairs.isEmpty()) {
                CharacterEmptyState(
                    avatar = ownAvatar(studentUser),
                    stance = Stance.CADERA,
                    speech = "Aún no hay coaches",
                    detail = "Publica lo que buscas para que te escriban cuando lleguen",
                    actionLabel = "Publicar solicitud",
                    onAction = onPublish
                )
            } else {
                CharacterEmptyState(
                    avatar = ownAvatar(studentUser),
                    stance = Stance.CRUZADO,
                    speech = "Con esos filtros no hay nadie. ¿Los quitamos?",
                    actionLabel = "Limpiar filtros",
                    onAction = viewModel::clearFilters
                )
            }
        }
    } else {
        // Primero quien más encaja; el porqué puede nombrar molestias, así que no sale de la pantalla.
        val ranked = found
            .map { it to Suggestions.evaluate(it.user, it.profile, studentUser, profile, state.health) }
            .sortedWith(
                compareBy<Pair<CoachSearchResult, CoachMatch>, User>(CoachVisibility.order(filterModality == TrainingModality.VIRTUAL)) { it.first.user }
                    .thenByDescending { it.second.score }
            )
        itemsIndexed(ranked, key = { _, pair -> pair.first.user.id }) { index, (res, match) ->
            val compared = res.user.id in comparedCoachIds
            Box(Modifier.enterOnce("explorar:${studentUser.id}", index)) {
                CoachEntry(
                    res = res,
                    match = match,
                    featured = index == 0 && !searching,
                    showDistance = showDistance,
                    compared = compared,
                    canCompare = compared || comparedCoachIds.size < 3,
                    onContact = { onContact(res) },
                    onCompare = { viewModel.toggleCompared(res.user.id) },
                    onOpen = { onOpenCoach(res.user.id, it) }
                )
            }
        }
    }

    if (outside > 0) item {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Hay $outside ${if (found.isEmpty()) "" else "más "}fuera de tus filtros",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeInk
            )
            TextButton(onClick = viewModel::clearFilters) { Text("Limpiar filtros", color = MiProfeInk) }
        }
    }
}

/** El primer coach va grande y abierto; los demás son filas que abren su pantalla. */
@Composable
private fun CoachEntry(
    res: CoachSearchResult,
    match: CoachMatch,
    featured: Boolean,
    showDistance: Boolean,
    compared: Boolean,
    canCompare: Boolean,
    onContact: () -> Unit,
    onCompare: () -> Unit,
    onOpen: (face: Rect) -> Unit
) {
    var credentials by rememberSaveable(res.user.id) { mutableStateOf(false) }

    if (featured) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(if (compared) 1.5.dp else 1.dp, if (compared) MiProfeInk else MiProfeBorder)
        ) {
            Column {
                Box(Modifier.fillMaxWidth().background(MiProfeLime).padding(top = 8.dp)) {
                    AvatarFigure(publicAvatar(res.user), Stance.CADERA, Modifier.fillMaxWidth().height(170.dp))
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CoachName(res.user, MaterialTheme.typography.titleLarge, res.profile.frase)
                    CoachSummary(res, match, showDistance)
                    CoachActions(compared, canCompare, onContact, onCompare)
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
                        CoachDetails(res.profile)
                    }
                }
            }
        }
    } else {
        val specialties = res.profile.especialidades.joinToString(", ") { GymCatalogs.especialidadLabel(it) }
        val density = LocalDensity.current
        var face by remember { mutableStateOf(Rect.Zero) }
        Column(
            Modifier.fillMaxWidth().onGloballyPositioned {
                // La cara de PersonRow: 46 dp, a 8 dp del borde de arriba.
                val row = it.boundsInWindow()
                face = with(density) { Rect(Offset(row.left, row.top + 8.dp.toPx()), Size(46.dp.toPx(), 46.dp.toPx())) }
            }
        ) {
            PersonRow(
                user = res.user,
                subtitle = listOfNotNull(
                    specialties.takeIf { it.isNotEmpty() },
                    "%.1f km".format(res.distanciaKm).takeIf { showDistance && res.user.ubicacionBase.barrio.isNotBlank() }
                ).joinToString(", "),
                onClick = { onOpen(face) },
                badge = true
            ) {
                Text(
                    formatCopShort(res.tarifaEfectivaCop),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
            }
            HorizontalDivider(color = MiProfeBorder)
        }
    }
}

/** Por qué encaja, sus datos, el precio y la promo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CoachSummary(res: CoachSearchResult, match: CoachMatch?, showDistance: Boolean) {
    val coach = res.profile
    val specialties = coach.especialidades.joinToString(", ") { GymCatalogs.especialidadLabel(it) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        match?.let { MatchReason(it) }
        if (match != null && match.asked > 0) {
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
                coach.experienceLabel,
                "%.1f km".format(res.distanciaKm).takeIf { showDistance && res.user.ubicacionBase.barrio.isNotBlank() },
                res.user.ubicacionBase.barrio.takeIf { it.isNotBlank() }
            ).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
            }
        }
        if (specialties.isNotEmpty()) {
            Text(specialties, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
        }
        if (res.tarifaEfectivaCop > 0) PriceLine(res)
        coach.ofertaInicial?.let { DiagnosticChip(it) }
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
    }
}

/** "$40.000 por sesión, antes $50.000", con el de antes tachado. */
@Composable
private fun PriceLine(res: CoachSearchResult) {
    val usual = MatchingEngine.usualRateCop(res.profile, res.tarifaEfectivaCop)
    val small = MaterialTheme.typography.bodyMedium.toSpanStyle().copy(color = MiProfeTextMuted, fontWeight = FontWeight.Normal)
    Text(
        buildAnnotatedString {
            append("${formatCopShort(res.tarifaEfectivaCop)} por sesión")
            if (usual != null) {
                withStyle(small) {
                    append(", antes\u00A0")
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(formatCopShort(usual)) }
                }
            }
        },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MiProfeInk
    )
}

@Composable
internal fun CoachDetails(coach: CoachProfile) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (coach.modalidades.isNotEmpty()) {
            Text(coach.modalidades.joinToString(" · ") { it.label }, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
        }
        if (coach.metodologia.isNotBlank()) Text(coach.metodologia, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
        val slots = coachSchedulesToPairs(coach.disponibilidadHoraria)
        Text(if (slots.isEmpty()) "Horario por definir" else slotsSentence(slots), style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
        coach.estudios.forEach {
            Text("${it.titulo} · ${it.institucion} (${it.ano})", style = MaterialTheme.typography.labelSmall, color = MiProfeTextMuted)
        }
        coach.casosExito.forEach {
            Text("Caso (${it.duracionMeses} meses): ${it.descripcion}", style = MaterialTheme.typography.labelSmall, color = MiProfeSuccessFg)
        }
    }
}

@Composable
internal fun CoachActions(
    compared: Boolean,
    canCompare: Boolean,
    onContact: () -> Unit,
    onCompare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
}

@Composable
internal fun CoachName(user: User, style: TextStyle, frase: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(user.nombre, style = style, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
        if (frase.isNotBlank()) Text(frase, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
        CoachBadge(user)
    }
}


private const val MIN_BUDGET = 20_000f
private const val BUDGET_STEP = 5_000f
/** La última posición del control: sin tope. */
private const val NO_BUDGET = 155_000f
private const val MIN_KM = 2f
private const val MAX_KM = 25f
private const val NO_KM = 26f

/** Nombre, valor a la vista y control que se detiene en cada paso. */
@Composable
private fun FilterSlider(
    title: String,
    value: String,
    position: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono), color = MiProfeInk)
        }
        MiProfeSlider(
            value = position.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = ((range.endInclusive - range.start) / step).roundToInt() - 1,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = value
            }
        )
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
    var modalidad by rememberSaveable { mutableStateOf(initialModalidad) }
    var budgetText by rememberSaveable { mutableStateOf(initialBudgetText) }
    var distanceKm by rememberSaveable { mutableDoubleStateOf(initialDistanceKm) }
    var minExp by rememberSaveable { mutableIntStateOf(initialMinExpYears) }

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

            val budget = budgetText.toIntOrNull()
            FilterSlider(
                title = "Presupuesto máximo por sesión",
                value = budget?.let { formatCopShort(it) } ?: "Sin tope",
                position = budget?.toFloat() ?: NO_BUDGET,
                range = MIN_BUDGET..NO_BUDGET,
                step = BUDGET_STEP,
                onChange = { budgetText = if (it >= NO_BUDGET) "" else it.roundToInt().toString() }
            )
            FilterSlider(
                title = "Radio máximo",
                value = if (distanceKm > MAX_KM) "Sin límite" else "${distanceKm.toInt()} km",
                position = distanceKm.coerceAtMost(NO_KM.toDouble()).toFloat(),
                range = MIN_KM..NO_KM,
                step = 1f,
                onChange = { distanceKm = if (it > MAX_KM) Double.MAX_VALUE else it.roundToInt().toDouble() }
            )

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
