package com.miprofe.app.ui.screens.admin

import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.domain.model.AvatarStyle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.ui.theme.MiProfeWarnBg
import com.miprofe.app.ui.theme.MiProfeWarnFg

internal fun LazyListScope.catalogTab(
    state: MiProfeUiState,
    viewModel: AdminViewModel, adminAvatar: AvatarStyle?) {
    item {
        var newKey by remember { mutableStateOf("") }
        var newLabel by remember { mutableStateOf("") }
        val normalizedKey = newKey.trim().lowercase().replace(Regex("\\s+"), "_")
        val keyExists = normalizedKey.isNotEmpty() && state.especialidadesCatalog.any { it.key == normalizedKey }
        SectionCard(
            title = "Control maestro de catálogos",
            subtitle = "Especialidades permitidas en la plataforma",
            showHeaderDivider = true
        ) {
            state.especialidadesCatalog.forEachIndexed { index, cat ->
                if (index > 0) {
                    HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.5f))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MiProfeInk
                    )
                    Text(
                        text = cat.key,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                        color = MiProfeTextMuted,
                        maxLines = 1
                    )
                }
            }
            HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
            OutlinedTextField(
                value = newKey,
                onValueChange = { newKey = it },
                label = { Text("Clave (ej. powerlifting)") },
                isError = keyExists,
                supportingText = if (keyExists) {
                    { Text("Esa clave ya existe en el catálogo", color = MiProfeErrorFg) }
                } else null,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = newLabel,
                onValueChange = { newLabel = it },
                label = { Text("Nombre visible") },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            MiProfePrimaryButton(
                text = "Agregar especialidad",
                enabled = normalizedKey.isNotEmpty() && newLabel.isNotBlank() && !keyExists,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    viewModel.addCatalogSpecialty(normalizedKey, newLabel.trim())
                    newKey = ""
                    newLabel = ""
                }
            )
        }
    }

    item {
        SectionHeader(
            title = "Reportes y auditoría",
            count = state.reports.size
        )
    }
    if (state.reports.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = adminAvatar,
                stance = Stance.FESTEJA,
                speech = "Todo en orden, no hay nada por revisar"
            )
        }
    } else {
        items(state.reports, key = { it.id }) { rep ->
            val reported = state.users.firstOrNull { it.id == rep.coachId }?.nombre ?: "una cuenta eliminada"
            SectionCard(
                title = if (rep.tipo == "coach") "Reporte sobre $reported" else "Problema en la app",
                headerTrailing = {
                    MetaTagPill(
                        text = rep.estado.replace('_', ' ').replaceFirstChar { it.uppercase() },
                        containerColor = if (rep.estado == "abierto") MiProfeWarnBg else MiProfeSuccessBg,
                        contentColor = if (rep.estado == "abierto") MiProfeWarnFg else MiProfeSuccessFg
                    )
                }
            ) {
                Text(
                    listOf(Reports.label(rep.motivo), rep.pantalla, rep.version).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeInk
                )
                if (rep.detalle.isNotBlank()) Text(rep.detalle, style = MaterialTheme.typography.bodySmall, color = MiProfeInk)
                if (rep.estado != "resuelto") {
                    MiProfePrimaryButton(
                        text = "Marcar resuelto",
                        height = 42.dp,
                        onClick = { viewModel.resolveReport(rep.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
