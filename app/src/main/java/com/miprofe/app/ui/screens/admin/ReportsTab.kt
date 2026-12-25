package com.miprofe.app.ui.screens.admin

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.AdminBoard
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.ReportGroup
import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.screens.openOutside
import com.miprofe.app.ui.screens.student.PersonRow
import com.miprofe.app.ui.screens.whatsAppNumber
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.ui.theme.MiProfeWarnBg
import com.miprofe.app.ui.theme.MiProfeWarnFg
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val GONE = "una cuenta eliminada"

private fun localDay(seconds: Long): LocalDate = Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()).toLocalDate()

/** "12 dic", con el año si no es este. */
private fun shortDate(seconds: Long): String {
    val day = localDay(seconds)
    val pattern = if (day.year == LocalDate.now().year) "d MMM" else "d MMM yyyy"
    return DateTimeFormatter.ofPattern(pattern, Locale("es", "CO")).format(day).replace(".", "")
}

internal fun whenWas(seconds: Long): String = when (localDay(seconds)) {
    LocalDate.now() -> "hoy"
    LocalDate.now().minusDays(1) -> "ayer"
    else -> "el ${shortDate(seconds)}"
}

/** "Laureles, 2 años de experiencia". */
internal fun coachLine(state: MiProfeUiState, coach: User?): String {
    if (coach == null) return "Ya no está en la red"
    val years = state.coachProfiles[coach.id]?.anosExperiencia
    return listOfNotNull(
        coach.ubicacionBase.barrio.takeIf { it.isNotBlank() },
        years?.let { "${AdminBoard.count(it, "año", "años")} de experiencia" }
    ).joinToString(", ")
}

