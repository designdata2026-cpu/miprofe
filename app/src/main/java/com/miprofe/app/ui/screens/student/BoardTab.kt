package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.boardTab(
    studentUser: User,
    myOpenRequests: List<OpenRequest>,
    onNewRequest: () -> Unit
) {
    item {
        SectionHeader(
            title = "Mis solicitudes publicadas",
            count = myOpenRequests.size,
            trailing = {
                MiProfeSecondaryButton(
                    text = "Nueva solicitud",
                    icon = Icons.Default.Campaign,
                    height = 38.dp,
                    onClick = { onNewRequest() }
                )
            }
        )
    }
    if (myOpenRequests.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = studentUser.avatar,
                stance = Stance.CADERA,
                speech = "Cuéntame qué buscas y los profes te escriben",
                actionLabel = "Nueva solicitud",
                onAction = onNewRequest
            )
        }
    } else {
        items(myOpenRequests, key = { it.id }) { req ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MiProfeBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = GymCatalogs.objetivoLabel(req.objetivo),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MiProfeInk
                            )
                            Text(
                                text = GymCatalogs.especialidadLabel(req.especialidad),
                                style = MaterialTheme.typography.labelSmall,
                                color = MiProfeTextMuted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCopShort(req.presupuestoCop),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MiProfeMono),
                                fontWeight = FontWeight.ExtraBold,
                                color = MiProfeInk
                            )
                            MetaTagPill(
                                text = req.estado.label,
                                containerColor = if (req.estado == OpenRequestStatus.ABIERTA) {
                                    MiProfeSuccessBg
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (req.estado == OpenRequestStatus.ABIERTA) {
                                    MiProfeSuccessFg
                                } else {
                                    MiProfeTextMuted
                                }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetaTagPill(req.zona, icon = Icons.Default.LocationOn)
                        MetaTagPill(req.horario, icon = Icons.Default.AccessTime)
                        MetaTagPill(req.modalidad.label)
                    }
                    Text(
                        text = req.descripcion,
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
            }
        }
    }
}


@Composable
internal fun OpenRequestPublisher(
    defaultObjetivo: String,
    defaultZona: String,
    defaultEspecialidad: String,
    defaultHorario: String,
    defaultBudget: Int?,
    defaultModality: TrainingModality?,
    objetivos: List<CatalogItem>,
    especialidades: List<CatalogItem>,
    onPublish: (String, String, String, String, Int, TrainingModality, String) -> Unit
) {
    var objetivo by remember { mutableStateOf(defaultObjetivo) }
    var especialidad by remember { mutableStateOf(
        especialidades.firstOrNull { it.key == defaultEspecialidad }?.key ?: especialidades.firstOrNull()?.key.orEmpty()
    ) }
    var zona by remember { mutableStateOf(defaultZona) }
    var horario by remember { mutableStateOf(defaultHorario) }
    var presupuestoText by remember { mutableStateOf(defaultBudget?.toString().orEmpty()) }
    var modalidad by remember { mutableStateOf(defaultModality ?: TrainingModality.PRESENCIAL) }
    var descripcion by remember { mutableStateOf("") }

    SectionCard(
        title = "Publicar solicitud abierta",
        subtitle = "Recibe propuestas directas de coaches en tu zona",
        showHeaderDivider = true
    ) {
        MiProfeAlertBanner(
            severity = AlertSeverity.INFO,
            message = "Tu teléfono y correo permanecen ocultos hasta que aceptes una oferta"
        )

        Text(
            "1. Objetivo y especialidad",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objetivos) { obj ->
                FilterChip(
                    selected = objetivo == obj.key,
                    onClick = { objetivo = obj.key },
                    label = { Text(obj.label) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidades) { esp ->
                FilterChip(
                    selected = especialidad == esp.key,
                    onClick = { especialidad = esp.key },
                    label = { Text(esp.label) }
                )
            }
        }

        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

        Text(
            "2. Zona y modalidad",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.zonasValleAburra) { z ->
                FilterChip(
                    selected = zona == z.nombre,
                    onClick = { zona = z.nombre },
                    label = { Text(z.nombre) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TrainingModality.entries) { m ->
                FilterChip(
                    selected = modalidad == m,
                    onClick = { modalidad = m },
                    label = { Text(m.label) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = horario,
                onValueChange = { horario = it },
                label = { Text("Horario") },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.2f),
                singleLine = true
            )
            OutlinedTextField(
                value = presupuestoText,
                onValueChange = { presupuestoText = it.filter(Char::isDigit) },
                label = { Text("Presupuesto COP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }

        OutlinedTextField(
            value = descripcion,
            onValueChange = { descripcion = it },
            label = { Text("Cuéntanos brevemente tu meta en gimnasio") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        MiProfePrimaryButton(
            text = "Publicar solicitud",
            icon = Icons.Default.Campaign,
            enabled = objetivo.isNotBlank() && horario.isNotBlank() && (presupuestoText.toIntOrNull() ?: 0) > 0,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onPublish(
                    objetivo,
                    especialidad,
                    zona,
                    horario,
                    presupuestoText.toIntOrNull() ?: 0,
                    modalidad,
                    descripcion.ifBlank { "Busco coach de gimnasio" + if (zona.isBlank()) "" else " en $zona" }
                )
                descripcion = ""
            }
        )
    }
}
