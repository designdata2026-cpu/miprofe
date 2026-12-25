package com.miprofe.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.BodyMeasures
import com.miprofe.app.domain.catalog.Medida
import com.miprofe.app.domain.catalog.Medidas
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** "Otras medidas": el personaje señala dónde va la cinta y cada una muestra su avance. */
@Composable
fun BodyMeasuresSection(
    user: User,
    objetivo: String,
    saved: Medidas,
    typed: Map<Medida, String>,
    onType: (Medida, String) -> Unit
) {
    var selected by remember { mutableStateOf<Medida?>(null) }
    Row {
        FieldTitle("Otras medidas")
        Spacer(Modifier.weight(1f))
        Text("Opcional", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
    }
    Box(Modifier.fillMaxWidth()) {
        DynamicGymAvatar(
            pesoKg = user.pesoKg,
            estaturaCm = user.estaturaCm,
            edad = user.edad,
            generoCuerpo = user.generoCuerpo,
            avatar = ownAvatar(user),
            figuraFija = user.figuraFija,
            objetivo = objetivo,
            fotoPerfilUri = "",
            bare = true,
            medir = true,
            cinta = selected,
            stageHeight = 220.dp,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            selected?.tip ?: "Toca una para ver dónde medir.",
            style = MaterialTheme.typography.bodySmall,
            color = MiProfeInk,
            modifier = Modifier.widthIn(max = 100.dp)
        )
    }
    Medida.entries.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { medida ->
                val cm = typed[medida]?.takeIf { it.isNotBlank() }?.toIntOrNull() ?: BodyMeasures.ultima(saved[medida])
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, if (medida == selected) MiProfeInk else MiProfeBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(selected = medida == selected, role = Role.RadioButton) { selected = medida }
                ) {
                    FlowRowSpread(medida.label, cm?.let { "$it cm" } ?: "Añadir")
                }
            }
        }
    }
    selected?.let { medida ->
        val value = typed[medida].orEmpty()
        val wrong = value.isNotBlank() && value.toIntOrNull() !in BodyMeasures.RANGO
        OutlinedTextField(
            value = value,
            onValueChange = { onType(medida, it.filter(Char::isDigit).take(3)) },
            label = { Text("${medida.label} hoy (cm)") },
            isError = wrong,
            supportingText = if (wrong) {
                { Text("Entre ${BodyMeasures.RANGO.first} y ${BodyMeasures.RANGO.last} cm") }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        saved[medida]?.takeIf { it.isNotEmpty() }?.let { MonthlyChart(medida, BodyMeasures.porMes(it)) }
    }
    Text(
        "Solo las ves tú. Tu personaje no cambia con ellas.",
        style = MaterialTheme.typography.bodySmall,
        color = MiProfeTextMuted
    )
}

/** Nombre a la izquierda y valor a la derecha; con letra grande el valor baja. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowSpread(name: String, value: String) {
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(name, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)
    }
}

/** Un solo color: muestra el avance sin decir si está bien o mal. */
@Composable
private fun MonthlyChart(medida: Medida, months: List<Pair<String, Int>>) {
    val names = months.map { (month, _) ->
        Month.of(month.takeLast(2).toInt()).getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("es"))
    }
    val spoken = months.indices.joinToString { "${names[it]} ${months[it].second} centímetros" }
    val color = MiProfeInk
    Text("${medida.label}, cada mes", style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
    Column(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Canvas(Modifier.fillMaxWidth().height(58.dp)) {
            val low = months.minOf { it.second }
            val span = (months.maxOf { it.second } - low).coerceAtLeast(1)
            val pad = 6.dp.toPx()
            val step = size.width / months.size
            val points = months.mapIndexed { i, (_, cm) ->
                val up = if (months.all { it.second == low }) .5f else (cm - low) / span.toFloat()
                Offset(step * (i + .5f), size.height - pad - up * (size.height - pad * 2))
            }
            points.zipWithNext { a, b -> drawLine(color, a, b, 2.dp.toPx()) }
            points.forEach { drawCircle(color, 4.dp.toPx(), it) }
        }
        Row(Modifier.fillMaxWidth()) {
            months.forEachIndexed { i, (_, cm) ->
                Text(
                    "$cm\n${names[i]}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiProfeTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** El permiso se pide antes de guardar la primera medida. */
@Composable
fun MeasuresConsentDialog(onAccept: () -> Unit, onDecline: () -> Unit) {
    MiProfeDialog(onDismissRequest = onDecline) { close ->
        // Con letra grande el texto se desliza y los botones quedan a la vista.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text("Tus medidas, si quieres", style = MaterialTheme.typography.titleLarge, color = MiProfeInk)
            Spacer(Modifier.height(8.dp))
            Text(
                "Brazo, pecho, cintura, abdomen y pierna. Son datos sensibles y no tienes que darlos: la app funciona " +
                    "igual sin ellos. Los usamos solo para mostrarte cómo cambias con el tiempo, así que guardamos cada " +
                    "medida con su fecha. No cambian tu personaje ni tus sugerencias. En la app solo las ves tú, ni los " +
                    "coaches ni el administrador. Las borras cuando quieras en Mis datos.",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeInk
            )
        }
        Spacer(Modifier.height(16.dp))
        MiProfePrimaryButton(text = "Dar permiso y guardar", modifier = Modifier.fillMaxWidth(), onClick = { close(onAccept) })
        TextButton(onClick = { close(onDecline) }, modifier = Modifier.fillMaxWidth()) {
            Text("Ahora no", color = MiProfeInk)
        }
    }
}
