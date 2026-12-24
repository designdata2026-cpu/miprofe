package com.miprofe.app.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.saveable.rememberSaveable
import com.miprofe.app.ui.theme.MiProfeMono
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.DaySchedule
import com.miprofe.app.domain.model.ProposalStatus
import com.miprofe.app.domain.model.StudentSchedule
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

/**
 * Curva ease-out fuerte para interacciones de UI (respuesta inmediata y aterrizaje suave).
 */
val EmilEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/**
 * Feedback táctil sutil de presión (escala 0.97f en GPU vía graphicsLayer).
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = if (isPressed) 90 else 160, easing = EmilEaseOut),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun formatCop(amount: Int): String {
    val nf = NumberFormat.getNumberInstance(Locale("es", "CO"))
    return "$${nf.format(amount)} COP"
}

fun formatCopShort(amount: Int): String {
    val nf = NumberFormat.getNumberInstance(Locale("es", "CO"))
    return "$${nf.format(amount)}"
}

/**
 * Slider delgado con estética neutra: riel de 4 dp sin puntos y perilla circular de 16 dp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiProfeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0
) {
    val interactionSource = remember { MutableInteractionSource() }
    val sliderColors = SliderDefaults.colors(
        thumbColor = MiProfeCard,
        activeTrackColor = MiProfeInk,
        inactiveTrackColor = MiProfeBorder,
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
        disabledThumbColor = MiProfeRaised,
        disabledActiveTrackColor = MiProfeTextMuted.copy(alpha = 0.4f),
        disabledInactiveTrackColor = MiProfeBorder
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        interactionSource = interactionSource,
        colors = sliderColors,
        thumb = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(if (enabled) MiProfeCard else MiProfeRaised, CircleShape)
                    .border(
                        width = 2.dp,
                        color = if (enabled) MiProfeInk else MiProfeTextMuted,
                        shape = CircleShape
                    )
            )
        },
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                colors = sliderColors,
                enabled = enabled,
                thumbTrackGapSize = 0.dp,
                drawStopIndicator = null,
                trackInsideCornerSize = 2.dp,
                modifier = Modifier.height(4.dp)
            )
        },
        modifier = modifier
    )
}

enum class AlertSeverity {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

/**
 * Banner de estado: fondo tonal, hairline, icono semántico y acción opcional.
 */
