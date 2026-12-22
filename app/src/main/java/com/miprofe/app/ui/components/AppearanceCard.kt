package com.miprofe.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.theme.ThemeMode
import com.miprofe.app.ui.theme.themeMode

@Composable
fun AppearanceCard() {
    val context = LocalContext.current
    SectionCard(title = "Apariencia", subtitle = "Sistema sigue el tema del teléfono", showHeaderDivider = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = context.themeMode == mode,
                    onClick = { context.themeMode = mode },
                    label = { Text(mode.label) }
                )
            }
        }
    }
}
