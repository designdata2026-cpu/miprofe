package com.miprofe.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.matching.ScheduleFit
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.ProposalInbox
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** La bandeja de los dos roles: las propuestas de [viewer] y lo que puede hacer con cada una. */
internal fun LazyListScope.proposalList(
    state: MiProfeUiState,
    viewer: User,
    inbox: ProposalInbox,
    proposals: List<ConnectionProposal>,
    empty: @Composable () -> Unit,
    waiting: @Composable () -> Unit
) {
    val pending = proposals.filter { it.estado == ProposalStatus.PENDIENTE }
    val accepted = proposals.filter { it.estado == ProposalStatus.ACEPTADA }
    val shown = when (inbox.filter) {
        0 -> pending
        1 -> accepted
        else -> proposals
    }

    item {
        val incoming = pending.filter { it.receptorId == viewer.id }
        Text(
            when {
                incoming.size == 1 && viewer.rol == UserRole.COACH ->
                    "${incoming[0].emisorNombre.substringBefore(' ')} quiere entrenar contigo"
                incoming.size == 1 -> "Una propuesta por responder"
                incoming.size > 1 -> "${incoming.size} propuestas por responder"
                pending.size == 1 -> "${pending[0].receptorNombre.substringBefore(' ')} tiene tu propuesta"
                viewer.rol == UserRole.COACH -> "Propuestas"
                else -> "Bandeja"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MiProfeInk
        )
    }
    if (proposals.isEmpty()) {
        item { empty() }
        return
    }
    item {
        SegmentedFilterRow(
            options = listOf("Pendientes" to pending.size, "Aceptadas" to accepted.size, "Todas" to proposals.size),
            selectedIndex = inbox.filter,
            onSelect = { inbox.filter = it }
        )
    }
    if (shown.isEmpty()) {
        item {
            Text("Sin propuestas en esta vista", style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)
        }
    }
    items(shown, key = { it.id }) { proposal ->
        Box(Modifier.animateItem()) { ProposalCard(state, viewer, proposal, inbox) }
    }
    if (inbox.filter != 1 && pending.any { it.emisorId == viewer.id }) {
        item {
            Column {
                Text(
                    "Mientras esperas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
                waiting()
            }
        }
    }
}

@Composable
private fun ProposalCard(state: MiProfeUiState, viewer: User, proposal: ConnectionProposal, inbox: ProposalInbox) {
    val incoming = proposal.receptorId == viewer.id
    val otherId = if (incoming) proposal.emisorId else proposal.receptorId
    val otherName = if (incoming) proposal.emisorNombre else proposal.receptorNombre
    val firstName = otherName.substringBefore(' ')
    val other = state.users.firstOrNull { it.id == otherId }
    val isCoach = viewer.rol == UserRole.COACH
    val coach = state.coachProfiles[if (isCoach) viewer.id else otherId]
    val student = state.studentProfiles[if (isCoach) otherId else viewer.id]

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MiProfeBorder)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeadCircle(publicAvatar(other), 56.dp)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            otherName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MiProfeInk,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isCoach && other?.estadoVerificacion == VerificationStatus.VERIFICADO) {
                            Icon(Icons.Default.VerifiedUser, "Verificado", tint = MiProfeSuccessFg, modifier = Modifier.size(18.dp))
                        }
                    }
                    val facts = if (isCoach) {
                        listOfNotNull(
                            student?.objetivo?.takeIf { it.isNotBlank() }?.let { GymCatalogs.objetivoLabel(it) },
                            other?.ubicacionBase?.barrio?.takeIf { it.isNotBlank() }?.let { "en $it" }
                        )
                    } else {
                        coach?.let {
                            listOfNotNull(
                                it.ratingLabel,
                                "${it.anosExperiencia} años",
                                it.especialidades.joinToString(" y ") { key -> GymCatalogs.especialidadLabel(key).lowercase() }
                                    .takeIf { text -> text.isNotBlank() }
                            )
                        }.orEmpty()
                    }
                    if (facts.isNotEmpty()) {
                        Text(facts.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                    }
                    sentOn(proposal.fechaCreacion)?.let {
                        Text(
                            "${if (incoming) "Recibida" else "Enviada"} $it",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiProfeTextMuted
                        )
                    }
                }
            }

            if (proposal.mensaje.isNotBlank()) {
                Text(
                    "“${proposal.mensaje}”",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MiProfeInk
                )
            }

            Steps(proposal.estado, incoming, firstName)

            // Precio: contra el tope del alumno o la tarifa del coach. Sin dato, sin comentario.
            var usual: Int? = null
            var rate: Int? = null
            if (coach != null) {
                val modality = state.openRequests.firstOrNull { it.id == proposal.solicitudOrigenId }?.modalidad
                    ?: student?.modalidadPreferida?.takeIf { it in coach.modalidades }
                    ?: coach.modalidades.firstOrNull()
                    ?: TrainingModality.PRESENCIAL
                usual = MatchingEngine.effectiveRateCop(coach.copy(descuentoActivo = ActiveDiscount()), modality)
                rate = MatchingEngine.effectiveRateCop(coach, modality)
            }
            val offer = proposal.ofertaTarifaCop
            val budget = student?.presupuestoMaxCop
            val priceNote = if (isCoach) {
                listOfNotNull(
                    rate?.let {
                        when {
                            offer == it && it != usual -> "Es tu tarifa con descuento"
                            offer == it -> "Es tu tarifa"
                            offer == usual -> "Es tu tarifa sin descuento"
                            offer < it -> "${formatCopShort(it - offer)} menos que tu tarifa de ${formatCopShort(it)}"
                            else -> "${formatCopShort(offer - it)} más que tu tarifa de ${formatCopShort(it)}"
                        }
                    },
                    budget?.let { "Su tope es ${formatCopShort(it)}" }
                ).joinToString(". ").takeIf { it.isNotEmpty() }
            } else {
                budget?.let {
                    if (offer <= it) "Dentro de tu tope de ${formatCopShort(it)}"
                    else "${formatCopShort(offer - it)} por encima de tu tope"
                }
            }
            Term(
                label = when {
                    isCoach && incoming -> "Te ofrece"
                    isCoach -> "Le ofreciste"
                    incoming -> "Precio"
                    else -> "Ofreciste"
                },
                value = formatCopShort(offer),
                struck = usual?.takeIf { offer < it }?.let { formatCopShort(it) },
                note = priceNote
            )
            if (proposal.horarioPropuesto.isNotBlank()) {
                val marked = if (isCoach) {
                    coach?.disponibilidadHoraria.orEmpty().flatMap { d -> d.franjas.map { d.dia to it } }.toSet()
                } else {
                    student?.horariosDisponibles.orEmpty().map { it.dia to it.franja }.toSet()
                }
                Term("Horario", proposal.horarioPropuesto, note = ScheduleFit.note(proposal.horarioPropuesto, marked))
            }
            if (proposal.descuentoOfrecido.isNotBlank()) {
                Surface(color = MiProfeSuccessBg, contentColor = MiProfeSuccessFg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "Incluye: ${proposal.descuentoOfrecido}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (incoming && proposal.estado == ProposalStatus.PENDIENTE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiProfePrimaryButton(text = "Aceptar", onClick = { inbox.askAccept(proposal) }, modifier = Modifier.weight(1f))
                    MiProfeSecondaryButton(text = "Rechazar", onClick = { inbox.reject(proposal) }, modifier = Modifier.weight(1f))
                }
            }
            if (proposal.estado != ProposalStatus.RECHAZADA) {
                Contact(other, unlocked = proposal.estado == ProposalStatus.ACEPTADA)
            }
        }
    }
}

