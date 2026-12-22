package com.miprofe.app.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeErrorBg
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal fun LazyListScope.metricsTab(
    coaches: List<User>,
    students: List<User>,
    pendingCoachesCount: Int,
    acceptanceRate: Int,
    demandBySpecialty: List<Map.Entry<String, Int>>,
    zoneBalance: List<Triple<String, Int, Int>>,
    goTo: (AdminTab) -> Unit
) {
    item {
        AnimatedEntrance {
            MiProfePageHeader(
                title = "Resumen de la red",
                subtitle = "Coaches por verificar, usuarios y reportes abiertos",
                actionLabel = if (pendingCoachesCount > 0) "Revisar ($pendingCoachesCount)" else null,
                onAction = if (pendingCoachesCount > 0) {
                    { goTo(AdminTab.VERIFICACION) }
                } else null
            )
        }
    }

    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedKpiCard("Coaches", coaches.size, modifier = Modifier.weight(1f))
            AnimatedKpiCard("Alumnos", students.size, modifier = Modifier.weight(1f))
            AnimatedKpiCard("Aceptación", acceptanceRate, suffix = "%", modifier = Modifier.weight(1f))
        }
    }

    item {
        SectionCard(
            title = "Especialidades con mayor demanda",
            subtitle = "Intereses de alumnos y solicitudes abiertas",
            showHeaderDivider = true
        ) {
            if (demandBySpecialty.isEmpty()) {
                Text(
                    text = "Aún no hay demanda registrada",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            } else {
                val maxDemand = demandBySpecialty.maxOf { it.value }.coerceAtLeast(1)
                demandBySpecialty.forEachIndexed { index, (key, count) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = GymCatalogs.especialidadLabel(key),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MiProfeInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono),
                                color = if (index == 0) MiProfeInk else MiProfeTextMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MiProfeRaised)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(count.toFloat() / maxDemand.toFloat())
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (index == 0) MiProfeInk else MiProfeTextMuted.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        }
    }

    item {
        SectionCard(
            title = "Balance oferta vs demanda",
            subtitle = "Cobertura de coaches vs alumnos por zona",
            showHeaderDivider = true
        ) {
            if (zoneBalance.isEmpty()) {
                Text(
                    text = "Sin zonas con actividad aún",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            } else {
                zoneBalance.forEachIndexed { index, (zone, supply, demand) ->
                    if (index > 0) {
                        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
                    }
                    val (statusText, bg, fg) = when {
                        demand > supply -> Triple("Déficit", MiProfeErrorBg, MiProfeErrorFg)
                        supply > 0 && demand == 0 -> Triple("Alta oferta", MiProfeSuccessBg, MiProfeSuccessFg)
                        else -> Triple("Equilibrado", MiProfeRaised, MiProfeInk)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = zone,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MiProfeInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$supply ${if (supply == 1) "coach" else "coaches"} · $demand ${if (demand == 1) "alumno" else "alumnos"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                color = MiProfeTextMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        MetaTagPill(text = statusText, containerColor = bg, contentColor = fg)
                    }
                }
            }
        }
    }
}
