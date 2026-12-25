package com.miprofe.app.ui.screens.coach

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.domain.matching.CoachWeek
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.Session
import com.miprofe.app.domain.matching.Slot
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.CoachViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.screens.NextSessionCard
import com.miprofe.app.ui.screens.student.PersonRow
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.domain.matching.CoachVisibility

internal fun LazyListScope.summaryTab(
    state: MiProfeUiState,
    nextSession: Session?,
    coachUser: User,
    profile: CoachProfile,
    viewModel: CoachViewModel,
    suggestedStudents: List<StudentSuggestion>,
    activeStudentsCount: Int,
    pendingProposalsCount: Int,
    goTo: (CoachTab) -> Unit,
    onEditSchedule: () -> Unit,
    onPropose: (StudentSuggestion) -> Unit,
    onPublish: () -> Unit,
    bell: @Composable () -> Unit
) {
    val reviewed = Reports.unseen(state.reports, coachUser.id, state.reportesVistos)
    if (reviewed.isNotEmpty()) item { ReviewedReportNotice { viewModel.markReportsSeen(reviewed) } }

    if (coachUser.pausado) item { PausedNotice() }

    // El borrador va en lugar del aviso de pendiente; el rechazo se sigue diciendo.
    if (profile.borrador && coachUser.estadoVerificacion != VerificationStatus.RECHAZADO) {
        item {
            MiProfeAlertBanner(
                severity = AlertSeverity.WARNING,
                message = "Tu perfil está guardado y nadie lo ve todavía",
                actionLabel = "Publicar mi perfil",
                onAction = onPublish
            )
        }
    } else if (coachUser.estadoVerificacion != VerificationStatus.VERIFICADO) {
        item {
            val pending = coachUser.estadoVerificacion == VerificationStatus.PENDIENTE
            MiProfeAlertBanner(
                severity = if (pending) AlertSeverity.WARNING else AlertSeverity.ERROR,
                title = "Estado de cuenta: ${coachUser.estadoVerificacion.label}",
                // En pausa ya lo dice PausedNotice: no está a la vista.
                message = if (pending && !coachUser.pausado) {
                    if (profile.modalidades.all { it == TrainingModality.DOMICILIO }) {
                        "Por ahora nadie te ve: solo ofreces domicilio. Suma gimnasio o virtual en Perfil."
                    } else {
                        "Ya te ven los alumnos, debajo de los coaches verificados. Los domicilios se abren cuando verifiquemos tu perfil."
                    }
                } else if (pending) {
                    "Tu perfil está en revisión por el equipo Mi Profe. Mientras tanto puedes configurar tus horarios y tarifas."
                } else {
                    state.motivoRechazo?.takeIf { it.isNotBlank() }
                        ?: "Tu verificación requiere revisión. Actualiza tus credenciales o contacta al administrador."
                }
            )
        }
    }

    item { Greeting(coachUser, bell) }

    nextSession?.let { session ->
        item { NextSessionCard(state, coachUser, session) }
    }

    val featured = suggestedStudents.firstOrNull()
    if (featured != null) {
        item(key = "featured") { FeaturedStudent(featured) { onPropose(featured) } }
        items(suggestedStudents.drop(1).take(3), key = { it.user.id }) { suggestion ->
            Column {
                PersonRow(
                    user = suggestion.user,
                    subtitle = listOfNotNull(
                        suggestion.especialidadesComunes.joinToString { GymCatalogs.especialidadLabel(it) },
                        suggestion.profile.presupuestoMaxCop?.let { "hasta ${formatCopShort(it)}" }
                    ).joinToString(", "),
                    onClick = { onPropose(suggestion) }
                )
                HorizontalDivider(color = MiProfeBorder)
            }
        }
    } else if (CoachVisibility.canSendProposals(coachUser, profile) && (state.coachesLoading || state.studentsLoading)) {
        item { CardSkeletons() }
    } else if (CoachVisibility.canSendProposals(coachUser, profile)) {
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
    }

    item {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(
                activeStudentsCount.toString(),
                if (activeStudentsCount == 1) "alumno activo" else "alumnos activos",
                Modifier.weight(1f)
            ) { viewModel.inbox.filter = 1; goTo(CoachTab.PROPUESTAS) }
            Figure(
                pendingProposalsCount.toString(),
                if (pendingProposalsCount == 1) "propuesta en espera" else "propuestas en espera",
                Modifier.weight(1f)
            ) { viewModel.inbox.filter = 0; goTo(CoachTab.PROPUESTAS) }
            Figure(profile.ratingLabel, "calificación", Modifier.weight(1f))
        }
    }

    item { Week(profile, featured, onEditSchedule) }
}

