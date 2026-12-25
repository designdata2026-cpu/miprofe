package com.miprofe.app.ui.screens.coach

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.CoachVisibility
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.ScheduleFit
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal fun CoachProfile.covers(request: OpenRequest): Boolean =
    zonasCobertura.any { GymCatalogs.sameZone(it, request.zona) }

/** Primero la que cabe en su horario, luego la de su zona, luego la de su especialidad. */
internal fun bestFirst(requests: List<OpenRequest>, profile: CoachProfile): List<OpenRequest> {
    val marked = coachSchedulesToPairs(profile.disponibilidadHoraria)
    // Entera, a medias, sin saber y ninguna hora.
    fun fit(request: OpenRequest): Int {
        val days = ScheduleFit.days(request.horario, marked) ?: return 1
        return if (days.miss.isEmpty()) 3 else if (days.fit.isNotEmpty()) 2 else 0
    }
    return requests.sortedWith(
        compareByDescending<OpenRequest> { fit(it) }
            .thenByDescending { profile.covers(it) }
            .thenByDescending { it.especialidad in profile.especialidades }
    )
}

internal fun LazyListScope.requestsTab(
    coachUser: User,
    profile: CoachProfile,
    requests: List<OpenRequest>,
    total: Int,
    lockedHomeVisits: Int,
    taken: Set<String>,
    users: List<User>,
    loading: Boolean,
    recentFirst: Boolean,
    onOrder: (recent: Boolean) -> Unit,
    activeFilters: Int,
    onFilters: () -> Unit,
    onClearFilters: () -> Unit,
    goTo: (CoachTab) -> Unit,
    onSeeProposal: (studentId: String) -> Unit,
    onApply: (OpenRequest) -> Unit,
    onPublish: () -> Unit
) {
    if (coachUser.pausado) item { PausedNotice() }
    val canSend = CoachVisibility.canSendProposals(coachUser, profile)
    // En pausa o rechazado, publicar no le abre nada.
    if (!canSend && !coachUser.sinPropuestas) {
        item {
            MiProfeAlertBanner(
                severity = AlertSeverity.WARNING,
                message = "Publica tu perfil para ofrecer sesiones",
                actionLabel = "Publicar mi perfil",
                onAction = onPublish
            )
        }
    }
    item {
        val students = requests.map { it.alumnoId }.distinct().size
        Text(
            when {
                requests.isEmpty() -> "Solicitudes en tus zonas"
                requests.any { !profile.covers(it) } -> if (requests.size == 1) "1 solicitud para ti" else "${requests.size} solicitudes para ti"
                students == 1 -> "1 alumno busca en tus zonas"
                else -> "$students alumnos buscan en tus zonas"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MiProfeInk
        )
    }
    if (lockedHomeVisits > 0) {
        item {
            MiProfeAlertBanner(
                severity = AlertSeverity.INFO,
                message = if (lockedHomeVisits == 1) "Hay 1 solicitud a domicilio. Se abre cuando verifiquemos tu perfil."
                else "Hay $lockedHomeVisits solicitudes a domicilio. Se abren cuando verifiquemos tu perfil."
            )
        }
    }
    if (total == 0 && loading) {
        item { CardSkeletons() }
        return
    }
    if (total == 0) {
        item {
            CharacterEmptyState(
                avatar = ownAvatar(coachUser),
                stance = Stance.TABLA,
                speech = "No hay solicitudes abiertas aún",
                detail = "Amplía tus zonas de cobertura o especialidades en tu perfil para recibir más oportunidades",
                actionLabel = "Ajustar cobertura",
                onAction = { goTo(CoachTab.PERFIL) }
            )
        }
        return
    }
    item {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !recentFirst, onClick = { onOrder(false) }, label = { Text("Los que mejor encajan") })
            FilterChip(selected = recentFirst, onClick = { onOrder(true) }, label = { Text("Más recientes") })
            FilterChip(
                selected = activeFilters > 0,
                onClick = onFilters,
                leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, Modifier.size(16.dp)) },
                label = { Text(if (activeFilters > 0) "Filtros ($activeFilters)" else "Filtros") }
            )
        }
    }
    if (requests.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = ownAvatar(coachUser),
                stance = Stance.CRUZADO,
                speech = "Con esos filtros no hay nadie. ¿Los quitamos?",
                actionLabel = "Limpiar filtros",
                onAction = onClearFilters
            )
        }
    }
    itemsIndexed(requests, key = { _, it -> it.id }) { index, request ->
        val days = ScheduleFit.days(request.horario, coachSchedulesToPairs(profile.disponibilidadHoraria))
        RequestCard(request, users.firstOrNull { it.id == request.alumnoId }, days, Modifier.enterOnce("solicitudes:${coachUser.id}", index)) {
            when {
                coachUser.sinPropuestas -> Unit
                request.alumnoId in taken -> MiProfeSecondaryButton(
                    text = "Ver propuesta",
                    onClick = { onSeeProposal(request.alumnoId) },
                    modifier = Modifier.fillMaxWidth()
                )
                !canSend -> Unit
                days?.miss.orEmpty().isEmpty() ->
                    MiProfePrimaryButton(text = "Ofrecerle una sesión", onClick = { onApply(request) }, modifier = Modifier.fillMaxWidth())
                else -> MiProfeSecondaryButton(text = "Proponer otro día", onClick = { onApply(request) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RequestCard(request: OpenRequest, student: User?, days: ScheduleFit.DayFit?, modifier: Modifier, action: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MiProfeBorder)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeadCircle(publicAvatar(student ?: User(id = request.alumnoId)), 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(request.alumnoNombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
                    Text(
                        listOf(GymCatalogs.objetivoLabel(request.objetivo), "hasta ${formatCopShort(request.presupuestoCop)}")
                            .filter { it.isNotBlank() }.joinToString().replaceFirstChar(Char::uppercase),
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
            }
            if (request.descripcion.isNotBlank()) {
                Text(request.descripcion, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
            }
            val how = when (request.modalidad) {
                TrainingModality.PRESENCIAL -> "en gimnasio"
                TrainingModality.DOMICILIO -> "a domicilio"
                TrainingModality.VIRTUAL -> "virtual"
            }
            Detail(Icons.Default.LocationOn, listOf(request.zona, how).filter { it.isNotBlank() }.joinToString().replaceFirstChar(Char::uppercase))
            if (request.horario.isNotBlank()) Detail(Icons.Default.AccessTime, Schedule.show(request.horario))
            days?.let {
                val fits = it.miss.isEmpty()
                Detail(if (fits) Icons.Default.Check else Icons.Default.AccessTime, ScheduleFit.line(it), if (fits) MiProfeSuccessFg else MiProfeInk)
            }
            action()
        }
    }
}

@Composable
private fun Detail(icon: ImageVector, text: String, color: androidx.compose.ui.graphics.Color = MiProfeInk) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RequestFilters(
    modality: TrainingModality?,
    onlyMyZones: Boolean,
    onDismiss: () -> Unit,
    onApply: (TrainingModality?, Boolean) -> Unit
) {
    var mode by rememberSaveable { mutableStateOf(modality) }
    var zones by rememberSaveable { mutableStateOf(onlyMyZones) }
    MiProfeSheet(onDismissRequest = onDismiss) { close ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filtros", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MiProfeInk, modifier = Modifier.weight(1f))
                TextButton(onClick = { mode = null; zones = false }) { Text("Restablecer", color = MiProfeTextMuted) }
            }
            Text("Modalidad", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TrainingModality.entries.forEach {
                    FilterChip(selected = mode == it, onClick = { mode = it.takeIf { picked -> picked != mode } }, label = { Text(it.label) })
                }
            }
            Row(
                Modifier.fillMaxWidth().toggleable(value = zones, role = Role.Switch) { zones = it },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Solo en mis zonas", color = MiProfeInk, modifier = Modifier.weight(1f))
                Switch(checked = zones, onCheckedChange = null)
            }
            MiProfePrimaryButton(text = "Aplicar filtros", height = 50.dp, modifier = Modifier.fillMaxWidth(), onClick = { close { onApply(mode, zones) } })
        }
    }
}