@Composable
fun MiProfeAlertBanner(
    message: String,
    severity: AlertSeverity = AlertSeverity.INFO,
    title: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (bg, border, accent, fg, defaultIcon) = when (severity) {
        AlertSeverity.INFO -> AlertColors(
            bg = MiProfeRaised,
            border = MiProfeBorder,
            accent = MiProfeTextSecondary,
            fg = MiProfeInk,
            icon = Icons.Default.Info
        )
        AlertSeverity.SUCCESS -> AlertColors(
            bg = MiProfeSuccessBg,
            border = MiProfeSuccessFg.copy(alpha = 0.16f),
            accent = MiProfeSuccessFg,
            fg = MiProfeInk,
            icon = Icons.Default.CheckCircle
        )
        AlertSeverity.WARNING -> AlertColors(
            bg = MiProfeWarnBg,
            border = MiProfeWarnFg.copy(alpha = 0.16f),
            accent = MiProfeWarnFg,
            fg = MiProfeInk,
            icon = Icons.Default.WarningAmber
        )
        AlertSeverity.ERROR -> AlertColors(
            bg = MiProfeErrorBg,
            border = MiProfeErrorFg.copy(alpha = 0.16f),
            accent = MiProfeErrorFg,
            fg = MiProfeErrorFg,
            icon = Icons.Default.ErrorOutline
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = if (title != null) Alignment.Top else Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon ?: defaultIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(top = if (title != null) 2.dp else 0.dp)
                        .size(18.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                    Text(
                        text = message,
                        style = if (title != null) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelMedium,
                        color = if (title != null) fg.copy(alpha = 0.85f) else fg
                    )
                }
                if (!actionLabel.isNullOrBlank() && onAction != null) {
                    TextButton(
                        onClick = onAction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = accent)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private data class AlertColors(
    val bg: Color,
    val border: Color,
    val accent: Color,
    val fg: Color,
    val icon: ImageVector
)

/**
 * Botón primario táctil con feedback scale(0.97f), altura consistente y transición de carga.
 */
@Composable
fun MiProfePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    containerColor: Color = MiProfeInk,
    contentColor: Color = MiProfeOnInk,
    height: Dp = 48.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.45f),
            disabledContentColor = contentColor.copy(alpha = 0.85f)
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        modifier = modifier
            .heightIn(min = height)
            .pressScale(interactionSource)
    ) {
        AnimatedContent(
            targetState = loading,
            transitionSpec = {
                fadeIn(tween(150, easing = EmilEaseOut)) togetherWith
                    fadeOut(tween(120, easing = EmilEaseOut))
            },
            label = "primary_btn_state"
        ) { isBusy ->
            if (isBusy) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (icon != null) {
                        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Botón secundario contorneado táctil para acciones complementarias.
 */
@Composable
fun MiProfeSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 48.dp,
    horizontalPadding: Dp = 14.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MiProfeInk else MiProfeBorder
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) MiProfeRaised else Color.Transparent,
            contentColor = MiProfeInk
        ),
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp),
        modifier = modifier
            .heightIn(min = height)
            .pressScale(interactionSource)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Avatar circular ligero con foto persistida o iniciales estilizadas del usuario.
 */
@Composable
fun UserInitialsAvatar(
    nombre: String,
    fotoUri: String = "",
    size: Dp = 44.dp,
    accentBorder: Color = MiProfeBorder,
    backgroundColor: Color = MiProfeRaised,
    contentColor: Color = MiProfeInk,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(fotoUri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(fotoUri) {
        bitmap = if (fotoUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(fotoUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else null
    }

    val initials = remember(nombre) {
        nombre.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "MP" }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.5.dp, accentBorder, CircleShape)
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = nombre,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                style = if (size >= 48.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Cabecera clara: logo, nombre y contexto (rol · zona), cierre de sesión y una línea fina debajo.
 */
@Composable
fun MiProfeTopBar(
    user: User,
    subtitle: String,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiProfeSurface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = MiProfeLogo),
                contentDescription = "Logo Mi Profe",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(36.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.nombre,
                    style = MaterialTheme.typography.titleSmall,
                    color = MiProfeInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${user.rol.label} · $subtitle",
                    style = MaterialTheme.typography.labelMedium,
                    color = MiProfeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val signOutInteraction = remember { MutableInteractionSource() }
            IconButton(
                onClick = onSignOut,
                interactionSource = signOutInteraction,
                modifier = Modifier
                    .size(44.dp)
                    .pressScale(signOutInteraction)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Cerrar sesión",
                    tint = MiProfeTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(color = MiProfeBorder)
    }
}

/**
 * Encabezado de sección consistente con contador tabular opcional y acción/badge a la derecha.
 */
@Composable
fun SectionHeader(
    title: String,
    count: Int? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MiProfeInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono),
                    color = MiProfeTextMuted
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Tarjeta de cifra: etiqueta, número en mono y, si hay algo pendiente, un punto lima.
 */
@Composable
fun AnimatedKpiCard(
    label: String,
    targetValue: Int,
    suffix: String = "",
    onClick: (() -> Unit)? = null,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 260, easing = EmilEaseOut),
        label = "kpi_anim"
    )
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.pressScale(interactionSource) else Modifier),
        color = MiProfeCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        onClick = onClick ?: {},
        enabled = onClick != null,
        interactionSource = interactionSource
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FitText(label, MaterialTheme.typography.labelMedium, MiProfeTextMuted, Modifier.weight(1f, fill = false))
                if (highlight) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(MiProfeLime, CircleShape)
                    )
                }
            }
            Text(
                text = "$animated$suffix",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MiProfeMono),
                color = MiProfeInk,
                maxLines = 1
            )
        }
    }
}

/**
 * Cabecera de página sin fondo: título que nombra el contexto, una línea de apoyo,
 * cifras en mono y, como mucho, una acción (el único uso de lima de la cabecera).
 */
@Composable
fun MiProfePageHeader(
    title: String,
    subtitle: String,
    metrics: List<Pair<String, String>> = emptyList(),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    greeting: String? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            greeting?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleMedium,
                    color = MiProfeInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MiProfeInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted
            )
        }

        if (metrics.isNotEmpty() || (!actionLabel.isNullOrBlank() && onAction != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    metrics.forEach { (label, value) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MiProfeMono),
                                color = MiProfeInk,
                                maxLines = 1
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MiProfeTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!actionLabel.isNullOrBlank() && onAction != null) {
                    val actionInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onAction,
                        interactionSource = actionInteraction,
                        color = MiProfeLime,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .pressScale(actionInteraction)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MiProfeOnLime,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MetaTagPill(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = MiProfeInk.copy(alpha = 0.07f),
    contentColor: Color = MiProfeInk,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
fun VerificationBadge(status: VerificationStatus) {
    val (bg, fg, icon) = when (status) {
        VerificationStatus.VERIFICADO -> Triple(MiProfeSuccessBg, MiProfeSuccessFg, Icons.Default.CheckCircle)
        VerificationStatus.PENDIENTE -> Triple(MiProfeWarnBg, MiProfeWarnFg, Icons.Default.Schedule)
        VerificationStatus.RECHAZADO -> Triple(MiProfeErrorBg, MiProfeErrorFg, Icons.Default.Lock)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ProposalStatusBadge(status: ProposalStatus) {
    val (bg, fg) = when (status) {
        ProposalStatus.PENDIENTE -> MiProfeWarnBg to MiProfeWarnFg
        ProposalStatus.ACEPTADA -> MiProfeLime.copy(alpha = 0.35f) to MiProfeInk
        ProposalStatus.RECHAZADA -> MiProfeErrorBg to MiProfeErrorFg
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.16f))
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Entrada suave sin scale(0). Mantiene animaciones cortas y no intrusivas.
 */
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
        enter = fadeIn(animationSpec = tween(durationMillis = 190, easing = EmilEaseOut)) +
            slideInVertically(
                initialOffsetY = { (it * 0.03f).toInt() },
                animationSpec = tween(durationMillis = 190, easing = EmilEaseOut)
            )
    ) {
        content()
    }
}

/**
 * Tarjeta base con jerarquía limpia: borde sutil en lugar de sombras pesadas,
 * slot opcional a la derecha del encabezado y divisor opcional.
 */
@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    headerTrailing: @Composable (() -> Unit)? = null,
    showHeaderDivider: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(durationMillis = 200, easing = EmilEaseOut)),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MiProfeBorder),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MiProfeInk
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MiProfeTextMuted
                        )
                    }
                }
                if (headerTrailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    headerTrailing()
                }
            }
            if (showHeaderDivider) {
                HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.7f))
            }
            content()
        }
    }
}

