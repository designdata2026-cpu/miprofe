package com.miprofe.app.ui.screens.coach

import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.CharacterEmptyState
import com.miprofe.app.domain.model.mainRateCop
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.Session
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.CoachViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.screens.NextSessionCard
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.summaryTab(
    state: MiProfeUiState,
    nextSession: Session?,
    coachUser: User,
    profile: CoachProfile,
    viewModel: CoachViewModel,
    suggestedStudents: List<StudentSuggestion>,
    matchingOpenRequests: List<OpenRequest>,
    activeStudentsCount: Int,
    pendingProposalsCount: Int,
    goTo: (CoachTab) -> Unit,
    onPropose: (StudentSuggestion) -> Unit
) {
    val reviewed = Reports.unseen(state.reports, coachUser.id, state.reportesVistos)
    if (reviewed.isNotEmpty()) item { ReviewedReportNotice { viewModel.markReportsSeen(reviewed) } }

    item {
        AnimatedEntrance {
            MiProfePageHeader(
                title = "Resumen",
                subtitle = "Especialidades: ${profile.especialidades.joinToString { GymCatalogs.especialidadLabel(it) }}",
                metrics = listOf(
                    "Tarifa" to formatCopShort(profile.mainRateCop),
                    "Tablón" to matchingOpenRequests.size.toString()
                ),
                actionLabel = if (matchingOpenRequests.isNotEmpty()) "Solicitudes" else "Mi perfil",
                onAction = {
                    goTo(
                        if (matchingOpenRequests.isNotEmpty()) CoachTab.SOLICITUDES else CoachTab.PERFIL
                    )
                }
            )
        }
    }

    nextSession?.let { session ->
        item { NextSessionCard(state, coachUser, session) }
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
                onClick = { viewModel.inbox.filter = 1; goTo(CoachTab.PROPUESTAS) },
                modifier = Modifier.weight(1f)
            )
            AnimatedKpiCard(
                label = "Pendientes",
                targetValue = pendingProposalsCount,
                highlight = pendingProposalsCount > 0,
                onClick = { viewModel.inbox.filter = 0; goTo(CoachTab.PROPUESTAS) },
                modifier = Modifier.weight(1f)
            )
            AnimatedKpiCard(
                label = "Franjas/sem.",
                targetValue = profile.disponibilidadHoraria.sumOf { it.franjas.size },
                onClick = { goTo(CoachTab.PERFIL) },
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
            CharacterEmptyState(
                avatar = ownAvatar(coachUser),
                stance = Stance.CADERA,
                speech = "Sin sugerencias nuevas",
                detail = "Amplía tus especialidades o zonas de cobertura en tu perfil para conectar con más alumnos",
                actionLabel = "Editar perfil",
                onAction = { goTo(CoachTab.PERFIL) }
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
                        HeadCircle(publicAvatar(suggestion.user), 44.dp)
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
                                text = suggestion.profile.nivelExperiencia?.label ?: "Nivel sin indicar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MiProfeTextMuted,
                                maxLines = 1
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = suggestion.profile.presupuestoMaxCop?.let { formatCopShort(it) } ?: "—",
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

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetaTagPill(
                            text = "Meta: " + suggestion.profile.objetivo.let { if (it.isBlank()) "sin indicar" else GymCatalogs.objetivoLabel(it) },
                            containerColor = MiProfeLime.copy(alpha = 0.28f),
                            contentColor = MiProfeInk
                        )
                        MetaTagPill(
                            text = suggestion.user.ubicacionBase.barrio.ifBlank { suggestion.profile.ciudad },
                            icon = Icons.Default.LocationOn
                        )
                        if (suggestion.coincideZona) {
                            MetaTagPill(
                                text = "En tu zona",
                                icon = Icons.Default.Check,
                                containerColor = MiProfeSuccessBg,
                                contentColor = MiProfeSuccessFg
                            )
                        }
                        if (suggestion.coincideHorario) {
                            MetaTagPill(
                                text = "Horario",
                                icon = Icons.Default.Check,
                                containerColor = MiProfeSuccessBg,
                                contentColor = MiProfeSuccessFg
                            )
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
                        onClick = { onPropose(suggestion) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