private fun sentOn(seconds: Long): String? {
    if (seconds <= 0) return null
    val day = Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    if (day == today) return "hoy"
    val pattern = if (day.year == today.year) "d 'de' MMMM" else "d 'de' MMMM 'de' yyyy"
    return "el " + DateTimeFormatter.ofPattern(pattern, Locale("es", "CO")).format(day)
}

@Composable
private fun Term(label: String, value: String, struck: String? = null, note: String? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
            struck?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted, textDecoration = TextDecoration.LineThrough)
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted) }
    }
}

/** Enviada, decide la otra persona, se ven los datos. */
@Composable
private fun Steps(status: ProposalStatus, incoming: Boolean, firstName: String) {
    if (status == ProposalStatus.RECHAZADA) {
        Text(
            if (incoming) "Rechazaste esta propuesta" else "$firstName no la aceptó",
            style = MaterialTheme.typography.titleSmall,
            color = MiProfeErrorFg
        )
        return
    }
    val done = if (status == ProposalStatus.ACEPTADA) 3 else 1
    val labels = listOf("Enviada", if (incoming) "Tú decides" else "$firstName decide", "Se ven los datos")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, label ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(5.dp).background(
                        when {
                            i < done -> MiProfeLime
                            i == done -> MiProfeInk
                            else -> MiProfeBorder
                        },
                        RoundedCornerShape(3.dp)
                    )
                )
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == done) FontWeight.Bold else FontWeight.Medium,
                    color = if (i <= done) MiProfeInk else MiProfeTextMuted
                )
            }
        }
    }
}

/** Antes de aceptar salen apagados; después, solo los que tienen dato. */
@Composable
private fun Contact(person: User?, unlocked: Boolean) {
    val context = LocalContext.current
    val phone = person?.telefonoContacto.orEmpty().trim()
    val email = person?.email.orEmpty().trim()
    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "No hay una app para abrirlo", Toast.LENGTH_SHORT).show() }
    }
    if (unlocked && phone.isEmpty() && email.isEmpty()) {
        Text("Cargando el contacto…", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
        return
    }
    val whatsApp = whatsAppNumber(phone)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val each = Modifier.weight(1f).fillMaxHeight()
            if (!unlocked || phone.isNotEmpty()) {
                ContactButton("Llamar", Icons.Default.Call, unlocked, each) {
                    open(Intent(Intent.ACTION_DIAL, "tel:$phone".toUri()))
                }
            }
            if (!unlocked || whatsApp != null) {
                ContactButton("WhatsApp", Icons.AutoMirrored.Filled.Chat, unlocked, each) {
                    open(Intent(Intent.ACTION_VIEW, "https://wa.me/$whatsApp".toUri()))
                }
            }
            if (!unlocked || email.isNotEmpty()) {
                ContactButton("Correo", Icons.Default.Email, unlocked, each) {
                    open(Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri()))
                }
            }
        }
        Text(
            if (unlocked) listOf(phone, email).filter { it.isNotEmpty() }.joinToString(" · ")
            else "Se activan cuando la propuesta se acepte",
            style = MaterialTheme.typography.bodySmall,
            color = MiProfeTextMuted
        )
    }
}

