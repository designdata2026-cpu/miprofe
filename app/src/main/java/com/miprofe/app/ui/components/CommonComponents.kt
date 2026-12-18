package com.miprofe.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miprofe.app.R
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.DaySchedule
import com.miprofe.app.domain.model.ProposalStatus
import com.miprofe.app.domain.model.StudentSchedule
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

fun formatCop(amount: Int): String {
    val nf = NumberFormat.getNumberInstance(Locale("es", "CO"))
    return "$${nf.format(amount)} COP"
}

/**
 * Logo animado de Mi Profe con aro de energía azul/lima.
 */
@Composable
fun AnimatedMiProfeLogo(
    size: Dp = 112.dp,
    pulseEnabled: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "logo_pulse")
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (pulseEnabled) 1.09f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_alpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size + 22.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size + 14.dp)
                .scale(ringScale)
                .clip(CircleShape)
                .border(
                    width = 3.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            MiProfeBlue.copy(alpha = ringAlpha),
                            MiProfeLime.copy(alpha = ringAlpha),
                            MiProfeBlue.copy(alpha = ringAlpha)
                        )
                    ),
                    shape = CircleShape
                )
        )
        Image(
            painter = painterResource(id = R.drawable.logo_mi_profe),
            contentDescription = "Logo Mi Profe",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
    }
}

/**
 * Cabecera atlética profesional con degradado de gimnasio, logo y badge de rol.
 */
@Composable
fun MiProfeTopBar(
    user: User,
    subtitle: String,
    onSignOut: () -> Unit
) {
    Surface(
        color = MiProfeNavy,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(MiProfeNavy, MiProfeNavyLight)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_mi_profe),
                        contentDescription = "Logo Mi Profe",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "MI PROFE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Surface(
                                color = MiProfeLime,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = user.rol.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MiProfeNavy,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${user.nombre} · $subtitle",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onSignOut) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Cerrar sesión",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedKpiCard(
    label: String,
    targetValue: Int,
    suffix: String = "",
    modifier: Modifier = Modifier
) {
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "kpi_anim"
    )
    Surface(
        modifier = modifier,
        color = MiProfeNavy,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$animated$suffix",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MiProfeLime
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GymHeroBanner(
    title: String,
    subtitle: String,
    badgeText: String = "GIMNASIO · VALLE DE ABURRÁ"
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(MiProfeNavy, Color(0xFF15325B))
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = MiProfeBlue.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MiProfeLime,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD6E0EE)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                color = MiProfeLime.copy(alpha = 0.18f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.FitnessCenter,
                        contentDescription = null,
                        tint = MiProfeLime,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VerificationBadge(status: VerificationStatus) {
    val (bg, fg, icon) = when (status) {
        VerificationStatus.VERIFICADO -> Triple(Color(0xFFE7F9D0), Color(0xFF245200), Icons.Default.CheckCircle)
        VerificationStatus.PENDIENTE -> Triple(Color(0xFFFFF4D6), Color(0xFF7A5400), Icons.Default.Schedule)
        VerificationStatus.RECHAZADO -> Triple(Color(0xFFFFE4E6), Color(0xFF9F1239), Icons.Default.Lock)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
fun ProposalStatusBadge(status: ProposalStatus) {
    val (bg, fg) = when (status) {
        ProposalStatus.PENDIENTE -> Color(0xFFFFF4D6) to Color(0xFF7A5400)
        ProposalStatus.ACEPTADA -> MiProfeLime.copy(alpha = 0.35f) to MiProfeNavy
        ProposalStatus.RECHAZADA -> Color(0xFFFFE4E6) to Color(0xFF9F1239)
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AnimatedEntrance(
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(420)) +
            slideInVertically(
                initialOffsetY = { it / 5 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        content()
    }
}

@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MiProfeBorder),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MiProfeNavy
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
            }
            content()
        }
    }
}

/**
 * Selector interactivo de disponibilidad horaria semanal (Día × Franja).
 */
@Composable
fun ScheduleMatrixPicker(
    selectedSlots: Set<Pair<String, String>>,
    onToggleSlot: (String, String) -> Unit
) {
    var activeDay by remember { mutableStateOf(GymCatalogs.diasSemana.first()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.diasSemana) { day ->
                val dayCount = selectedSlots.count { it.first == day }
                FilterChip(
                    selected = activeDay == day,
                    onClick = { activeDay = day },
                    label = {
                        Text(if (dayCount > 0) "$day ($dayCount)" else day)
                    }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.franjasHorarias) { slot ->
                val isSelected = selectedSlots.contains(activeDay to slot)
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleSlot(activeDay, slot) },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Default.AccessTime, null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    label = { Text(slot) }
                )
            }
        }
        if (selectedSlots.isNotEmpty()) {
            SchedulePillsRow(
                labels = selectedSlots.map { "${it.first} ${it.second}" }
            )
        } else {
            Text(
                text = "Selecciona al menos un día y franja horaria.",
                style = MaterialTheme.typography.labelSmall,
                color = MiProfeTextMuted
            )
        }
    }
}

@Composable
fun SchedulePillsRow(labels: List<String>) {
    if (labels.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(labels) { label ->
            Surface(
                color = MiProfeNavy.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = MiProfeBlue,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MiProfeNavy
                    )
                }
            }
        }
    }
}

fun studentSchedulesToPairs(list: List<StudentSchedule>): Set<Pair<String, String>> =
    list.map { it.dia to it.franja }.toSet()

fun pairsToStudentSchedules(set: Set<Pair<String, String>>): List<StudentSchedule> =
    set.map { StudentSchedule(it.first, it.second) }

fun coachSchedulesToPairs(list: List<DaySchedule>): Set<Pair<String, String>> =
    list.flatMap { ds -> ds.franjas.map { ds.dia to it } }.toSet()

fun pairsToCoachSchedules(set: Set<Pair<String, String>>): List<DaySchedule> =
    set.groupBy { it.first }.map { (dia, items) -> DaySchedule(dia, items.map { it.second }) }