/**
 * Estado vacío con propósito: icono en círculo tonal, mensaje claro y acción sugerida.
 */
@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MiProfeBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MiProfeInk,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MiProfeInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                MiProfePrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    height = 44.dp
                )
            }
        }
    }
}

/**
 * Selector interactivo de disponibilidad horaria semanal (Día × Franja).
 */
@Composable
fun ScheduleMatrixPicker(
    selectedSlots: Set<Pair<String, String>>,
    onToggleSlot: (String, String) -> Unit,
    showWarning: Boolean = false
) {
    var activeDay by rememberSaveable { mutableStateOf(GymCatalogs.diasSemana.first()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.diasSemana) { day ->
                val dayCount = selectedSlots.count { it.first == day }
                FilterChip(
                    selected = activeDay == day,
                    onClick = { activeDay = day },
                    label = {
                        Text(
                            text = if (dayCount > 0) "$day ($dayCount)" else day,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono)
                        )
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
                    label = {
                        Text(
                            text = slot,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MiProfeMono)
                        )
                    }
                )
            }
        }
        if (selectedSlots.isNotEmpty()) {
            SchedulePillsRow(
                labels = selectedSlots.map { "${it.first} ${it.second}" }
            )
        } else if (showWarning) {
            MiProfeAlertBanner(
                severity = AlertSeverity.WARNING,
                message = "Selecciona al menos un día y franja horaria"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedulePillsRow(labels: List<String>) {
    if (labels.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        labels.forEach { label ->
            Surface(
                color = MiProfeInk.copy(alpha = 0.06f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MiProfeBorder.copy(alpha = 0.8f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = MiProfeInk,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                        fontWeight = FontWeight.SemiBold,
                        color = MiProfeInk,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Chips de filtro segmentados con conteo tabular para bandejas y listas.
 */
@Composable
fun SegmentedFilterRow(
    options: List<Pair<String, Int?>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options.size) { index ->
            val (label, count) = options[index]
            val selected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            Surface(
                onClick = { onSelect(index) },
                interactionSource = interactionSource,
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MiProfeInk else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (selected) MiProfeInk else MiProfeBorder),
                modifier = Modifier.pressScale(interactionSource)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (selected) MiProfeOnInk else MiProfeInk,
                        maxLines = 1
                    )
                    if (count != null) {
                        Surface(
                            color = if (selected) MiProfeLime else MiProfeInk.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) MiProfeOnLime else MiProfeInk,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pequeño helper para clickable sin ripple molesto cuando se combina con pressScale.
 */
fun Modifier.quietClickable(
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit
): Modifier = clickable(
    interactionSource = interactionSource,
    indication = null,
    onClick = onClick
)

fun studentSchedulesToPairs(list: List<StudentSchedule>): Set<Pair<String, String>> =
    list.map { it.dia to it.franja }.toSet()

fun pairsToStudentSchedules(set: Set<Pair<String, String>>): List<StudentSchedule> =
    set.map { StudentSchedule(it.first, it.second) }

fun coachSchedulesToPairs(list: List<DaySchedule>): Set<Pair<String, String>> =
    list.flatMap { ds -> ds.franjas.map { ds.dia to it } }.toSet()

fun pairsToCoachSchedules(set: Set<Pair<String, String>>): List<DaySchedule> =
    set.groupBy { it.first }.map { (dia, items) -> DaySchedule(dia, items.map { it.second }) }

/** Una línea que encoge hasta caber: con letra grande no se corta ni parte la palabra. */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null
) {
    val density = LocalDensity.current
    var scale by remember(text, density.fontScale, density.density) { mutableFloatStateOf(1f) }
    Text(
        text = text,
        style = style.copy(fontSize = style.fontSize * scale),
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.6f) scale -= 0.05f },
        modifier = modifier
    )
}
