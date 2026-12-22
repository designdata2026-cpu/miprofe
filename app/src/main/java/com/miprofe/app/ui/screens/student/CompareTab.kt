package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeLimeText
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal fun LazyListScope.compareTab(
    studentUser: User,
    profile: StudentProfile,
    viewModel: StudentViewModel,
    coachPairs: List<Pair<User, CoachProfile>>,
    searchResults: List<CoachSearchResult>,
    goTo: (StudentTab) -> Unit,
    onContact: (CoachSearchResult) -> Unit
) {
    val filterModality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val showDistance = filterModality != TrainingModality.VIRTUAL && studentUser.ubicacionBase.barrio.isNotBlank()
    val comparedCoachIds = viewModel.comparedCoachIds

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
                        tarifaEfectivaCop = MatchingEngine.effectiveRateCop(p, filterModality ?: p.modalidades.first())
                    )
                }
            }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = "Comparador lado a lado",
                count = compared.size,
                trailing = if (compared.isNotEmpty()) {
                    {
                        TextButton(onClick = { viewModel.clearCompared() }) {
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
                    onAction = { goTo(StudentTab.EXPLORADOR) }
                )
            } else {
                if (compared.size < 3) {
                    MiProfeAlertBanner(
                        severity = AlertSeverity.INFO,
                        message = "Puedes añadir hasta ${3 - compared.size} coach(es) más desde Explorar",
                        actionLabel = "Explorar",
                        onAction = { goTo(StudentTab.EXPLORADOR) }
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
                        val isBestRating = compared.size > 1 && item.profile.totalResenas > 0 && item.profile.valoracionPromedio == bestRating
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
                                        onClick = { viewModel.toggleCompared(item.user.id) },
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
                                    value = item.profile.ratingLabel,
                                    leadingIcon = Icons.Default.Star,
                                    highlight = isBestRating
                                )
                                CompareMetricRow(
                                    label = "Experiencia",
                                    value = "${item.profile.anosExperiencia} años"
                                )
                                CompareMetricRow(
                                    label = "Distancia",
                                    value = if (showDistance) "${"%.1f".format(item.distanciaKm)} km" else "No aplica",
                                    highlight = showDistance && isClosest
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
                                    onClick = { onContact(item) },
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
