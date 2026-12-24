package com.miprofe.app.ui.screens.admin

import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.CharacterEmptyState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.AdminViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeErrorBg
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSuccessBg
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal fun LazyListScope.verificationTab(
    state: MiProfeUiState,
    coaches: List<User>,
    viewModel: AdminViewModel
) {
    item {
        SectionHeader(
            title = "Verificación de coaches",
            count = coaches.size
        )
    }
    if (coaches.isEmpty()) {
        item {
            CharacterEmptyState(
                avatar = state.currentUser?.let { ownAvatar(it) },
                stance = Stance.TABLA,
                speech = "No hay coaches registrados",
                detail = "Cuando un coach cree su cuenta aparecerá aquí para revisión"
            )
        }
    } else {
        items(coaches.sortedBy { it.estadoVerificacion != VerificationStatus.PENDIENTE }, key = { it.id }) { coach ->
            val cp = state.coachProfiles[coach.id]
            SectionCard(
                title = coach.nombre,
                subtitle = "${coach.ubicacionBase.barrio} · ${cp?.anosExperiencia ?: 0} años exp.",
                headerTrailing = { VerificationBadge(coach.estadoVerificacion) },
                showHeaderDivider = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = coach.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    MetaTagPill(
                        text = if (coach.activo) "Activa" else "Suspendida",
                        containerColor = if (coach.activo) MiProfeSuccessBg else MiProfeErrorBg,
                        contentColor = if (coach.activo) MiProfeSuccessFg else MiProfeErrorFg
                    )
                }
                cp?.estudios?.forEach { est ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MiProfeTextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${est.titulo} · ${est.institucion} (${est.ano})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiProfeInk
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiProfePrimaryButton(
                        text = "Verificar",
                        icon = Icons.Default.Check,
                        enabled = coach.estadoVerificacion != VerificationStatus.VERIFICADO,
                        height = 42.dp,
                        onClick = { viewModel.verifyCoach(coach.id, VerificationStatus.VERIFICADO) },
                        modifier = Modifier.weight(1.2f)
                    )
                    MiProfeSecondaryButton(
                        text = "Rechazar",
                        enabled = coach.estadoVerificacion != VerificationStatus.RECHAZADO,
                        height = 42.dp,
                        onClick = { viewModel.verifyCoach(coach.id, VerificationStatus.RECHAZADO) },
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(
                    onClick = { viewModel.toggleUserActive(coach.id) },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (coach.activo) "Suspender cuenta" else "Reactivar cuenta",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (coach.activo) MiProfeErrorFg else MiProfeInk
                    )
                }
            }
        }
    }
}
