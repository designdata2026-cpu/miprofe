package com.miprofe.app.ui.screens.student

import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.ui.components.rememberReduceMotion
import com.miprofe.app.ui.components.EmilInOut
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.zIndex
import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.CharacterEmptyState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.matching.Suggestions
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.StudentViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

private const val MAX_COMPARED = 3

internal fun LazyListScope.compareTab(
    state: MiProfeUiState,
    studentUser: User,
    profile: StudentProfile,
    viewModel: StudentViewModel,
    coachPairs: List<Pair<User, CoachProfile>>,
    goTo: (StudentTab) -> Unit,
    onContact: (CoachSearchResult) -> Unit
) {
    val modality = if (viewModel.modalityFiltered) viewModel.modalityOverride else profile.modalidadPreferida
    val showDistance = modality != TrainingModality.VIRTUAL && studentUser.ubicacionBase.barrio.isNotBlank()
    // De los coaches, no de la búsqueda: un filtro no saca a nadie de la comparación.
    val compared = viewModel.comparedCoachIds.mapNotNull { id ->
        coachPairs.firstOrNull { it.first.id == id }
            ?.let { (user, coach) -> coachResult(user, coach, studentUser, profile, modality) }
    }

    if (compared.size < 2) {
        item {
            CompareHeading("Compara antes de decidir", "Elige hasta tres. Precio, horario y distancia, en la misma fila.")
        }
        item {
            // Por encima de las filas de abajo: la cara llega volando desde ellas.
            Row(Modifier.fillMaxWidth().zIndex(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(MAX_COMPARED) { i ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val item = compared.getOrNull(i)
                        if (item != null) {
                            ComparedFace(item.user) { viewModel.toggleCompared(item.user.id) }
                        } else {
                            Box(
                                Modifier.size(62.dp).clip(CircleShape).background(MiProfeBorder),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = MiProfeTextMuted)
                            }
                        }
                        Text(
                            item?.user?.nombre?.substringBefore(' ') ?: "Elige otro",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (item != null) MiProfeInk else MiProfeTextMuted,
                            textAlign = TextAlign.Center
                        )
                        item?.let { CoachBadge(it.user) }
                    }
                }
            }
        }
        val suggested = Suggestions.suggest(coachPairs, studentUser, profile, state.health).matches.take(MAX_COMPARED)
        if (suggested.isEmpty()) {
            item {
                CharacterEmptyState(
                    avatar = ownAvatar(studentUser),
                    stance = Stance.MANCUERNA,
                    speech = "Todavía no hay coaches para sugerirte",
                    detail = "Búscalos en Explorar",
                    actionLabel = "Ir a Explorar",
                    onAction = { goTo(StudentTab.EXPLORADOR) }
                )
            }
        } else {
            item {
                Column {
                    Text(
                        "Los que más encajan contigo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MiProfeInk
                    )
                    suggested.forEach { match ->
                        val added = match.user.id in viewModel.comparedCoachIds
                        // La cara de PersonRow: 46 dp, a 8 dp del borde de arriba.
                        val density = LocalDensity.current
                        var face by remember { mutableStateOf(Offset.Zero) }
                        Box(Modifier.onGloballyPositioned {
                            face = it.boundsInWindow().topLeft + with(density) { Offset(23.dp.toPx(), 31.dp.toPx()) }
                        }) {
                            PersonRow(match.user, match.reason, badge = true) {
                                MiProfeSecondaryButton(
                                    text = if (added) "Lista" else "Añadir",
                                    icon = if (added) Icons.Default.Check else null,
                                    selected = added,
                                    height = 40.dp,
                                    onClick = {
                                        if (!added) flight = match.user.id to face
                                        viewModel.toggleCompared(match.user.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            MiProfePrimaryButton(
                text = if (compared.isEmpty()) "Te faltan dos para comparar" else "Te falta uno para comparar",
                enabled = false,
                onClick = {},
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        item {
            val count = if (compared.size == 2) "Dos" else "Tres"
            CompareHeading("$count profes, lado a lado", "Marcamos lo mejor de cada fila")
        }
        item {
            val prices = best(compared.map { -it.tarifaEfectivaCop.toDouble() })
            // Sin definir no compite, y un solo precio no le gana a nadie.
            val packs = compared.map { item -> item.profile.tarifas.paqueteMensualCop?.let { -it.toDouble() } }
            val months = if (packs.filterNotNull().distinct().size > 1) best(packs) else emptySet()
            val days = profile.horariosDisponibles.map { it.dia.uppercase() }.distinct()
            val free = compared.map { item -> matchingDays(item.profile, profile) }
            val schedule = best(free.map { it.size.toDouble().takeIf { n -> n > 0 } })
            val ratings = best(compared.map { it.profile.valoracionPromedio.takeIf { _ -> it.profile.totalResenas > 0 } })
            val experience = compared.map { it.profile.anosExperiencia?.toDouble() }
            val years = if (experience.filterNotNull().distinct().size > 1) best(experience) else emptySet()
            // Sin la zona de todos no se sabe quién queda más cerca.
            val zoned = compared.map { it.user.ubicacionBase.barrio.isNotBlank() }
            val distances = if (showDistance && zoned.all { it }) best(compared.map { -it.distanciaKm }) else emptySet()
            val teaches = compared.indices.filter { profile.objetivo in compared[it].profile.especialidades }.toSet()
            val tags = comparisonTags(
                compared.size,
                listOf(
                    "Mejor precio" to prices,
                    "Enseña ${GymCatalogs.especialidadLabel(profile.objetivo).lowercase()}" to teaches,
                    "Va con tu horario" to schedule,
                    "Mejor valoración" to ratings,
                    "Más años" to years,
                    "Más cerca" to distances
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.zIndex(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    compared.forEachIndexed { i, item ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            ComparedFace(item.user) { viewModel.toggleCompared(item.user.id) }
                            Text(
                                item.user.nombre.substringBefore(' '),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MiProfeInk,
                                textAlign = TextAlign.Center
                            )
                            CoachBadge(item.user)
                            tags[i]?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MiProfeSuccessFg, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }

                CompareRow("Sesión", compared.map { formatCopShort(it.tarifaEfectivaCop) }, prices)
                CompareRow("Mes completo", compared.map { it.profile.tarifas.paqueteMensualCop?.let(::formatCopShort) ?: "Sin definir" }, months)

                if (days.isNotEmpty()) {
                    CompareRow(
                        "Tu horario",
                        free.mapIndexed { i, it ->
                            if (compared[i].profile.disponibilidadHoraria.all { day -> day.franjas.isEmpty() }) "Por definir"
                            else when (it.size) {
                                0 -> "Ninguno"
                                days.size -> if (days.size == 1) dayName(it[0]) else "Todos tus días"
                                1 -> "Solo ${dayName(it[0]).lowercase()}"
                                else -> "${it.size} de ${days.size} días"
                            }
                        },
                        schedule
                    )
                }
                CompareRow("Valoración", compared.map { it.profile.ratingLabel }, ratings)
                CompareRow("Experiencia", compared.map { it.profile.experienceLabel ?: "Sin definir" }, years)
                CompareRow("Especialidad", compared.map { specialtyCell(it.profile) }, teaches)
                if (showDistance) {
                    CompareRow("Distancia", compared.mapIndexed { i, it -> if (zoned[i]) "%.1f km".format(it.distanciaKm) else "Sin zona" }, distances)
                }
                CompareRow(
                    "Título principal",
                    compared.map { it.profile.estudios.firstOrNull()?.titulo?.takeIf(String::isNotBlank) ?: "Sin título cargado" },
                    emptySet()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    compared.forEach { item ->
                        MiProfeSecondaryButton(
                            text = "Contactar",
                            horizontalPadding = 4.dp,
                            onClick = { onContact(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (compared.size < MAX_COMPARED) {
                    TextButton(onClick = { goTo(StudentTab.EXPLORADOR) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Añadir un tercero desde Explorar", color = MiProfeInk)
                    }
                }
            }
        }
    }
}

/** Las columnas que ganan la fila; ninguna si todas empatan. */
private fun best(scores: List<Double?>): Set<Int> {
    val top = scores.filterNotNull().maxOrNull() ?: return emptySet()
    val winners = scores.indices.filter { scores[it] == top }.toSet()
    return if (winners.size == scores.size) emptySet() else winners
}

private fun matchingDays(coach: CoachProfile, profile: StudentProfile): List<String> =
    profile.horariosDisponibles.filter { mine ->
        coach.disponibilidadHoraria.any { it.dia.equals(mine.dia, true) && mine.franja in it.franjas }
    }.map { it.dia.uppercase() }.distinct()

private fun dayName(day: String) = when (day) {
    "LUN" -> "Lunes"
    "MAR" -> "Martes"
    "MIE" -> "Miércoles"
    "JUE" -> "Jueves"
    "VIE" -> "Viernes"
    "SAB" -> "Sábado"
    else -> "Domingo"
}

@Composable
private fun CompareHeading(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MiProfeInk)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)
    }
}

/** En qué gana cada columna: solo lo que gana sola, una cosa por profe y sin repetir. */
private fun comparisonTags(columns: Int, rows: List<Pair<String, Set<Int>>>): List<String?> {
    val tags = MutableList<String?>(columns) { null }
    for ((label, winners) in rows) {
        val only = winners.singleOrNull() ?: continue
        if (tags[only] == null) tags[only] = label
    }
    return tags
}

/** Los fuertes, o las dos primeras especialidades si no marcó, y cuántas quedan por fuera. */
private fun specialtyCell(coach: CoachProfile): String {
    val shown = coach.fuertes.ifEmpty { coach.especialidades.take(2) }
    if (shown.isEmpty()) return "Sin definir"
    val more = (coach.especialidades - shown.toSet()).size
    return (shown.map(GymCatalogs::especialidadLabel) + listOfNotNull("+$more".takeIf { more > 0 })).joinToString("\n")
}

fun compareSelfCheck() {
    val four = CoachProfile(especialidades = listOf("a", "b", "c", "d"))
    check(specialtyCell(four) == "a\nb\n+2")
    check(specialtyCell(four.copy(fuertes = listOf("c"))) == "c\n+3")
    check(specialtyCell(CoachProfile(especialidades = listOf("a"))) == "a")
    check(specialtyCell(CoachProfile()) == "Sin definir")
    val rows = listOf("Precio" to setOf(0, 1), "Horario" to setOf(1), "Años" to setOf(1), "Cerca" to setOf(0))
    check(comparisonTags(3, rows) == listOf("Cerca", "Horario", null))
}

/** A quién se acaba de añadir y desde dónde sale su cara, en la pantalla. */
private var flight: Pair<String, Offset>? = null

@Composable
private fun ComparedFace(user: User, onRemove: () -> Unit) = key(user.id) {
    val reduceMotion = rememberReduceMotion()
    val from = remember { flight?.takeIf { it.first == user.id }?.second.also { if (it != null) flight = null } }
    var travel by remember { mutableStateOf<Offset?>(null) }
    val progress = remember { Animatable(if (from == null) 1f else 0f) }
    LaunchedEffect(travel) {
        if (travel != null) progress.animateTo(1f, tween(if (reduceMotion) 150 else 380, easing = EmilInOut))
    }
    Box(
        Modifier
            .onGloballyPositioned { if (from != null && travel == null) travel = from - it.boundsInWindow().center }
            .graphicsLayer {
                if (reduceMotion) alpha = progress.value
                else {
                    alpha = if (from != null && travel == null) 0f else 1f
                    travel?.let {
                        translationX = it.x * (1f - progress.value)
                        translationY = it.y * (1f - progress.value)
                    }
                }
            }
    ) {
        Box(Modifier.padding(horizontal = 10.dp)) { HeadCircle(publicAvatar(user), 62.dp) }
        Surface(
            onClick = onRemove,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MiProfeBorder),
            modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Quitar a ${user.nombre}",
                tint = MiProfeInk,
                modifier = Modifier.padding(6.dp)
            )
        }
    }
}

/** Una fila compartida: lo mejor va con color y con letra más gruesa. */
@Composable
private fun CompareRow(label: String, values: List<String>, winners: Set<Int>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEachIndexed { i, value ->
                val wins = i in winners
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (wins) MiProfeSuccessBg else MaterialTheme.colorScheme.background, RoundedCornerShape(9.dp))
                        .padding(horizontal = 2.dp, vertical = 6.dp)
                        .semantics { if (wins) stateDescription = "Lo mejor de la fila" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        value,
                        // Una especialidad larga no cabe en la columna: se parte con guion y no a mitad de sílaba.
                        style = MaterialTheme.typography.bodyMedium.copy(hyphens = Hyphens.Auto, localeList = LocaleList("es")),
                        fontWeight = if (wins) FontWeight.Bold else FontWeight.Medium,
                        color = if (wins) MiProfeSuccessFg else MiProfeInk,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
