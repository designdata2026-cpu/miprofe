package com.miprofe.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted
import java.time.format.TextStyle
import java.util.Locale
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.NextSession
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.Session
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeOnLime
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

/** La que viene y las demás de la semana. */
internal data class Sessions(val next: Session?, val rest: List<Session>)

/** Las sesiones de [me]; se recalculan cada minuto y al volver a la app. */
@Composable
internal fun rememberSessions(proposals: List<ConnectionProposal>, me: String): Sessions {
    val owner = LocalLifecycleOwner.current
    fun find(): Sessions {
        val now = ZonedDateTime.now(NextSession.ZONE)
        val next = NextSession.find(proposals, me, now)
        return Sessions(next, NextSession.week(proposals, me, now) - listOfNotNull(next).toSet())
    }
    val sessions by produceState(find(), proposals, me, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = find()
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }
    return sessions
}

@Composable
internal fun rememberNextSession(proposals: List<ConnectionProposal>, me: String): Session? =
    rememberSessions(proposals, me).next

/** Con quién es una sesión y dónde. */
private class SessionWith(val other: User?, val firstName: String, val virtual: Boolean, val zone: AburraZone?) {
    val place: String? get() = if (virtual) "Virtual" else zone?.nombre
}

private fun sessionWith(state: MiProfeUiState, viewer: User, proposal: ConnectionProposal): SessionWith {
    val isCoach = viewer.rol == UserRole.COACH
    val otherId = proposal.otherId(viewer.id)
    val other = state.users.firstOrNull { it.id == otherId }
    val virtual = proposalModality(
        state, proposal,
        coach = state.coachProfiles[if (isCoach) viewer.id else otherId],
        student = state.studentProfiles[if (isCoach) otherId else viewer.id]
    ) == TrainingModality.VIRTUAL
    // Solo la zona pública del alumno: la ubicación privada no sale de aquí.
    val zone = GymCatalogs.zoneById(
        GymCatalogs.zoneIdOf((if (isCoach) other else viewer)?.ubicacionBase?.barrio.orEmpty())
    )
    return SessionWith(other, proposal.otherName(viewer.id).substringBefore(' '), virtual, zone)
}

@Composable
internal fun NextSessionCard(state: MiProfeUiState, viewer: User, session: Session) {
    val isCoach = viewer.rol == UserRole.COACH
    val with = sessionWith(state, viewer, session.proposal)
    val other = with.other
    val firstName = with.firstName
    val virtual = with.virtual
    val zone = with.zone
    val context = LocalContext.current
    val end = Schedule.time(session.end)
    val until = "hasta ${if (end.startsWith("1:")) "la" else "las"} $end"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = MiProfeLime, contentColor = MiProfeOnLime, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Tu próxima sesión", style = MaterialTheme.typography.labelMedium)
                    Text(
                        if (session.ongoing) "Ahora" else "${session.day}, ${Schedule.time(session.start)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Entrenas ${if (isCoach) "a" else "con"} $firstName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        listOfNotNull(with.place, until).joinToString(", ").replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                HeadCircle(publicAvatar(other), 56.dp)
            }
        }
        val whatsApp = whatsAppNumber(other?.telefonoContacto.orEmpty().trim())
        val email = other?.email.orEmpty().trim()
        val canGo = !virtual && zone != null
        val canWrite = whatsApp != null || email.isNotEmpty()
        if (canGo || canWrite) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canGo) {
                    MiProfeSecondaryButton(
                        text = "Cómo llegar",
                        onClick = {
                            val query = Uri.encode("${zone!!.nombre}, ${zone.ciudad}")
                            openOutside(context, Intent(Intent.ACTION_VIEW, "geo:0,0?q=$query".toUri()))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (canWrite) {
                    MiProfeSecondaryButton(
                        text = "Escribirle",
                        onClick = {
                            openOutside(
                                context,
                                if (whatsApp != null) Intent(Intent.ACTION_VIEW, "https://wa.me/$whatsApp".toUri())
                                else Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri())
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Las demás sesiones de la semana del alumno, una tarjeta por cada una. */
@Composable
internal fun WeekSessions(state: MiProfeUiState, viewer: User, sessions: List<Session>, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Actividades de la semana",
            style = MaterialTheme.typography.titleMedium,
            color = MiProfeInk,
            modifier = Modifier.semantics { heading() }
        )
        // Sin ancho ni alto fijos: con letra grande la tarjeta crece y la hora no se corta.
        Row(
            Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sessions.forEach { session ->
                val with = sessionWith(state, viewer, session.proposal)
                val time = Schedule.time(session.start)
                val title = if (session.ongoing) "Ahora" else "${session.day}, $time"
                val spokenDay = if (session.day == "Hoy" || session.day == "Mañana") session.day
                else session.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("es")).replaceFirstChar { it.uppercase() }
                val spoken = listOfNotNull(
                    if (session.ongoing) "Ahora" else "$spokenDay, $time",
                    "con ${with.firstName}",
                    with.place
                ).joinToString(", ")
                Surface(
                    onClick = onOpen,
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MiProfeBorder),
                    modifier = Modifier.widthIn(min = 144.dp).fillMaxHeight().semantics { contentDescription = spoken }
                ) {
                    Column(
                        Modifier.padding(16.dp).clearAndSetSemantics {},
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HeadCircle(publicAvatar(with.other), 44.dp)
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MiProfeInk)
                        Text(with.firstName, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                        with.place?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted) }
                    }
                }
            }
        }
    }
}
