package com.miprofe.app.ui.screens.coach

import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.CharacterEmptyState
import com.miprofe.app.domain.matching.Schedule
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeTextMuted

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.requestsTab(
    coachUser: User,
    matchingOpenRequests: List<OpenRequest>,
    users: List<User>,
    goTo: (CoachTab) -> Unit,
    onApply: (OpenRequest) -> Unit
) {
    item {
        Text("Solicitudes en tus zonas", style = MaterialTheme.typography.headlineSmall, color = MiProfeInk)
    }
    if (matchingOpenRequests.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = ownAvatar(coachUser),
                stance = Stance.TABLA,
                speech = "No hay solicitudes abiertas aún",
                detail = "Amplía tus zonas de cobertura o especialidades en tu perfil para recibir más oportunidades",
                actionLabel = "Ajustar cobertura",
                onAction = { goTo(CoachTab.PERFIL) }
            )
        }
    } else {
        items(matchingOpenRequests, key = { it.id }) { req ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MiProfeBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            HeadCircle(publicAvatar(users.firstOrNull { it.id == req.alumnoId } ?: User(id = req.alumnoId)), 40.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = req.alumnoNombre,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MiProfeInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${GymCatalogs.objetivoLabel(req.objetivo)} · ${GymCatalogs.especialidadLabel(req.especialidad)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MiProfeTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCopShort(req.presupuestoCop),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MiProfeMono),
                                fontWeight = FontWeight.ExtraBold,
                                color = MiProfeInk
                            )
                            Text(
                                text = "por sesión",
                                style = MaterialTheme.typography.labelSmall,
                                color = MiProfeTextMuted
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (req.zona.isNotBlank()) MetaTagPill(req.zona, icon = Icons.Default.LocationOn)
                        MetaTagPill(Schedule.show(req.horario), icon = Icons.Default.AccessTime)
                        MetaTagPill(req.modalidad.label)
                    }

                    Text(
                        text = req.descripcion,
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeInk
                    )

                    MiProfePrimaryButton(
                        text = "Postularme con oferta",
                        height = 44.dp,
                        onClick = { onApply(req) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
