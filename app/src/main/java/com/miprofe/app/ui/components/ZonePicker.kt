package com.miprofe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.GeoLocation
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** Zona elegida de la lista: es lo único de la ubicación que ven los demás. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZonePicker(selected: String, onSelected: (GeoLocation) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("Tu zona (la ven los demás)") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            GymCatalogs.zonasValleAburra.forEach { zone ->
                DropdownMenuItem(
                    text = { Text(zone.nombre) },
                    onClick = {
                        expanded = false
                        onSelected(GeoLocation(zone.latitud, zone.longitud, zone.nombre, zone.ciudad))
                    }
                )
            }
        }
    }
}

/** La zona ya elegida, en una fila; "Cambiar" vuelve a la lista. */
@Composable
fun ChosenZone(zone: String, note: String?, onChange: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MiProfeRaised).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(zone, style = MaterialTheme.typography.titleMedium, color = MiProfeInk)
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted) }
        }
        TextButton(onClick = onChange) { Text("Cambiar", color = MiProfeInk) }
    }
}