/** Un celular colombiano o un número con indicativo; si no, no hay WhatsApp. */
private fun whatsAppNumber(phone: String): String? {
    val digits = phone.filter(Char::isDigit)
    return when {
        digits.length == 10 && digits.startsWith("3") -> "57$digits"
        digits.length == 12 && digits.startsWith("573") -> digits
        phone.startsWith("+") && digits.length >= 11 -> digits
        else -> null
    }
}

@Composable
private fun ContactButton(text: String, icon: ImageVector, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MiProfeInk),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** La hoja para aceptar y, cuando el servidor confirma, la celebración. */
@Composable
internal fun ProposalFlows(state: MiProfeUiState, viewer: User, inbox: ProposalInbox) {
    val isCoach = viewer.rol == UserRole.COACH
    inbox.accepting?.let { proposal ->
        val other = state.users.firstOrNull { it.id == proposal.emisorId }
        val firstName = proposal.emisorNombre.substringBefore(' ')
        MiProfeSheet(onDismissRequest = inbox::cancelAccept) { close ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeadCircle(publicAvatar(other), 72.dp)
                Text(
                    "¿Entrenas ${if (isCoach) "a" else "con"} $firstName?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    "Al aceptar, los dos podrán ver el celular y el correo del otro.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    listOf(proposal.horarioPropuesto, "${formatCopShort(proposal.ofertaTarifaCop)} por sesión")
                        .filter { it.isNotBlank() }.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted,
                    textAlign = TextAlign.Center
                )
                if (inbox.failed) {
                    Text(
                        "No se pudo aceptar. La propuesta sigue pendiente: revisa tu conexión e inténtalo de nuevo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeErrorFg,
                        textAlign = TextAlign.Center
                    )
                }
                MiProfePrimaryButton(
                    text = "Aceptar y ver sus datos",
                    loading = inbox.saving,
                    onClick = inbox::accept,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { close(inbox::cancelAccept) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Todavía no", color = MiProfeTextMuted)
                }
            }
        }
    }
    inbox.celebrating?.let { proposal ->
        val other = state.users.firstOrNull { it.id == proposal.emisorId }
        val firstName = proposal.emisorNombre.substringBefore(' ')
        Celebration(
            title = "Listo, entrenas ${if (isCoach) "a" else "con"} $firstName",
            subtitle = proposal.horarioPropuesto,
            me = viewer,
            other = other,
            onClose = inbox::closeCelebration
        )
    }
}

@Composable
private fun Celebration(title: String, subtitle: String, me: User, other: User?, onClose: () -> Unit) {
    val reduceMotion = rememberReduceMotion()
    val enter = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(600, easing = EmilEaseOut)) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MiProfeLime, contentColor = MiProfeOnLime, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(56.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth()) {
                    listOf(publicAvatar(me) to -1, publicAvatar(other) to 1).forEach { (avatar, side) ->
                        AvatarFigure(
                            avatar,
                            Stance.FESTEJA,
                            Modifier.weight(1f).height(230.dp).graphicsLayer {
                                translationX = side * (1f - enter.value) * size.width
                                alpha = enter.value
                            }
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MiProfeInk,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().rise(delayMs = 500)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ya puedes escribirle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Contact(other, unlocked = true)
                        MiProfePrimaryButton(text = "Listo", onClick = onClose, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/** Franja con "Deshacer". Al cerrarse, o al salir de la bandeja, el rechazo se guarda. */
@Composable
internal fun RejectStrip(inbox: ProposalInbox, onInbox: Boolean) {
    val activity = LocalContext.current as? Activity
    // Girar el teléfono no cuenta como salir.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) inbox.commitReject()
    }
    LaunchedEffect(onInbox) { if (!onInbox) inbox.commitReject() }
    val proposal = inbox.rejecting ?: return
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(proposal.id) {
        delay(accessibility?.calculateRecommendedTimeoutMillis(5_000, containsText = true, containsControls = true) ?: 5_000)
        inbox.commitReject()
    }
    Snackbar(
        modifier = Modifier.padding(12.dp),
        containerColor = MiProfeInk,
        contentColor = MiProfeOnInk,
        action = {
            TextButton(onClick = inbox::undoReject) { Text("Deshacer", color = MiProfeOnInk, fontWeight = FontWeight.Bold) }
        }
    ) {
        Text("Rechazaste a ${proposal.emisorNombre.substringBefore(' ')}")
    }
}
