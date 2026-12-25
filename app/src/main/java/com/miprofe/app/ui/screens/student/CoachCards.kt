package com.miprofe.app.ui.screens.student

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.HeadCircle
import com.miprofe.app.ui.components.publicAvatar
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** La fila de una persona: cara, nombre, una línea y algo a la derecha. */
@Composable
internal fun PersonRow(
    user: User,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    badge: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HeadCircle(publicAvatar(user), 46.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(user.nombre, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MiProfeInk)
            if (badge) CoachBadge(user)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
        }
        trailing()
    }
}

/** Lo que el alumno sabe de la revisión de un coach. */
@Composable
internal fun CoachBadge(user: User) {
    if (user.estadoVerificacion == VerificationStatus.RECHAZADO) return
    val verified = user.estadoVerificacion == VerificationStatus.VERIFICADO
    val color = if (verified) MiProfeSuccessFg else MiProfeTextMuted
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(if (verified) Icons.Default.VerifiedUser else Icons.Default.Bolt, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(if (verified) "Verificado" else "Alta rápida", style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** Los datos de un coach vistos por este alumno, con la tarifa de la modalidad que aplica. */
internal fun coachResult(
    user: User,
    coach: CoachProfile,
    me: User,
    profile: StudentProfile,
    modality: TrainingModality?
) = CoachSearchResult(
    user = user,
    profile = coach,
    distanciaKm = MatchingEngine.haversineKm(user.ubicacionBase, me.ubicacionBase),
    cubreZona = true,
    coincideHorario = MatchingEngine.hasScheduleOverlap(coach.disponibilidadHoraria, profile.horariosDisponibles),
    tarifaEfectivaCop = MatchingEngine.effectiveRateCop(
        coach,
        modality ?: coach.modalidades.firstOrNull() ?: TrainingModality.PRESENCIAL
    )
)
