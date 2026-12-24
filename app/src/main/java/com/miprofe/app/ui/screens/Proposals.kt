package com.miprofe.app.ui.screens

import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.rememberReduceMotion
import com.miprofe.app.ui.components.enterOnce
import com.miprofe.app.ui.components.CardSkeletons
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.data.repository.ProposalResult
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.matching.Schedule
import com.miprofe.app.domain.matching.ScheduleFit
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.ProposalInbox
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.hypot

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
    val accepted = proposals.filter { it.activa }
    val shown = when (inbox.filter) {
        0 -> pending
        1 -> accepted
        else -> proposals
    }

    item {
        val incoming = pending.filter { it.awaits(viewer.id) }
        Text(
            when {
                incoming.size == 1 && viewer.rol == UserRole.COACH -> {
                    val name = incoming[0].otherName(viewer.id).substringBefore(' ')
                    if (incoming[0].emisorId == viewer.id) "$name te propone un cambio" else "$name quiere entrenar contigo"
                }
                incoming.size == 1 -> "Una propuesta por responder"
                incoming.size > 1 -> "${incoming.size} propuestas por responder"
                pending.size == 1 -> "${pending[0].otherName(viewer.id).substringBefore(' ')} tiene tu propuesta"
                viewer.rol == UserRole.COACH -> "Propuestas"
                else -> "Bandeja"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MiProfeInk
        )
    }
    if (proposals.isEmpty() && state.proposalsLoading) {
        item { CardSkeletons() }
        return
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
    itemsIndexed(shown, key = { _, proposal -> proposal.id }) { index, proposal ->
        // La que se rechaza ya salió de lado: se va sin fundido y las demás suben.
        Box(Modifier.animateItem(fadeOutSpec = null, placementSpec = tween(260, easing = EmilEaseOut)).enterOnce("bandeja:${viewer.id}", index)) {
            ProposalCard(state, viewer, proposal, inbox)
        }
    }
    if (inbox.filter != 1 && pending.any { !it.awaits(viewer.id) }) {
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
    val otherId = proposal.otherId(viewer.id)
    val otherName = proposal.otherName(viewer.id)
    // Los términos a la vista son de quien los cambió de último o, si nadie, de quien envió.
    val ownTerms = (proposal.contraofertaron.lastOrNull() ?: proposal.emisorId) == viewer.id
    val firstName = otherName.substringBefore(' ')
    val other = state.users.firstOrNull { it.id == otherId }
    val isCoach = viewer.rol == UserRole.COACH
    val coach = state.coachProfiles[if (isCoach) viewer.id else otherId]
    val student = state.studentProfiles[if (isCoach) otherId else viewer.id]

    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val leaving = remember { Animatable(0f) }

    Surface(
        modifier = Modifier.fillMaxWidth().graphicsLayer {
            if (!reduceMotion) translationX = leaving.value * size.width * 1.1f
            alpha = 1f - leaving.value
        },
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

            Steps(proposal, viewer.id, firstName)

            // Precio: contra el tope del alumno o la tarifa del coach. Sin dato, sin comentario.
            var usual: Int? = null
            var rate: Int? = null
            if (coach != null) {
                val modality = proposalModality(state, proposal, coach, student)
                usual = MatchingEngine.effectiveRateCop(coach.copy(descuentoActivo = ActiveDiscount()), modality)
                rate = MatchingEngine.effectiveRateCop(coach, modality)
            }
            val offer = proposal.ofertaTarifaCop
            val oldPrice = proposal.precioAnterior?.takeIf { it != offer }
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
                    isCoach && !ownTerms -> "Te ofrece"
                    isCoach -> "Le ofreciste"
                    !ownTerms -> "Precio"
                    else -> "Ofreciste"
                },
                value = formatCopShort(offer),
                struck = oldPrice?.let { formatCopShort(it) }
                    ?: usual?.takeIf { offer < it }?.let { formatCopShort(it) },
                note = listOfNotNull(oldPrice?.let { "Antes ${formatCopShort(it)}" }, priceNote)
                    .joinToString(". ").takeIf { it.isNotEmpty() }
            )
            if (proposal.horarioPropuesto.isNotBlank()) {
                val marked = if (isCoach) {
                    coach?.disponibilidadHoraria.orEmpty().flatMap { d -> d.franjas.map { d.dia to it } }.toSet()
                } else {
                    student?.horariosDisponibles.orEmpty().map { it.dia to it.franja }.toSet()
                }
                val oldSchedule = proposal.horarioAnterior?.takeIf { it != proposal.horarioPropuesto }
                Term(
                    "Horario",
                    Schedule.show(proposal.horarioPropuesto),
                    note = listOfNotNull(oldSchedule?.let { "Antes ${Schedule.show(it)}" }, ScheduleFit.note(proposal.horarioPropuesto, marked))
                        // "p. m." y el texto libre pueden traer ya su punto.
                        .joinToString(". ").replace("..", ".").takeIf { it.isNotEmpty() }
                )
            }
            if (proposal.descuentoOfrecido.isNotBlank()) {
                Surface(color = MiProfeSuccessBg, contentColor = MiProfeSuccessFg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        // Con el precio cambiado, el descuento es el de la propuesta inicial. Tras dos
                        // contraofertas solo queda el valor anterior, así que se trata igual.
                        if (oldPrice != null || proposal.contraofertaron.size > 1) {
                            "En la propuesta inicial: ${proposal.descuentoOfrecido}"
                        } else "Incluye: ${proposal.descuentoOfrecido}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (proposal.awaits(viewer.id)) {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiProfePrimaryButton(text = "Aceptar", onClick = { inbox.askAccept(proposal) }, modifier = Modifier.weight(1f))
                        MiProfeSecondaryButton(
                            text = "Rechazar",
                            onClick = {
                                if (!leaving.isRunning) scope.launch {
                                    leaving.animateTo(1f, tween(if (reduceMotion) 150 else 200, easing = EmilEaseOut))
                                    inbox.reject(proposal)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (viewer.id !in proposal.contraofertaron) {
                        TextButton(onClick = { inbox.askCounter(proposal) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Proponer otro precio u horario",
                                color = MiProfeInk,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            if (proposal.estado != ProposalStatus.RECHAZADA && !proposal.terminada) {
                Contact(other, unlocked = proposal.activa)
            }
            if (proposal.activa) {
                TextButton(onClick = { inbox.askEnd(proposal) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Ya no entrenamos", color = MiProfeTextMuted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

internal fun sentOn(seconds: Long): String? {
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

/** Enviada, decide la otra persona, se ven los datos. Con contraoferta: quién propuso, quién cambió y a quién le toca. */
@Composable
private fun Steps(proposal: ConnectionProposal, me: String, firstName: String) {
    val status = proposal.estado
    val myTurn = proposal.decideId == me
    if (proposal.terminada) {
        val who = if (proposal.terminadaPor == me) "Terminaste este entrenamiento" else "$firstName terminó el entrenamiento"
        Text(
            listOfNotNull(who, proposal.terminadaEn?.let { sentOn(it) }).joinToString(" "),
            style = MaterialTheme.typography.titleSmall,
            color = MiProfeInk
        )
        return
    }
    if (status == ProposalStatus.RECHAZADA) {
        Text(
            if (myTurn) "Rechazaste esta propuesta" else "$firstName no la aceptó",
            style = MaterialTheme.typography.titleSmall,
            color = MiProfeErrorFg
        )
        return
    }
    val changer = proposal.contraofertaron.lastOrNull()
    val accepted = status == ProposalStatus.ACEPTADA
    val done = when {
        accepted -> 3
        changer == null -> 1
        else -> 2
    }
    val turn = if (myTurn) "Tú decides" else "$firstName decide"
    val labels = if (changer == null) {
        listOf("Enviada", turn, "Se ven los datos")
    } else {
        listOf(
            if (proposal.emisorId == me) "Propusiste" else "$firstName propuso",
            if (changer == me) "Cambiaste" else "$firstName cambió",
            if (accepted) "Se ven los datos" else turn
        )
    }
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
    fun open(intent: Intent) = openOutside(context, intent)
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

internal fun openOutside(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No hay una app para abrirlo", Toast.LENGTH_SHORT).show() }
}

/** La modalidad no viaja en la propuesta: sale de la solicitud, de lo que prefiere el alumno o del coach. */
internal fun proposalModality(
    state: MiProfeUiState,
    proposal: ConnectionProposal,
    coach: CoachProfile?,
    student: StudentProfile?
): TrainingModality =
    state.openRequests.firstOrNull { it.id == proposal.solicitudOrigenId }?.modalidad
        ?: student?.modalidadPreferida?.takeIf { coach == null || it in coach.modalidades }
        ?: coach?.modalidades?.firstOrNull()
        ?: TrainingModality.PRESENCIAL

/** Un celular colombiano o un número con indicativo; si no, no hay WhatsApp. */
internal fun whatsAppNumber(phone: String): String? {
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

/** Las hojas para aceptar o contraofertar y, cuando el servidor confirma, la celebración. */
@Composable
internal fun ProposalFlows(state: MiProfeUiState, viewer: User, inbox: ProposalInbox) {
    val isCoach = viewer.rol == UserRole.COACH
    // Desde dónde crece el círculo de la celebración, en coordenadas de pantalla.
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    inbox.accepting?.let { proposal ->
        val other = state.users.firstOrNull { it.id == proposal.otherId(viewer.id) }
        val firstName = proposal.otherName(viewer.id).substringBefore(' ')
        var button by remember { mutableStateOf<LayoutCoordinates?>(null) }
        MiProfeSheet(onDismissRequest = inbox::cancelAccept) { close ->
            SheetColumn {
                HeadCircle(publicAvatar(other), 72.dp)
                SheetTitle("¿Entrenas ${if (isCoach) "a" else "con"} $firstName?")
                Text(
                    "Al aceptar, los dos podrán ver el celular y el correo del otro.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    listOf(Schedule.show(proposal.horarioPropuesto), "${formatCopShort(proposal.ofertaTarifaCop)} por sesión")
                        .filter { it.isNotBlank() }.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted,
                    textAlign = TextAlign.Center
                )
                val changed = inbox.problem == ProposalResult.CAMBIO
                inbox.problem?.let {
                    SheetError(
                        if (changed) "La propuesta cambió mientras la mirabas. Revisa los datos nuevos antes de responder."
                        else "No se pudo aceptar. La propuesta sigue pendiente: revisa tu conexión e inténtalo de nuevo."
                    )
                }
                if (!changed) {
                    MiProfePrimaryButton(
                        text = if (inbox.saved) "Listo" else "Aceptar y ver sus datos",
                        icon = if (inbox.saved) Icons.Default.Check else null,
                        loading = inbox.saving,
                        onClick = {
                            button?.takeIf { it.isAttached }?.let {
                                origin = it.positionOnScreen() + Offset(it.size.width / 2f, it.size.height / 2f)
                            }
                            inbox.accept()
                        },
                        modifier = Modifier.fillMaxWidth().onGloballyPositioned { button = it }
                    )
                }
                TextButton(onClick = { close(inbox::cancelAccept) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (changed) "Ver la propuesta" else "Todavía no", color = MiProfeTextMuted)
                }
            }
        }
    }
    inbox.countering?.let { CounterSheet(state, viewer, it, inbox) }
    inbox.ending?.let { proposal ->
        val firstName = proposal.otherName(viewer.id).substringBefore(' ')
        MiProfeDialog(onDismissRequest = inbox::cancelEnd) { close ->
            LaunchedEffect(inbox.ended) { if (inbox.ended) close(inbox::cancelEnd) }
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "¿Ya no entrenas ${if (isCoach) "a" else "con"} $firstName?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
                Text(
                    "Se quita la próxima sesión y los dos dejan de ver el celular y el correo del otro.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeInk
                )
                if (inbox.problem != null) SheetError("No se pudo terminar: revisa tu conexión e inténtalo de nuevo.")
                MiProfePrimaryButton(
                    text = "Sí, ya no entrenamos",
                    loading = inbox.saving,
                    onClick = inbox::end,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { close(inbox::cancelEnd) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar", color = MiProfeTextMuted)
                }
            }
        }
    }
    inbox.celebrating?.let { proposal ->
        val other = state.users.firstOrNull { it.id == proposal.otherId(viewer.id) }
        val firstName = proposal.otherName(viewer.id).substringBefore(' ')
        Celebration(
            title = "Listo, entrenas ${if (isCoach) "a" else "con"} $firstName",
            subtitle = Schedule.show(proposal.horarioPropuesto),
            me = viewer,
            other = other,
            origin = origin,
            onClose = inbox::closeCelebration
        )
    }
}

/** Otro precio u horario: muestra lo que había y pide cambiar al menos una de las dos cosas. */
@Composable
private fun CounterSheet(state: MiProfeUiState, viewer: User, proposal: ConnectionProposal, inbox: ProposalInbox) {
    val otherId = proposal.otherId(viewer.id)
    val other = state.users.firstOrNull { it.id == otherId }
    val firstName = proposal.otherName(viewer.id).substringBefore(' ')
    var price by rememberSaveable(proposal.id) { mutableStateOf(proposal.ofertaTarifaCop.toString()) }
    // null mientras no se toque: el horario que había viaja igual, aunque sea texto libre.
    var touched by rememberSaveable(proposal.id) { mutableStateOf(false) }
    var changedBlocks by rememberSaveable(proposal.id, stateSaver = BlocksSaver) { mutableStateOf(scheduleBlocks(proposal.horarioPropuesto)) }
    val edited = changedBlocks.takeIf { touched }
    var attempts by rememberSaveable(proposal.id) { mutableIntStateOf(0) }
    val amount = price.toIntOrNull() ?: 0
    val written = edited?.write()
    val sameHours = written == null || Schedule.parse(written)?.toSet() == Schedule.parse(proposal.horarioPropuesto)?.toSet()
    val schedule = if (sameHours) proposal.horarioPropuesto else written.orEmpty()
    val incomplete = edited?.complete() == false
    val unchanged = amount == proposal.ofertaTarifaCop && sameHours
    val before = listOf(formatCopShort(proposal.ofertaTarifaCop), Schedule.show(proposal.horarioPropuesto))
        .filter { it.isNotBlank() }.joinToString(", ")

    MiProfeSheet(onDismissRequest = inbox::cancelCounter) { close ->
        LaunchedEffect(inbox.countered) { if (inbox.countered) close(inbox::cancelCounter) }
        SheetColumn {
            HeadCircle(publicAvatar(other), 56.dp)
            SheetTitle("Proponle algo distinto")
            Text(
                "$firstName propuso $before",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeTextMuted,
                textAlign = TextAlign.Center
            )
            PriceStepper(
                value = price,
                onChange = { price = it },
                error = "Escribe un precio mayor a cero".takeIf { attempts > 0 && amount <= 0 },
                attempt = attempts
            )
            ScheduleEditor(
                blocks = edited ?: scheduleBlocks(proposal.horarioPropuesto),
                onChange = {
                    changedBlocks = it
                    touched = true
                },
                error = "Elige al menos un día".takeIf { attempts > 0 && incomplete }
            )
            Text(
                "Puedes proponer un cambio una sola vez. " +
                    if (otherId in proposal.contraofertaron) "$firstName ya solo puede aceptar o rechazar."
                    else "$firstName puede aceptar, rechazar o responderte con otro.",
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted,
                textAlign = TextAlign.Center
            )
            val changed = inbox.problem == ProposalResult.CAMBIO
            when {
                changed -> SheetError("La propuesta cambió mientras la mirabas. Revisa los datos nuevos.")
                inbox.problem != null -> SheetError("No se pudo enviar tu cambio: revisa tu conexión e inténtalo de nuevo.")
                attempts > 0 && unchanged -> SheetError("Cambia el precio o el horario")
            }
            if (!changed) {
                MiProfePrimaryButton(
                    text = "Enviar a $firstName",
                    loading = inbox.saving,
                    onClick = {
                        if (amount > 0 && !incomplete && schedule.isNotBlank() && !unchanged) inbox.counter(amount, schedule)
                        else attempts++
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            TextButton(onClick = { close(inbox::cancelCounter) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (changed) "Ver la propuesta" else "Cancelar", color = MiProfeTextMuted)
            }
        }
    }
}

@Composable
private fun SheetColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MiProfeInk,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun SheetError(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MiProfeErrorFg, textAlign = TextAlign.Center)
}

private const val REVEAL_MS = 460
private const val JUMP_MS = 700
private const val JUMP_LAG_MS = 70
private const val CONFETTI = 22
private const val CONFETTI_MS = 2400

/** El círculo lima crece desde el botón, los dos saltan y caen flechas. Sin animaciones, la pose final. */
@Composable
private fun Celebration(title: String, subtitle: String, me: User, other: User?, origin: Offset, onClose: () -> Unit) {
    val reduceMotion = rememberReduceMotion()
    val reveal = remember { Animatable(if (reduceMotion) 1f else 0f) }
    // Milisegundos transcurridos de cada animación.
    val jump = remember { Animatable(0f) }
    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (reduceMotion) return@LaunchedEffect
        reveal.animateTo(1f, tween(REVEAL_MS, easing = EmilEaseOut))
        launch { jump.animateTo((JUMP_MS + JUMP_LAG_MS).toFloat(), tween(JUMP_MS + JUMP_LAG_MS, easing = LinearEasing)) }
        fall.animateTo(CONFETTI_MS.toFloat(), tween(CONFETTI_MS, easing = LinearEasing))
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        FullScreenDialogWindow()
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                // Sobre el lima, los íconos de la barra de estado van oscuros.
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = true
            }
        }
        val lime = MiProfeLime
        var root by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { root = it.positionOnScreen() }
                .drawWithContent {
                    val p = reveal.value
                    if (p >= 1f) {
                        drawRect(lime)
                        drawContent()
                    } else {
                        val center = if (origin == Offset.Unspecified) this.center else origin - root
                        val start = 24.dp.toPx()
                        val radius = start + (hypot(size.width, size.height) - start) * p
                        clipPath(Path().apply { addOval(Rect(center, radius)) }) {
                            drawRect(lime)
                            this@drawWithContent.drawContent()
                        }
                    }
                }
        ) {
            CompositionLocalProvider(LocalContentColor provides MiProfeOnLime) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .systemBarsPadding()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(56.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Row(Modifier.fillMaxWidth()) {
                        listOf(publicAvatar(me) to 0, publicAvatar(other) to JUMP_LAG_MS).forEach { (avatar, lag) ->
                            AvatarFigure(
                                avatar,
                                Stance.FESTEJA,
                                Modifier.weight(1f).height(230.dp).graphicsLayer {
                                    translationY = hop(jump.value - lag).dp.toPx()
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
            if (!reduceMotion) ArrowConfetti { fall.value }
        }
    }
}

/** Dos saltos, de 30 y 14 dp, repartidos en [JUMP_MS]. */
private fun hop(ms: Float): Float {
    val heights = floatArrayOf(0f, -30f, 0f, -14f, 0f)
    val t = (ms / JUMP_MS).coerceIn(0f, 1f) * (heights.size - 1)
    val i = t.toInt().coerceAtMost(heights.size - 2)
    return heights[i] + (heights[i + 1] - heights[i]) * (t - i)
}

@Composable
private fun ArrowConfetti(elapsed: () -> Float) {
    val arrow = remember { PathParser().parsePathString("M8 4l40 46L8 96h26l40-46L34 4z").toPath() }
    val easing = remember { CubicBezierEasing(0.2f, 0.6f, 0.5f, 1f) }
    val colors = listOf(MiProfeOnLime, Color.White, Color(0xFF0066FF))
    Canvas(Modifier.fillMaxSize()) {
        val now = elapsed()
        repeat(CONFETTI) { i ->
            val t = (now - i * 22) / (1300 + i % 5 * 160)
            if (t > 0f && t < 1f) {
                val e = easing.transform(t)
                val x = (i * 37 % 100) / 100f * size.width
                val y = (-30 + e * (450 + i * 13 % 240)).dp.toPx()
                val scale = 15.dp.toPx() / 120f
                withTransform({
                    translate(x, y)
                    rotate(e * (if (i % 2 == 1) 300 else -260), Offset(60f * scale, 50f * scale))
                    scale(scale, scale, Offset.Zero)
                }) { drawPath(arrow, colors[i % colors.size], alpha = 1f - e) }
            }
        }
    }
}

/** Franja con "Deshacer". Al cerrarse, o al salir de la bandeja, el rechazo se guarda. */
@Composable
internal fun RejectStrip(inbox: ProposalInbox, viewerId: String, onInbox: Boolean) {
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
        Text("Rechazaste a ${proposal.otherName(viewerId).substringBefore(' ')}")
    }
}
