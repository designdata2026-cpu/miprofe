package com.miprofe.app.ui.screens.student

import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.Pills
import com.miprofe.app.domain.matching.CoachMatch
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay

typealias PublishRequest = (String, String, String, String, Int, TrainingModality, String) -> Unit

/** El porqué de un coach, en una línea, y cuánto coincide. */
@Composable
internal fun MatchReason(match: CoachMatch) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(match.reason, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
        if (match.asked > 0) {
            Text(
                "Coincide en ${match.met} de ${match.asked} ${if (match.asked == 1) "cosa" else "cosas"} que pediste",
                style = MaterialTheme.typography.labelSmall,
                color = MiProfeTextMuted
            )
        }
    }
}

/** "Tus profes sugeridos": lo primero que ve el alumno al terminar el cuestionario. */
@Composable
fun SuggestionsScreen(
    state: MiProfeUiState,
    studentUser: User,
    onPublish: PublishRequest,
    onExplore: () -> Unit
) {
    val profile = state.studentProfiles[studentUser.id] ?: StudentProfile(userId = studentUser.id)
    var publishing by rememberSaveable { mutableStateOf(false) }
    val touch = remember { TouchOrigin() }
    val suggested = remember(state.users, state.coachProfiles, studentUser, profile, state.health) {
        val coaches = state.users.mapNotNull { user -> state.coachProfiles[user.id]?.let { user to it } }
        Suggestions.suggest(coaches, studentUser, profile, state.health)
    }
    BackHandler { onExplore() }

    if (state.coachesLoading) {
        LoadingPills(state, studentUser)
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .then(touch.modifier)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Tus profes sugeridos", style = MaterialTheme.typography.headlineSmall, color = MiProfeInk)
        suggested.notice?.let { MiProfeAlertBanner(severity = AlertSeverity.INFO, message = it) }

        if (suggested.matches.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Search,
                title = "Todavía no hay profes para lo que pides",
                subtitle = "Publica tu solicitud, ya llena con lo que respondiste, y te escriben",
                actionLabel = "Publicar solicitud",
                onAction = { publishing = true }
            )
        }
        suggested.matches.forEach { match ->
            PersonRow(match.user, match.reason) {
                Text(formatCopShort(match.rateCop), style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
            }
        }
        MiProfePrimaryButton(
            text = "Ir a Explorar",
            height = 50.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = onExplore
        )
    }

    if (publishing) {
        PublishRequestSheet(state, studentUser, profile, onPublish, origin = touch.last) { publishing = false }
    }
}

/** "Armando tu match": solo mientras faltan datos; no añade espera. */
@Composable
private fun LoadingPills(state: MiProfeUiState, studentUser: User) {
    val published = state.users.count {
        it.rol == UserRole.COACH && it.activo && it.perfilCompletado && it.estadoVerificacion == VerificationStatus.VERIFICADO
    }
    val process = Pills.process(studentUser.ubicacionBase.barrio, state.coachProfiles.values, published)
    val pills = listOf(process) + state.pills.ifEmpty { Pills.fallback }
    var index by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000)
            index++
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = MiProfeInk)
        Text("Armando tu match", style = MaterialTheme.typography.headlineSmall, color = MiProfeInk)
        Text(
            pills[index % pills.size],
            style = MaterialTheme.typography.bodyLarge,
            color = MiProfeTextMuted,
            textAlign = TextAlign.Center
        )
    }
}

/** La solicitud sale llena con lo respondido. Las molestias no van. */
@Composable
internal fun PublishRequestSheet(
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    onPublish: PublishRequest,
    editing: OpenRequest? = null,
    origin: Offset? = null,
    onDismiss: () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    GrowScreen(onDismiss = onDismiss, enterMs = 420, exitMs = 300) { progress, close ->
        val light = MiProfeSurface.luminance() > .5f
        DialogBars(darkStatusIcons = light, darkNavigationIcons = light)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (reduceMotion) progress() else (progress() * 3f).coerceAtMost(1f) }
                .growFrom(origin, progress, reduceMotion)
                .background(MiProfeSurface)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) { Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = MiProfeInk) }
                Text(
                    if (editing == null) "Tu aviso" else "Editar aviso",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            OpenRequestPublisher(
                defaultObjetivo = profile.objetivo,
                defaultZona = studentUser.ubicacionBase.barrio,
                // Con "No sé, sugiéreme" se propone lo que sirve para la meta.
                defaultEspecialidad = profile.disciplinaDeseada.takeIf { key -> state.especialidadesCatalog.any { it.key == key } }
                    ?: Suggestions.goalBranches[profile.objetivo]?.first().orEmpty(),
                defaultHorario = profile.horariosDisponibles.joinToString(", ") { "${it.dia} ${it.franja}" },
                defaultBudget = profile.presupuestoMaxCop,
                defaultModality = profile.modalidadPreferida,
                objetivos = state.objetivosCatalog,
                especialidades = state.especialidadesCatalog,
                onPublish = { o, e, z, h, b, m, d ->
                    onPublish(o, e, z, h, b, m, d)
                    close()
                },
                editing = editing
            )
            }
        }
    }
}
