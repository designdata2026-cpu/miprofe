package com.miprofe.app.ui.screens.student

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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.ui.theme.MiProfeWarnBg
import com.miprofe.app.ui.theme.MiProfeWarnFg

internal fun LazyListScope.exploreTab(
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    viewModel: StudentViewModel,
    coachPairs: List<Pair<User, CoachProfile>>,
    searchResults: List<CoachSearchResult>,
    activeFiltersCount: Int,
    pendingInboxCount: Int,
    goTo: (StudentTab) -> Unit,
    onOpenFilters: () -> Unit,
    onContact: (CoachSearchResult) -> Unit
) {
    val filterModality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val showDistance = filterModality != TrainingModality.VIRTUAL && studentUser.ubicacionBase.barrio.isNotBlank()
    val filterSpecialty = viewModel.filterSpecialty
    val comparedCoachIds = viewModel.comparedCoachIds

    item {
        AnimatedEntrance {
            MiProfePageHeader(
                greeting = studentUser.nombre.trim().takeIf { it.isNotEmpty() }?.let { "Hola, $it" },
                title = if (showDistance) "Coaches cerca de ${studentUser.ubicacionBase.barrio}" else "Coaches para ti",
                subtitle = listOfNotNull(
                    profile.objetivo.takeIf { it.isNotBlank() }?.let { "Meta: ${GymCatalogs.objetivoLabel(it)}" },
                    filterModality?.label ?: "Cualquier modalidad"
                ).joinToString(" · "),
                metrics = listOf(
                    "Coaches" to searchResults.size.toString(),
                    "Tope" to (profile.presupuestoMaxCop?.let { formatCopShort(it) } ?: "Sin tope")
                ),
                actionLabel = if (comparedCoachIds.isNotEmpty()) {
                    "Comparar (${comparedCoachIds.size})"
                } else {
                    "Publicar"
                },
                onAction = {
                    goTo(
                        if (comparedCoachIds.isNotEmpty()) StudentTab.COMPARADOR else StudentTab.TABLON
                    )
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
                onAction = { goTo(StudentTab.BANDEJA) }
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
                    onClick = { viewModel.filterSpecialty = null },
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
                        viewModel.filterSpecialty = if (isSelected) null else spec.key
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
                    onClick = { onOpenFilters() }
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
                        viewModel.filterSpecialty = null
                        viewModel.minExpYears = 0
                        viewModel.maxDistanceKm = 25.0
                        viewModel.budgetOverride = "200000"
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
                                text = res.profile.ratingLabel,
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
                                text = if (showDistance) "${"%.1f".format(res.distanciaKm)} km · ${res.user.ubicacionBase.barrio}"
                                else res.user.ubicacionBase.barrio,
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

                    viewModel.aiInsights[res.user.id]?.let { insight ->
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
                            onClick = { onContact(res) },
                            modifier = Modifier.weight(1.2f)
                        )
                        MiProfeSecondaryButton(
                            text = if (isCompared) "Comparando" else "Comparar",
                            icon = if (isCompared) Icons.Default.Check else Icons.AutoMirrored.Filled.CompareArrows,
                            selected = isCompared,
                            height = 44.dp,
                            onClick = {
                                viewModel.toggleCompared(res.user.id)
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
                            enabled = viewModel.loadingInsightFor != res.user.id,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            onClick = { viewModel.askInsight(studentUser, profile, res) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Insights,
                                contentDescription = null,
                                tint = MiProfeInk,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (viewModel.loadingInsightFor == res.user.id) "Analizando" else "Gemini Match",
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
