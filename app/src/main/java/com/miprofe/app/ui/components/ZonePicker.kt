package com.miprofe.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.GeoLocation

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