internal fun LazyListScope.reportsTab(
    state: MiProfeUiState,
    viewModel: AdminViewModel,
    adminAvatar: AvatarStyle?,
    cases: List<ReportGroup>,
    issues: List<ReportGroup>,
    showApp: Boolean,
    onShowApp: (Boolean) -> Unit,
    openCase: (String) -> Unit
) {
    item { TabTitle("Reportes") }
    item {
        ChipFlow(
            listOf(false, true),
            { if (it) "La app ${issues.size}" else "Entrenadores ${cases.size}" },
            { it == showApp },
            onClick = onShowApp
        )
    }

    val paused = state.users.filter { user -> user.pausado && cases.none { it.key == user.id } }
    if (if (showApp) issues.isEmpty() else cases.isEmpty()) {
        item {
            if (state.reportsLoading) CardSkeletons()
            else CharacterEmptyState(avatar = adminAvatar, stance = Stance.FESTEJA, speech = "Todo en orden, no hay nada por revisar")
        }
    }

    if (showApp) {
        itemsIndexed(issues, key = { _, it -> it.key }) { index, issue ->
            Box(Modifier.enterOnce("reportes:app", index)) { IssueCard(issue, viewModel) }
        }
    } else {
        cases.firstOrNull()?.let { case ->
            item(key = case.key) { Box(Modifier.enterOnce("reportes:coach", 0)) { TopCase(state, case, openCase) } }
        }
        itemsIndexed(cases.drop(1), key = { _, it -> it.key }) { index, case ->
            val coach = state.users.firstOrNull { it.id == case.key }
            val line = if (coach?.pausado == true) "En pausa mientras revisas" else Reports.label(case.first.motivo)
            Box(Modifier.enterOnce("reportes:coach", index + 1)) {
                CaseRow(coach, line, AdminBoard.count(case.reports.size, "reporte", "reportes")) { openCase(case.key) }
            }
        }
        itemsIndexed(paused, key = { _, it -> "pause:${it.id}" }) { index, coach ->
            Box(Modifier.enterOnce("reportes:coach", cases.size + index)) {
                CaseRow(coach, "En pausa mientras revisas", null) { openCase(coach.id) }
            }
        }
        if (cases.isNotEmpty()) item {
            Text(
                "Van primero los que reportan más personas. La app no sanciona sola: decides tú.",
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted
            )
        }
    }

    val done = AdminBoard.resolved(state.reports, if (showApp) "app" else "coach") { localDay(it).toEpochDay() }
    item { BlockTitle("Resueltos") }
    if (done.isEmpty()) {
        item { Text("Aquí queda lo que ya cerraste, con la fecha.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted) }
    } else {
        items(done, key = { "done:${it.key}" }) { group ->
            val title = if (showApp) group.title else state.users.firstOrNull { it.id == group.first.coachId }?.nombre ?: "Cuenta eliminada"
            val date = group.first.resueltoEn?.let { "resuelto ${whenWas(it)}" } ?: "resuelto"
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                Text(
                    "${AdminBoard.count(group.reports.size, "reporte", "reportes")}, $date",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MiProfeCard).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun TopCase(state: MiProfeUiState, case: ReportGroup, openCase: (String) -> Unit) {
    val coach = state.users.firstOrNull { it.id == case.key }
    Card {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeadCircle(publicAvatar(coach), 58.dp)
            Column(Modifier.weight(1f)) {
                Text(coach?.nombre ?: "Cuenta eliminada", style = MaterialTheme.typography.titleMedium, color = MiProfeInk)
                Text(coachLine(state, coach), style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(case.reports.size.toString(), style = MaterialTheme.typography.displaySmall, color = MiProfeInk)
                Text(if (case.reports.size == 1) "reporte" else "reportes", style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
            }
        }
        if (coach?.pausado == true) {
            Text("En pausa mientras revisas", style = MaterialTheme.typography.labelLarge, color = MiProfeInk)
        }
        val reasons = case.reports.groupingBy { it.motivo }.eachCount().entries.sortedByDescending { it.value }
        reasons.forEach { CountBar(Reports.label(it.key), it.value, reasons.first().value) }
        Text(AdminBoard.caseSentence(case), style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
        MiProfePrimaryButton(text = "Revisar el caso", modifier = Modifier.fillMaxWidth(), onClick = { openCase(case.key) })
    }
}

@Composable
private fun CaseRow(coach: User?, line: String, amount: String?, onClick: () -> Unit) {
    val shown = coach ?: User(nombre = "Cuenta eliminada")
    PersonRow(shown, line, onClick = onClick) {
        amount?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MiProfeInk) }
    }
}

@Composable
private fun IssueCard(issue: ReportGroup, viewModel: AdminViewModel) {
    val versions = issue.versions
    val where = listOfNotNull(
        issue.first.pantalla.takeIf { it.isNotBlank() },
        versions.takeIf { it.isNotEmpty() }?.let {
            (if (it.size == 1) "versión " else "versiones ") + it.joinToString(", ")
        }
    ).joinToString(", ").replaceFirstChar { it.uppercase() }
    Card {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BugCircle()
            Column(Modifier.weight(1f)) {
                Text(issue.title, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                if (where.isNotEmpty()) Text(where, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                Text(
                    "Le pasó a ${AdminBoard.count(issue.people, "persona", "personas")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeInk
                )
            }
        }
        MetaTagPill(
            text = if (issue.inRepair) "En arreglo" else "Nuevo",
            containerColor = if (issue.inRepair) MiProfeRaised else MiProfeWarnBg,
            contentColor = if (issue.inRepair) MiProfeInk else MiProfeWarnFg
        )
        issue.lastText?.let { Text("\"$it\"", style = MaterialTheme.typography.bodyMedium, color = MiProfeInk) }
        if (!issue.inRepair) {
            MiProfePrimaryButton(
                text = "Ya lo estoy arreglando",
                modifier = Modifier.fillMaxWidth(),
                onClick = { viewModel.setReportState(issue.ids, "en_arreglo") }
            )
        }
        MiProfeSecondaryButton(
            text = "Resuelto",
            modifier = Modifier.fillMaxWidth(),
            onClick = { viewModel.setReportState(issue.ids, "resuelto") }
        )
    }
}

/** El caso de un entrenador. Nunca dice quién reportó. */
@Composable
internal fun CaseSheet(
    state: MiProfeUiState,
    coachId: String,
    case: ReportGroup?,
    viewModel: AdminViewModel,
    onDismiss: () -> Unit
) {
    val coach = state.users.firstOrNull { it.id == coachId }
    val first = coach?.nombre?.trim()?.substringBefore(' ')
    var confirming by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    EditSheet(title = "", dirty = false, onDismiss = onDismiss) { close ->
        if (confirming && coach != null) {
            Text("¿Pausar a $first?", style = MaterialTheme.typography.titleLarge, color = MiProfeInk, modifier = Modifier.semantics { heading() })
            Text(
                PAUSE_EFFECT,
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeInk
            )
            MiProfePrimaryButton(
                text = "Pausar a $first",
                icon = Icons.Default.Pause,
                height = 50.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    viewModel.setPaused(coach.id, true)
                    confirming = false
                }
            )
            TextButton(onClick = { confirming = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Todavía no", color = MiProfeInk)
            }
            return@EditSheet
        }

        PersonRow(
            coach ?: User(nombre = "Cuenta eliminada"),
            case?.let {
                val n = it.reports.size
                if (n == 1) "Un reporte sin resolver" else "${AdminBoard.word(n).replaceFirstChar { c -> c.uppercase() }} reportes sin resolver"
            } ?: "Sin reportes pendientes"
        )
        if (coach?.pausado == true) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MiProfeWarnBg).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "En pausa mientras revisas",
                    style = MaterialTheme.typography.titleSmall,
                    color = MiProfeWarnFg,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                )
                TextButton(onClick = { viewModel.setPaused(coach.id, false) }) { Text("Quitar pausa", color = MiProfeWarnFg) }
            }
        }
        case?.reports?.asReversed()?.forEach { report ->
            val zone = GymCatalogs.zoneById(report.zonaId)?.nombre
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                Text(Reports.label(report.motivo), style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                Text(
                    "${shortDate(report.creadoEn)}, alguien" + zone?.let { " de $it" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
                if (report.detalle.isNotBlank()) {
                    Text("\"${report.detalle}\"", style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
                }
            }
        }
        if (coach != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MiProfeTextMuted, modifier = Modifier.size(16.dp))
                Text("$first no ve quién hizo el reporte.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
            }
            if (!coach.pausado) {
                MiProfePrimaryButton(
                    text = "Pausar mientras reviso",
                    icon = Icons.Default.Pause,
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { confirming = true }
                )
            }
            val whatsApp = whatsAppNumber(coach.telefonoContacto.trim())
            val email = coach.email.trim()
            MiProfeSecondaryButton(
                text = "Escribirle",
                enabled = whatsApp != null || email.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    openOutside(
                        context,
                        if (whatsApp != null) Intent(Intent.ACTION_VIEW, "https://wa.me/$whatsApp".toUri())
                        else Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri())
                    )
                }
            )
        }
        if (case != null) {
            MiProfeSecondaryButton(
                text = "Marcar resuelto",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    close {
                        viewModel.setReportState(case.ids, "resuelto")
                        onDismiss()
                    }
                }
            )
        }
    }
}
