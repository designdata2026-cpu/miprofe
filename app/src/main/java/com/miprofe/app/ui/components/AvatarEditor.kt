package com.miprofe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

private class Option<T>(val key: T, val label: String, val swatch: Color? = null)

/** Opciones del personaje. Nada de aquí depende del peso ni de la estatura. */
@Composable
fun AvatarEditor(
    style: AvatarStyle,
    figuraFija: Boolean,
    onStyle: (AvatarStyle) -> Unit,
    onFiguraFija: (Boolean) -> Unit
) {
    SectionCard(title = "Tu personaje", subtitle = "Todo es opcional") {
        Choices(
            "Figura",
            listOf(Option("masculino", "Hombre"), Option("femenino", "Mujer"), Option("neutro", "Neutro")),
            style.figura
        ) { onStyle(style.copy(figura = it)) }
        Choices("Complexión", listOf(Option(false, "Estándar"), Option(true, "Atlético")), style.atletico) {
            onStyle(style.copy(atletico = it))
        }
        Choices("Piel", SkinTones.map { Option(it.key, it.label, it.base) }, style.piel) { onStyle(style.copy(piel = it)) }
        Choices(
            "Pelo",
            listOf(Option("rapado", "Rapado"), Option("corto", "Corto"), Option("recogido", "Recogido"), Option("largo", "Largo")),
            style.pelo
        ) { onStyle(style.copy(pelo = it)) }
        Choices("Color de pelo", HairColors.map { Option(it.key, it.label, it.color) }, style.colorPelo) {
            onStyle(style.copy(colorPelo = it))
        }
        Choices("Ropa", ShirtColors.map { Option(it.key, it.label, it.base) }, style.ropa) { onStyle(style.copy(ropa = it)) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = figuraFija, onValueChange = onFiguraFija, role = Role.Switch),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Figura fija", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
                Text(
                    "El dibujo no cambia con tu peso ni tu estatura. Esta preferencia solo la ves tú.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
            Switch(
                checked = figuraFija,
                onCheckedChange = null,
                // Apagado, los colores por defecto casi no se ven en tema oscuro.
                colors = SwitchDefaults.colors(uncheckedThumbColor = MiProfeTextMuted, uncheckedBorderColor = MiProfeTextMuted)
            )
        }
    }
}

@Composable
private fun <T> Choices(title: String, options: List<Option<T>>, selected: T, onPick: (T) -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                val isSelected = option.key == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onPick(option.key) },
                    leadingIcon = option.swatch?.let { color ->
                        { Box(Modifier.size(14.dp).background(color, CircleShape).border(1.dp, MiProfeBorder, CircleShape)) }
                    },
                    label = { Text(option.label) },
                    modifier = Modifier.semantics {
                        contentDescription = "$title ${option.label}"
                        stateDescription = if (isSelected) "Seleccionado" else "No seleccionado"
                    }
                )
            }
        }
    }
}
