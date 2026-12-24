package com.miprofe.app.ui.screens.student

import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.CharacterEmptyState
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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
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
        val coaches = state.users.filterNot { it.pausado }.mapNotNull { user -> state.coachProfiles[user.id]?.let { user to it } }
        Suggestions.suggest(coaches, studentUser, profile, state.health)
    }
    BackHandler { onExplore() }

    if (state.coachesLoading) {
        LoadingPills(state, studentUser)
        return
    }

    if (suggested.matches.isNotEmpty()) {
        Found(studentUser, suggested.notice, suggested.matches, onExplore)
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

        CharacterEmptyState(
            avatar = ownAvatar(studentUser),
            stance = Stance.SALUDA,
            speech = "Todavía no hay profes para lo que pides",
            detail = "Publica tu solicitud, ya llena con lo que respondiste, y te escriben",
            actionLabel = "Publicar solicitud",
            onAction = { publishing = true }
        )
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

/** Con resultados: el personaje los celebra arriba y abajo queda la salida a Explorar. */
@Composable
private fun Found(user: User, notice: String?, matches: List<CoachMatch>, onExplore: () -> Unit) {
    LimeStatusBar()
    BoxWithConstraints(Modifier.fillMaxSize().background(MiProfeSurface)) {
        // Acostado no cabe el personaje: queda el globo.
        val compact = maxHeight < 500.dp
        val fieldHeight = (maxHeight * .32f).coerceIn(200.dp, 300.dp)
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MiProfeLime)
                    .statusBarsPadding()
                    .padding(top = 16.dp)
                    .then(if (compact) Modifier.padding(bottom = 16.dp) else Modifier.height(fieldHeight)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SpeechBubble(
                    if (matches.size == 1) "Encontré un profe para ti" else "Encontré ${matches.size} profes para ti",
                    Modifier.semantics { heading() }
                )
                if (!compact) {
                    StepFigure(ownAvatar(user), Stance.FESTEJA, Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp))
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                notice?.let { MiProfeAlertBanner(severity = AlertSeverity.INFO, message = it) }
                matches.forEachIndexed { index, match ->
                    PersonRow(match.user, match.reason, Modifier.enterOnce("sugeridos:${user.id}", index)) {
                        Text(formatCopShort(match.rateCop), style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                    }
                }
            }
            MiProfePrimaryButton(
                text = "Ir a Explorar",
                height = 52.dp,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                onClick = onExplore
            )
        }
    }
}

/** "Armando tu match": solo mientras faltan datos; no añade espera. */
@Composable
private fun LoadingPills(state: MiProfeUiState, studentUser: User) {
    LimeStatusBar()
    val reduceMotion = rememberReduceMotion()
    val published = state.users.count {
        it.rol == UserRole.COACH && it.activo && !it.pausado && it.perfilCompletado && it.estadoVerificacion == VerificationStatus.VERIFICADO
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
            .background(MiProfeLime)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Trainer(Modifier.fillMaxWidth().weight(1f, fill = false).height(340.dp))
        Text("Armando tu match", style = MaterialTheme.typography.headlineSmall, color = MiProfeOnLime)
        Crossfade(pills[index % pills.size], animationSpec = tween(if (reduceMotion) 150 else 240), label = "frase") {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
                color = MiProfeOnLime,
                textAlign = TextAlign.Center,
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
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
        DialogBars(darkStatusIcons = true, darkNavigationIcons = MiProfeSurface.luminance() > .5f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (reduceMotion) progress() else (progress() * 3f).coerceAtMost(1f) }
                .growFrom(origin, progress, reduceMotion)
        ) {
            OpenRequestPublisher(
                avatar = ownAvatar(studentUser),
                defaultObjetivo = profile.objetivo,
                defaultZona = studentUser.ubicacionBase.barrio,
                defaultEspecialidad = profile.disciplinaDeseada,
                defaultHorario = profile.horariosDisponibles.joinToString(", ") { "${it.dia} ${it.franja}" },
                defaultBudget = profile.presupuestoMaxCop,
                defaultModality = profile.modalidadPreferida,
                objetivos = state.objetivosCatalog,
                especialidades = state.especialidadesCatalog,
                coaches = state.coachProfiles.values,
                onClose = close,
                onPublish = { o, e, z, h, b, m, d ->
                    onPublish(o, e, z, h, b, m, d)
                    close()
                },
                editing = editing
            )
        }
    }
}
