package com.miprofe.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.theme.ThemeMode
import com.miprofe.app.ui.theme.themeMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Las dos filas que comparten alumno y coach. */
@Composable
fun AppearanceSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    EditSheet("Apariencia", dirty = false, onDismiss = onDismiss) { close ->
        Text("Sistema sigue el tema del teléfono", style = MaterialTheme.typography.bodySmall)
        // Cambiar el tema con la hoja abierta la deja corrida bajo la barra de navegación: primero se cierra.
        ChipFlow(ThemeMode.entries, { it.label }, { context.themeMode == it }) { close { context.themeMode = it; onDismiss() } }
    }
}

@Composable
fun themeLabel(): String = LocalContext.current.themeMode.label

@Composable
fun AccountSheet(
    user: User,
    dirty: Boolean,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit,
    content: @Composable (close: (then: () -> Unit) -> Unit) -> Unit
) {
    EditSheet("Cuenta y sesión", dirty = dirty, onDismiss = onDismiss) { close ->
        content(close)
        MiProfeSecondaryButton(
            text = "Cerrar sesión",
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = { close(onSignOut) }
        )
    }
}
