package com.miprofe.app.ui.screens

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

/** La próxima sesión de [me]; se recalcula cada minuto y al volver a la app. */
@Composable
internal fun rememberNextSession(proposals: List<ConnectionProposal>, me: String): Session? {
    val owner = LocalLifecycleOwner.current
    fun find() = NextSession.find(proposals, me, ZonedDateTime.now(NextSession.ZONE))
    val session by produceState(find(), proposals, me, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = find()
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }
    return session
}

@Composable
internal fun NextSessionCard(state: MiProfeUiState, viewer: User, session: Session) {
    val proposal = session.proposal
    val isCoach = viewer.rol == UserRole.COACH
    val otherId = proposal.otherId(viewer.id)
    val other = state.users.firstOrNull { it.id == otherId }
    val firstName = proposal.otherName(viewer.id).substringBefore(' ')
    val virtual = proposalModality(
        state, proposal,
        coach = state.coachProfiles[if (isCoach) viewer.id else otherId],
        student = state.studentProfiles[if (isCoach) otherId else viewer.id]
    ) == TrainingModality.VIRTUAL
    // Solo la zona pública del alumno: la ubicación privada no sale de aquí.
    val zone = GymCatalogs.zoneById(
        GymCatalogs.zoneIdOf((if (isCoach) other else viewer)?.ubicacionBase?.barrio.orEmpty())
    )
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
                    val place = if (virtual) "Virtual" else zone?.nombre
                    Text(
                        listOfNotNull(place, until).joinToString(", ").replaceFirstChar { it.uppercase() },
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