@Composable
internal fun PausedNotice() {
    MiProfeAlertBanner(
        severity = AlertSeverity.WARNING,
        message = "Tu perfil está en pausa mientras el equipo lo revisa. No sales en Explorar ni envías propuestas nuevas. Tus alumnos siguen contigo."
    )
}

@Composable
private fun Greeting(coach: User, bell: @Composable () -> Unit) {
    val zone = coach.ubicacionBase.barrio
    val role = if (coach.estadoVerificacion == VerificationStatus.VERIFICADO) "Coach verificado" else "Coach"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HeadCircle(ownAvatar(coach), 56.dp)
        Column(Modifier.weight(1f)) {
            Text(
                "Hola, ${coach.nombre.substringBefore(' ')}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MiProfeInk
            )
            Text(
                if (zone.isBlank()) role else "$role en $zone",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeTextMuted
            )
        }
        bell()
    }
}

@Composable
private fun FeaturedStudent(suggestion: StudentSuggestion, onPropose: () -> Unit) {
    val name = suggestion.user.nombre.substringBefore(' ')
    val fits = suggestion.coincideHorario
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MiProfeBorder)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().background(MiProfeLime).padding(top = 8.dp)) {
                AvatarFigure(publicAvatar(suggestion.user), Stance.SALUDA, Modifier.fillMaxWidth().height(170.dp))
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (fits) "$name busca lo que enseñas" else "$name busca en tus zonas",
                    style = MaterialTheme.typography.titleLarge,
                    color = MiProfeInk
                )
                Text(
                    CoachWeek.pitch(
                        suggestion.especialidadesComunes.map { GymCatalogs.especialidadLabel(it) },
                        CoachWeek.studentSlots(suggestion.profile.horariosDisponibles),
                        suggestion.profile.presupuestoMaxCop?.let { formatCopShort(it) }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeTextMuted
                )
                MiProfePrimaryButton(
                    text = if (fits) "Enviarle una propuesta" else "Proponerle otro día",
                    onClick = onPropose,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier, onClick: (() -> Unit)? = null) {
    Column(
        modifier.then(
            if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.semantics(mergeDescendants = true) {}
        ).padding(vertical = 4.dp)
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MiProfeInk)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
    }
}

/** Sus horas libres de la semana y, encima, las que el destacado también puede. */
@Composable
private fun Week(profile: CoachProfile, featured: StudentSuggestion?, onEdit: () -> Unit) {
    val mine = CoachWeek.coachSlots(profile.disponibilidadHoraria)
    val theirs = CoachWeek.studentSlots(featured?.profile?.horariosDisponibles.orEmpty())
    val pairs = coachSchedulesToPairs(profile.disponibilidadHoraria)
    val labelWidth = with(LocalDensity.current) { 44.sp.toDp() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tu semana", style = MaterialTheme.typography.titleMedium, color = MiProfeInk, modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Editar", color = MiProfeInk) }
        }
        Column(
            Modifier.clearAndSetSemantics {
                contentDescription = if (pairs.isEmpty()) "Sin horario marcado" else slotsSentence(pairs)
            },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WeekRow("", labelWidth) { day ->
                // Miércoles también empieza por M, como en cualquier calendario.
                Text(day.take(1), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
            }
            GymCatalogs.franjasHorarias.forEach { range ->
                val hours = Schedule.parse("LUN $range").orEmpty().first()
                WeekRow("${clock(hours.start)} a ${clock(hours.end)}", labelWidth) { day ->
                    val cell = CoachWeek.cell(Slot(day, hours.start, hours.end), mine, theirs)
                    Swatch(
                        when (cell) {
                            CoachWeek.Cell.BOTH -> MiProfeInk
                            CoachWeek.Cell.FREE -> MiProfeLime
                            CoachWeek.Cell.NONE -> MiProfeRaised
                        },
                        Modifier.fillMaxWidth().height(28.dp)
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Legend(MiProfeLime, "Libre")
            featured?.takeIf { CoachWeek.overlaps(mine, theirs) }?.let { Legend(MiProfeInk, "${it.user.nombre.substringBefore(' ')} también puede") }
        }
    }
}

@Composable
private fun WeekRow(label: String, labelWidth: androidx.compose.ui.unit.Dp, cell: @Composable (day: String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.width(labelWidth), style = MaterialTheme.typography.labelSmall, color = MiProfeTextMuted, maxLines = 1)
        GymCatalogs.diasSemana.forEach { day -> Box(Modifier.weight(1f)) { cell(day) } }
    }
}

@Composable
private fun Swatch(color: Color, modifier: Modifier) {
    Box(modifier.background(color, RoundedCornerShape(6.dp)))
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Swatch(color, Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
    }
}

private fun clock(minutes: Int) = (minutes / 60 + 11) % 12 + 1
