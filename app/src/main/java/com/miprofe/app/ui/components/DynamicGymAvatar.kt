package com.miprofe.app.ui.components

import com.miprofe.app.ui.theme.MiProfeStage
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.ui.theme.MiProfeBlue
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.pow

private val SkinLight = Color(0xFFF6CFB0)
private val SkinBase = Color(0xFFEDBC96)
private val SkinShadow = Color(0xFFD69B72)
private val CheekTint = Color(0xFFE08B78)
private val HairDark = Color(0xFF231F20)
private val HairHighlight = Color(0xFF3E3A3C)
private val HairGray = Color(0xFFC0C7D2)
private val WrinkleInk = Color(0xFF9C6B4E)
private val ShirtDark = Color(0xFF0047B3)
private val ShirtHighlight = Color(0xFF2B82FF)
private val ShortsBase = Color(0xFF27282D)
private val ShortsHighlight = Color(0xFF3A3C43)
private val ShoeMidsole = Color(0xFFF1F1F3)
private val DumbbellMetal = Color(0xFFCBD2DC)
private val PlateDark = Color(0xFF1F242C)
private val PlateAccent = Color(0xFF0055D4)

/**
 * Descompone `generoCuerpo` en base (`masculino` | `femenino` | `neutro` legado) y condición atlética.
 */
fun parseBodyStyle(generoCuerpo: String): Pair<String, Boolean> {
    return when (generoCuerpo.trim().lowercase()) {
        "femenino_atletico" -> "femenino" to true
        "femenino" -> "femenino" to false
        "masculino_atletico" -> "masculino" to true
        "masculino" -> "masculino" to false
        "neutro", "atletico" -> "neutro" to true
        else -> "masculino" to false
    }
}

/**
 * Codifica base + complexión atlética en el campo `generoCuerpo` compatible con Firestore.
 */
fun formatBodyStyle(baseGender: String, isAthletic: Boolean): String {
    val base = when (baseGender.trim().lowercase()) {
        "femenino" -> "femenino"
        "neutro" -> "neutro"
        else -> "masculino"
    }
    if (base == "neutro") return if (isAthletic) "neutro" else "masculino"
    return if (isAthletic) "${base}_atletico" else base
}

/**
 * Etiqueta legible del estilo de personaje para subtítulos y chips.
 */
fun bodyStyleLabel(generoCuerpo: String): String {
    val (base, athletic) = parseBodyStyle(generoCuerpo)
    val figure = when (base) {
        "femenino" -> "Mujer"
        "neutro" -> "Neutro"
        else -> "Hombre"
    }
    return if (athletic) "$figure · Atlético" else "$figure · Estándar"
}

/**
 * Personaje ilustrado que responde de forma continua a las medidas del usuario:
 * - Peso (IMC sin zona muerta ni tope temprano): escala hombros, pecho, brazos, antebrazos,
 *   cintura, abdomen, cadera, muslos, pantorrillas, cuello, rostro y postura de apoyo.
 * - Edad: proporciones juveniles, canas, entradas (en hombre), arrugas y leve encorvamiento.
 * - Estatura: altura total contra la regla lateral.
 * - Estilo: Hombre / Mujer con rasgos y cabello propios, combinables con complexión Atlética.
 */
@Composable
fun DynamicGymAvatar(
    pesoKg: Float?,
    estaturaCm: Int?,
    generoCuerpo: String,
    objetivo: String,
    fotoPerfilUri: String,
    modifier: Modifier = Modifier,
    edad: Int? = null,
    title: String? = null,
    subtitle: String? = null,
    compact: Boolean = true,
    onEditClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var photoBitmap by remember(fotoPerfilUri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(fotoPerfilUri) {
        photoBitmap = if (fotoPerfilUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(fotoPerfilUri.toUri())?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else null
    }

    // Sin medidas se dibuja una figura media, pero no se muestra ningún número.
    val peso = pesoKg ?: 72f
    val estatura = estaturaCm ?: 172
    val years = edad ?: 25
    val bmi = peso / ((estatura / 100f).pow(2)).coerceAtLeast(1f)
    val bmiText = if (pesoKg != null && estaturaCm != null) "%.1f".format(bmi) else "—"

    val stageLabel = when {
        years < 30 -> "Joven"
        years < 45 -> "Adulto"
        years < 60 -> "Maduro"
        else -> "Senior"
    }

    val (baseGender, isAthletic) = remember(generoCuerpo) { parseBodyStyle(generoCuerpo) }
    val isFemale = baseGender == "femenino"
    val isMuscular = isAthletic || objetivo == "hipertrofia" || objetivo == "fuerza_maxima" || objetivo == "fuerza"
    val isCardio = objetivo == "perdida_grasa" || objetivo == "acondicionamiento_funcional" || objetivo == "funcional"

    val spec = tween<Float>(durationMillis = 160, easing = EmilEaseOut)
    val heightFactor by animateFloatAsState(((estatura - 140) / 70f).coerceIn(0f, 1f), spec, label = "avatar_height")
    // Escalado continuo en todo el rango (42-135 kg) sin zona muerta ni tope en ~98 kg.
    val massTarget = ((bmi - 14f) / 28f).coerceIn(0f, 1.35f)
    val softnessTarget = ((bmi - 19f) / 22f).coerceIn(0f, 1.25f) * (if (isAthletic) 0.30f else 1f)
    val athleticTarget = when {
        isAthletic -> 1f
        isMuscular -> 0.55f
        else -> 0f
    }
    val mass by animateFloatAsState(massTarget, spec, label = "avatar_mass")
    val softness by animateFloatAsState(softnessTarget, spec, label = "avatar_softness")
    val athleticTone by animateFloatAsState(athleticTarget, spec, label = "avatar_athletic")
    val ageF by animateFloatAsState(((years - 15) / 55f).coerceIn(0f, 1f), spec, label = "avatar_age")

    val infinite = rememberInfiniteTransition(label = "avatar_idle")
    val reduceMotion = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }
    val breathAnim by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_breath"
    )
    val breath = if (reduceMotion) 0f else breathAnim

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MiProfeOnLime,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(
            modifier = Modifier
                .background(MiProfeStage)
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!compact && (!title.isNullOrBlank() || onEditClick != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AvatarPhotoCircle(photoBitmap = photoBitmap, sizeDp = 46)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = title ?: "Tu personaje",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle ?: listOf(bodyStyleLabel(generoCuerpo), GymCatalogs.objetivoLabel(objetivo))
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1A6),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onEditClick != null) {
                        val editInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onEditClick,
                            interactionSource = editInteraction,
                            color = MiProfeLime,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.pressScale(editInteraction)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = MiProfeOnLime,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Editar",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MiProfeOnLime
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvatarPhotoCircle(photoBitmap = photoBitmap, sizeDp = 36)
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            color = MiProfeLime.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, MiProfeLime.copy(alpha = 0.30f))
                        ) {
                            Text(
                                text = if (edad != null) stageLabel else "—",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MiProfeLime,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (isAthletic) "Atl. · IMC $bmiText" else "IMC $bmiText",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                            color = Color(0xFFA1A1A6),
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 232.dp else 212.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1C1F)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawGymCharacter(
                        heightFactor = heightFactor,
                        mass = mass,
                        softness = softness,
                        athleticTone = athleticTone,
                        ageF = ageF,
                        breath = breath,
                        isFemale = isFemale,
                        isAthletic = isAthletic,
                        isMuscular = isMuscular,
                        isCardio = isCardio
                    )
                }
            }

            if (!compact) {
                Surface(
                    color = Color.White.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cells = listOf(
                            Triple("Peso", pesoKg?.let { "${it.toInt()} kg" } ?: "—", Color.White),
                            Triple("Estatura", estaturaCm?.let { "$it cm" } ?: "—", MiProfeLime),
                            Triple("Edad", edad?.toString() ?: "—", Color.White),
                            Triple("IMC", bmiText, Color.White)
                        )
                        cells.forEachIndexed { i, (label, value, color) ->
                            if (i > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(Color.White.copy(alpha = 0.10f))
                                )
                            }
                            AvatarMetricCell(label = label, value = value, valueColor = color, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawGymCharacter(
    heightFactor: Float,
    mass: Float,
    softness: Float,
    athleticTone: Float,
    ageF: Float,
    breath: Float,
    isFemale: Boolean,
    isAthletic: Boolean,
    isMuscular: Boolean,
    isCardio: Boolean
) {
    val w = size.width
    val h = size.height
    val centerX = w * 0.54f
    val groundY = h * 0.90f
    val breathLift = breath * 2.8f

    // Suelo y regla lateral de estatura
    drawLine(
        color = Color.White.copy(alpha = 0.08f),
        start = Offset(w * 0.08f, groundY),
        end = Offset(w * 0.92f, groundY),
        strokeWidth = 1.5f
    )
    val rulerX = w * 0.11f
    drawLine(
        color = Color.White.copy(alpha = 0.18f),
        start = Offset(rulerX, h * 0.10f),
        end = Offset(rulerX, groundY),
        strokeWidth = 2f,
        cap = StrokeCap.Round
    )
    for (i in 0..6) {
        val tickY = groundY - (h * 0.78f) * (i / 6f)
        val tickHalf = if (i % 2 == 0) 7f else 4f
        drawLine(
            color = if (i % 2 == 0) MiProfeLime.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.30f),
            start = Offset(rulerX - tickHalf, tickY),
            end = Offset(rulerX + tickHalf, tickY),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
    }

    // Factores de edad: juventud (<25), canas (>35), arrugas (>38), leve encorvamiento (>45).
    val youth = (1f - ageF / 0.18f).coerceIn(0f, 1f)
    val elder = ((ageF - 0.52f) / 0.48f).coerceIn(0f, 1f)
    val gray = ((ageF - 0.36f) / 0.48f).coerceIn(0f, 1f)
    val wrinkles = ((ageF - 0.42f) / 0.42f).coerceIn(0f, 1f)
    val recede = if (isFemale) 0f else ((ageF - 0.46f) / 0.54f).coerceIn(0f, 1f)
    val hairColor = lerp(HairDark, HairGray, gray)
    val hairShade = lerp(HairHighlight, Color(0xFFDDE2EA), gray)

    // Proporciones generales acotadas para que nunca se salga del lienzo incluso a 135 kg / 145 cm.
    val bodyScaleH = (0.74f + heightFactor * 0.26f) * (1f - youth * 0.05f - elder * 0.03f)
    val charH = h * 0.80f * bodyScaleH
    val refW = minOf(w * 0.90f, h * 0.76f)
    val maxHalfSpan = w * 0.34f

    val headRy = (refW * 0.095f) * (1f + youth * 0.09f)
    val headRx = headRy * (0.90f + mass * 0.07f + softness * 0.09f)

    // Hombros siempre equilibrados con el torso para evitar efecto de "pera" o pads flotantes.
    val shoulderHalfW = (
        (if (isFemale) refW * 0.136f else refW * 0.158f) +
            mass * refW * (0.056f + athleticTone * 0.020f) +
            softness * refW * 0.024f +
            athleticTone * refW * (if (isFemale) 0.014f else 0.026f)
        ).coerceAtMost(maxHalfSpan * 0.88f) * (1f - youth * 0.08f - elder * 0.04f)

    val chestHalfW = shoulderHalfW * (if (isFemale) 0.93f else 0.95f)
    val waistHalfW = (
        (if (isFemale) refW * 0.086f else refW * 0.112f) +
            mass * refW * (if (isAthletic) 0.032f else 0.062f) +
            softness * refW * (if (isFemale) 0.050f else 0.062f) -
            athleticTone * refW * 0.014f
        ).coerceIn(refW * 0.072f, maxHalfSpan * 0.90f)

    val hipHalfW = (
        (if (isFemale) refW * 0.128f else refW * 0.116f) +
            mass * refW * (if (isFemale) 0.062f else 0.052f) +
            softness * refW * (if (isFemale) 0.036f else 0.026f) +
            athleticTone * refW * (if (isFemale) 0.010f else 0.006f)
        ).coerceAtMost(maxHalfSpan * 0.92f)

    val upperArmW = (refW * 0.046f + mass * refW * 0.030f + athleticTone * refW * 0.014f).coerceAtMost(refW * 0.098f)
    val forearmW = (refW * 0.036f + mass * refW * 0.022f + athleticTone * refW * 0.009f).coerceAtMost(upperArmW * 0.88f)
    val thighHalfW = (refW * 0.046f + mass * refW * 0.034f + athleticTone * refW * 0.014f + (if (isFemale) refW * 0.007f else 0f)).coerceAtMost(hipHalfW * 0.54f)
    val kneeHalfW = (thighHalfW * 0.78f + softness * refW * 0.008f).coerceAtMost(thighHalfW * 0.92f)
    val calfHalfW = (refW * 0.035f + mass * refW * 0.025f + athleticTone * refW * 0.010f).coerceAtMost(thighHalfW * 0.86f)
    val ankleHalfW = (calfHalfW * 0.68f + softness * refW * 0.010f).coerceAtMost(calfHalfW * 0.88f)
    val neckHalfW = (headRx * (0.40f + mass * 0.16f + athleticTone * 0.10f)).coerceAtMost(headRx * 0.78f)

    val stoop = elder * 6f
    val footY = groundY
    val ankleY = footY - charH * 0.06f
    val kneeY = footY - charH * 0.24f
    val crotchY = footY - charH * 0.41f
    val hipY = footY - charH * 0.45f
    val waistY = hipY - charH * 0.11f
    val chestY = hipY - charH * 0.24f - breathLift * 0.5f
    val shoulderY = hipY - charH * 0.34f - breathLift + stoop
    val headCenterY = shoulderY - headRy * 1.62f + stoop * 0.6f

    // Sombra en el suelo (se ensancha con el peso real del cuerpo)
    val stanceHalfW = (hipHalfW * 0.52f).coerceAtLeast(refW * 0.068f)
    val shadowHalfW = maxOf(shoulderHalfW, waistHalfW, hipHalfW) * 1.12f
    if (isCardio) {
        drawCircle(
            color = MiProfeLime.copy(alpha = 0.10f + breath * 0.10f),
            radius = shadowHalfW * (1.28f + breath * 0.12f),
            center = Offset(centerX, (shoulderY + hipY) / 2f),
            style = Stroke(width = 2.5f)
        )
    }
    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(centerX - shadowHalfW, groundY - 5f),
        size = Size(shadowHalfW * 2f, 11f)
    )
    drawOval(
        color = MiProfeLime.copy(alpha = 0.22f),
        topLeft = Offset(centerX - shadowHalfW * 1.14f, groundY - 7f),
        size = Size(shadowHalfW * 2.28f, 15f),
        style = Stroke(width = 1.6f)
    )

    // 1. Cabello trasero femenino (coleta alta visible + melena larga bajo los hombros)
    if (isFemale) {
        val ponyPath = Path().apply {
            moveTo(centerX + headRx * 0.45f, headCenterY - headRy * 0.68f)
            cubicTo(
                centerX + headRx * 1.72f, headCenterY - headRy * 0.58f,
                centerX + headRx * 1.88f, headCenterY + headRy * 0.65f,
                centerX + headRx * 1.38f, headCenterY + headRy * 1.92f
            )
            cubicTo(
                centerX + headRx * 1.06f, headCenterY + headRy * 1.30f,
                centerX + headRx * 1.04f, headCenterY + headRy * 0.42f,
                centerX + headRx * 0.36f, headCenterY - headRy * 0.18f
            )
            close()
        }
        drawPath(path = ponyPath, color = hairColor)

        val backHairPath = Path().apply {
            moveTo(centerX - headRx * 1.12f, headCenterY - headRy * 0.32f)
            cubicTo(
                centerX - headRx * 1.36f, headCenterY + headRy * 0.85f,
                centerX - headRx * 1.30f, shoulderY + headRy * 0.78f,
                centerX - headRx * 0.76f, shoulderY + headRy * 0.92f
            )
            quadraticTo(centerX, shoulderY + headRy * 1.12f, centerX + headRx * 0.76f, shoulderY + headRy * 0.92f)
            cubicTo(
                centerX + headRx * 1.30f, shoulderY + headRy * 0.78f,
                centerX + headRx * 1.36f, headCenterY + headRy * 0.85f,
                centerX + headRx * 1.12f, headCenterY - headRy * 0.32f
            )
            close()
        }
        drawPath(path = backHairPath, color = hairColor)
    }

    // 2. Piernas anatómicas contorneadas (muslos, shorts/mallas, rodillas, pantorrillas, calcetines, zapatillas)
    for (side in listOf(-1f, 1f)) {
        val hipX = centerX + side * stanceHalfW * 0.94f
        val kneeX = centerX + side * stanceHalfW * 1.00f
        val ankleX = centerX + side * stanceHalfW * 1.04f

        // Pantorrilla (piel)
        val calfPath = Path().apply {
            moveTo(kneeX - kneeHalfW * 0.88f, kneeY - 2f)
            cubicTo(
                kneeX - calfHalfW * 1.18f, (kneeY + ankleY) * 0.44f,
                ankleX - calfHalfW * 0.96f, (kneeY + ankleY) * 0.68f,
                ankleX - ankleHalfW, ankleY
            )
            lineTo(ankleX + ankleHalfW, ankleY)
            cubicTo(
                ankleX + calfHalfW * 0.96f, (kneeY + ankleY) * 0.68f,
                kneeX + calfHalfW * 1.18f, (kneeY + ankleY) * 0.44f,
                kneeX + kneeHalfW * 0.88f, kneeY - 2f
            )
            close()
        }
        drawPath(
            path = calfPath,
            brush = Brush.horizontalGradient(
                colors = if (side < 0) listOf(SkinShadow, SkinBase, SkinLight) else listOf(SkinLight, SkinBase, SkinShadow),
                startX = kneeX - calfHalfW,
                endX = kneeX + calfHalfW
            )
        )

        // Calcetín deportivo unido al tobillo y dentro de la zapatilla
        val sockTopY = ankleY - (footY - ankleY) * 0.72f
        val shoeTopY = groundY - 12f
        drawRoundRect(
            color = ShoeMidsole,
            topLeft = Offset(ankleX - ankleHalfW * 1.02f, sockTopY),
            size = Size(ankleHalfW * 2.04f, (shoeTopY - sockTopY + 5f).coerceAtLeast(8f)),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawLine(
            color = ShortsBase,
            start = Offset(ankleX - ankleHalfW * 0.98f, sockTopY + 2.5f),
            end = Offset(ankleX + ankleHalfW * 0.98f, sockTopY + 2.5f),
            strokeWidth = 1.8f
        )

        // Muslo (piel bajo el short/malla, solapa para no dejar huecos)
        val shortsEndY = if (isFemale) (hipY + kneeY) * 0.50f else (hipY + kneeY) * 0.62f
        val exposedThighPath = Path().apply {
            moveTo(hipX - thighHalfW * 0.92f, shortsEndY - 4f)
            lineTo(kneeX - kneeHalfW * 0.94f, kneeY + 4f)
            lineTo(kneeX + kneeHalfW * 0.94f, kneeY + 4f)
            lineTo(hipX + thighHalfW * 0.92f, shortsEndY - 4f)
            close()
        }
        drawPath(path = exposedThighPath, color = SkinBase)

        // Short / Malla deportiva
        val shortsLegPath = Path().apply {
            moveTo(hipX - thighHalfW * 1.04f, hipY - 2f)
            cubicTo(
                hipX - thighHalfW * 1.10f, (hipY + shortsEndY) * 0.5f,
                hipX - thighHalfW * 0.98f, shortsEndY,
                hipX - thighHalfW * 0.96f, shortsEndY
            )
            lineTo(hipX + thighHalfW * 0.96f, shortsEndY)
            cubicTo(
                hipX + thighHalfW * 0.98f, shortsEndY,
                hipX + thighHalfW * 1.10f, (hipY + shortsEndY) * 0.5f,
                hipX + thighHalfW * 1.04f, hipY - 2f
            )
            close()
        }
        drawPath(
            path = shortsLegPath,
            brush = Brush.horizontalGradient(
                colors = listOf(ShortsBase, ShortsHighlight, ShortsBase),
                startX = hipX - thighHalfW,
                endX = hipX + thighHalfW
            )
        )
        // Ribete lateral lima en el short
        drawLine(
            color = MiProfeLime.copy(alpha = 0.72f),
            start = Offset(hipX + side * thighHalfW * 0.88f, hipY + 2f),
            end = Offset(hipX + side * thighHalfW * 0.84f, shortsEndY - 2f),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )

        // Zapatilla deportiva firme en el suelo, proporcional al tobillo
        val shoeLen = (ankleHalfW * 3.1f).coerceIn(22f, 40f)
        val shoeStartX = if (side < 0) ankleX - shoeLen * 0.68f else ankleX - shoeLen * 0.32f
        val shoePath = Path().apply {
            moveTo(shoeStartX + 2f, groundY - 3.5f)
            lineTo(shoeStartX + shoeLen - 2f, groundY - 3.5f)
            cubicTo(
                shoeStartX + shoeLen, groundY - 3.5f,
                shoeStartX + shoeLen, groundY - 11f,
                shoeStartX + shoeLen * (if (side > 0) 0.62f else 0.74f), groundY - 12f
            )
            lineTo(shoeStartX + shoeLen * (if (side < 0) 0.38f else 0.26f), groundY - 12f)
            cubicTo(
                shoeStartX, groundY - 11f,
                shoeStartX, groundY - 3.5f,
                shoeStartX + 2f, groundY - 3.5f
            )
            close()
        }
        drawPath(path = shoePath, color = Color(0xFF2B2D33))
        drawRoundRect(
            color = ShoeMidsole,
            topLeft = Offset(shoeStartX, groundY - 4f),
            size = Size(shoeLen, 4f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = MiProfeLime,
            topLeft = Offset(shoeStartX + shoeLen * 0.28f, groundY - 8.5f),
            size = Size(shoeLen * 0.44f, 2.2f),
            cornerRadius = CornerRadius(1.2f, 1.2f)
        )
    }

    // Puente de cadera del short/malla
    drawRoundRect(
        color = ShortsBase,
        topLeft = Offset(centerX - hipHalfW, hipY - 4f),
        size = Size(hipHalfW * 2f, (crotchY - hipY + 8f).coerceAtLeast(10f)),
        cornerRadius = CornerRadius(hipHalfW * 0.32f, hipHalfW * 0.32f)
    )
    drawRoundRect(
        color = MiProfeLime.copy(alpha = 0.85f),
        topLeft = Offset(centerX - hipHalfW * 0.96f, hipY - 4f),
        size = Size(hipHalfW * 1.92f, 4.5f),
        cornerRadius = CornerRadius(2.5f, 2.5f)
    )

    // 3. Cuello y trapecios
    val neckPath = Path().apply {
        moveTo(centerX - neckHalfW * 1.25f, shoulderY + 3f)
        cubicTo(
            centerX - neckHalfW * 0.95f, shoulderY - headRy * 0.25f,
            centerX - neckHalfW, headCenterY + headRy * 0.60f,
            centerX - neckHalfW * 0.92f, headCenterY + headRy * 0.40f
        )
        lineTo(centerX + neckHalfW * 0.92f, headCenterY + headRy * 0.40f)
        cubicTo(
            centerX + neckHalfW, headCenterY + headRy * 0.60f,
            centerX + neckHalfW * 0.95f, shoulderY - headRy * 0.25f,
            centerX + neckHalfW * 1.25f, shoulderY + 3f
        )
        close()
    }
    drawPath(path = neckPath, color = SkinBase)
    // Sombra suave bajo el mentón
    drawOval(
        color = SkinShadow.copy(alpha = 0.45f),
        topLeft = Offset(centerX - neckHalfW * 0.96f, headCenterY + headRy * 0.64f),
        size = Size(neckHalfW * 1.92f, headRy * 0.42f)
    )

    // 4. Brazo izquierdo (integrado al hombro, fuera de la cadera, con reloj deportivo)
    val bodyOutW = maxOf(shoulderHalfW, waistHalfW, hipHalfW)
    val leftShoulder = Offset(centerX - shoulderHalfW * 0.88f, shoulderY + 8f)
    val leftElbow = Offset(
        (centerX - bodyOutW - upperArmW * 0.56f).coerceAtLeast(18f),
        (shoulderY + hipY) * 0.56f
    )
    val leftWrist = Offset(
        (leftElbow.x - forearmW * 0.18f).coerceAtLeast(16f),
        hipY + 12f
    )
    drawLimbCapsule(leftShoulder, leftElbow, upperArmW * 0.96f, forearmW * 0.98f, SkinBase, SkinShadow)
    drawLimbCapsule(leftElbow, leftWrist, forearmW * 0.98f, forearmW * 0.78f, SkinBase, SkinShadow)
    drawRoundRect(
        color = ShortsBase,
        topLeft = Offset(leftWrist.x - forearmW * 0.44f, leftWrist.y - 4f),
        size = Size(forearmW * 0.88f, 6f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawCircle(color = MiProfeLime, radius = 1.8f, center = Offset(leftWrist.x, leftWrist.y - 1f))
    drawOval(
        color = SkinBase,
        topLeft = Offset(leftWrist.x - forearmW * 0.42f, leftWrist.y + 1f),
        size = Size(forearmW * 0.84f, forearmW * 1.04f)
    )

    // 5. Brazo derecho (siempre separado del torso; en curl horizontal visible si lleva mancuerna)
    val rightShoulder = Offset(centerX + shoulderHalfW * 0.88f, shoulderY + 8f)
    val holdsDumbbell = isAthletic || isMuscular || isCardio
    val curlLift = if (holdsDumbbell) breath * 10f else breath * 4f
    val rightElbow = Offset(
        (centerX + bodyOutW + upperArmW * 0.62f).coerceAtMost(w - 28f),
        (shoulderY + hipY) * 0.56f
    )
    val rightWrist = if (holdsDumbbell) {
        Offset((rightElbow.x + forearmW * 0.95f).coerceAtMost(w - 24f), chestY + 6f + (hipY - chestY) * 0.36f - curlLift)
    } else {
        Offset((rightElbow.x + forearmW * 0.18f).coerceAtMost(w - 16f), hipY + 12f)
    }
    drawLimbCapsule(rightShoulder, rightElbow, upperArmW * 0.98f, forearmW * 0.98f, SkinBase, SkinShadow)
    drawLimbCapsule(rightElbow, rightWrist, forearmW * 0.98f, forearmW * 0.78f, SkinBase, SkinShadow)

    if (holdsDumbbell) {
        val gripHalf = 12f + athleticTone * 2.5f
        val barY = rightWrist.y
        drawLine(
            color = DumbbellMetal,
            start = Offset(rightWrist.x - gripHalf, barY),
            end = Offset(rightWrist.x + gripHalf, barY),
            strokeWidth = 4.6f,
            cap = StrokeCap.Round
        )
        for (endSide in listOf(-1f, 1f)) {
            val px = rightWrist.x + endSide * gripHalf
            drawRoundRect(
                color = PlateDark,
                topLeft = Offset(px - 4.5f, barY - 9.5f),
                size = Size(9f, 19f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = PlateAccent,
                topLeft = Offset(px - 2.5f, barY - 7.5f),
                size = Size(5f, 15f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawLine(
                color = MiProfeLime.copy(alpha = 0.85f),
                start = Offset(px, barY - 5f),
                end = Offset(px, barY + 5f),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = SkinBase, radius = forearmW * 0.48f, center = rightWrist)
    } else {
        drawOval(
            color = SkinBase,
            topLeft = Offset(rightWrist.x - forearmW * 0.42f, rightWrist.y + 1f),
            size = Size(forearmW * 0.84f, forearmW * 1.04f)
        )
    }

    // 6. Torso contorneado (hombros → pecho → cintura → cadera, redondeado con el peso real)
    val torsoBottom = hipY + 2f
    val torsoH = torsoBottom - shoulderY
    val torsoPath = Path().apply {
        moveTo(centerX - shoulderHalfW, shoulderY + 4f)
        // Hombro izquierdo → cuello
        quadraticTo(
            centerX - shoulderHalfW * 0.62f, shoulderY - 6f,
            centerX - neckHalfW * 1.15f, shoulderY - 2f
        )
        // Escote (más amplio y suave en mujer)
        quadraticTo(
            centerX, shoulderY + (if (isFemale) 14f else 10f),
            centerX + neckHalfW * 1.15f, shoulderY - 2f
        )
        // Cuello → hombro derecho
        quadraticTo(
            centerX + shoulderHalfW * 0.62f, shoulderY - 6f,
            centerX + shoulderHalfW, shoulderY + 4f
        )
        // Costado derecho: pecho → cintura (+volumen/peso) → cadera
        cubicTo(
            centerX + chestHalfW * 1.02f, chestY,
            centerX + waistHalfW * 1.02f, waistY - torsoH * 0.08f,
            centerX + waistHalfW, waistY
        )
        cubicTo(
            centerX + waistHalfW * 1.03f, waistY + torsoH * 0.14f,
            centerX + hipHalfW * 1.02f, torsoBottom - torsoH * 0.10f,
            centerX + hipHalfW * 0.96f, torsoBottom
        )
        // Dobladillo inferior curvo (acompaña el abdomen con sobrepeso)
        quadraticTo(
            centerX, torsoBottom + softness * 9f,
            centerX - hipHalfW * 0.96f, torsoBottom
        )
        // Costado izquierdo
        cubicTo(
            centerX - hipHalfW * 1.02f, torsoBottom - torsoH * 0.10f,
            centerX - waistHalfW * 1.03f, waistY + torsoH * 0.14f,
            centerX - waistHalfW, waistY
        )
        cubicTo(
            centerX - waistHalfW * 1.02f, waistY - torsoH * 0.08f,
            centerX - chestHalfW * 1.02f, chestY,
            centerX - shoulderHalfW, shoulderY + 4f
        )
        close()
    }
    drawPath(
        path = torsoPath,
        brush = Brush.verticalGradient(
            colors = listOf(ShirtHighlight, MiProfeBlue, ShirtDark),
            startY = shoulderY - 4f,
            endY = torsoBottom + 8f
        )
    )

    // Mangas cortas integradas siguiendo el eje hombro → codo (sin círculos flotantes)
    for ((sh, el) in listOf(leftShoulder to leftElbow, rightShoulder to rightElbow)) {
        val sleeveEnd = Offset(sh.x + (el.x - sh.x) * 0.44f, sh.y + (el.y - sh.y) * 0.44f)
        drawLimbCapsule(sh, sleeveEnd, upperArmW * 1.08f, upperArmW * 1.06f, MiProfeBlue, ShirtDark)
    }

    // Detalle deportivo en la camiseta: franja lima + costura sutil de pecho/cintura
    val stripeY = chestY + 2f
    drawLine(
        color = MiProfeLime,
        start = Offset(centerX - chestHalfW * 0.62f, stripeY),
        end = Offset(centerX + chestHalfW * 0.62f, stripeY),
        strokeWidth = 3.6f,
        cap = StrokeCap.Round
    )
    if (athleticTone > 0.35f) {
        val defAlpha = (athleticTone * 0.28f).coerceAtMost(0.28f)
        // Sombra sutil pectoral / contorno atlético
        drawLine(
            color = Color.Black.copy(alpha = defAlpha),
            start = Offset(centerX - chestHalfW * 0.44f, chestY + torsoH * 0.16f),
            end = Offset(centerX - chestHalfW * 0.08f, chestY + torsoH * 0.19f),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.Black.copy(alpha = defAlpha),
            start = Offset(centerX + chestHalfW * 0.08f, chestY + torsoH * 0.19f),
            end = Offset(centerX + chestHalfW * 0.44f, chestY + torsoH * 0.16f),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
        // Línea central abdominal suave
        drawLine(
            color = Color.Black.copy(alpha = defAlpha * 0.65f),
            start = Offset(centerX, chestY + torsoH * 0.24f),
            end = Offset(centerX, waistY + torsoH * 0.12f),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round
        )
    } else if (softness > 0.28f) {
        // Pliegue curvo natural del abdomen en complexión estándar con sobrepeso
        val bellyAlpha = ((softness - 0.25f) * 0.24f).coerceAtMost(0.22f)
        drawArc(
            color = Color.Black.copy(alpha = bellyAlpha),
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(centerX - waistHalfW * 0.62f, waistY - 4f),
            size = Size(waistHalfW * 1.24f, torsoH * 0.34f),
            style = Stroke(width = 2f, cap = StrokeCap.Round)
        )
    }

    // 7. Orejas
    val earRy = headRy * 0.24f
    val earRx = headRx * 0.15f
    for (side in listOf(-1f, 1f)) {
        drawOval(
            color = SkinBase,
            topLeft = Offset(centerX + side * headRx * 0.94f - earRx, headCenterY - earRy * 0.6f),
            size = Size(earRx * 2f, earRy * 2f)
        )
    }

    // 8. Cabeza (ovalada/mandíbula suave en mujer; mejillas más llenas con peso)
    drawOval(
        color = SkinBase,
        topLeft = Offset(centerX - headRx, headCenterY - headRy),
        size = Size(headRx * 2f, headRy * 2f)
    )
    // Ligero brillo superior en la piel
    drawOval(
        color = SkinLight.copy(alpha = 0.38f),
        topLeft = Offset(centerX - headRx * 0.68f, headCenterY - headRy * 0.72f),
        size = Size(headRx * 1.36f, headRy * 0.96f)
    )
    // Rubor suave en mejillas
    for (side in listOf(-1f, 1f)) {
        drawOval(
            color = CheekTint.copy(alpha = if (isFemale) 0.26f else 0.12f),
            topLeft = Offset(centerX + side * headRx * 0.42f - headRx * 0.20f, headCenterY + headRy * 0.08f),
            size = Size(headRx * 0.40f, headRy * 0.22f)
        )
    }

    // 9. Cabello superior bien asentado sobre la cabeza (diferenciado Mujer vs Hombre + canas y entradas)
    if (isFemale) {
        val crownPath = Path().apply {
            moveTo(centerX - headRx * 1.12f, headCenterY + headRy * 0.28f)
            cubicTo(
                centerX - headRx * 1.18f, headCenterY - headRy * 1.12f,
                centerX + headRx * 1.18f, headCenterY - headRy * 1.12f,
                centerX + headRx * 1.12f, headCenterY + headRy * 0.28f
            )
            cubicTo(
                centerX + headRx * 0.96f, headCenterY - headRy * 0.42f,
                centerX + headRx * 0.40f, headCenterY - headRy * 0.56f,
                centerX - headRx * 0.12f, headCenterY - headRy * 0.34f
            )
            cubicTo(
                centerX - headRx * 0.56f, headCenterY - headRy * 0.50f,
                centerX - headRx * 0.96f, headCenterY - headRy * 0.36f,
                centerX - headRx * 1.12f, headCenterY + headRy * 0.28f
            )
            close()
        }
        drawPath(path = crownPath, color = hairColor)
        drawArc(
            color = hairShade.copy(alpha = 0.55f),
            startAngle = 210f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(centerX - headRx * 0.72f, headCenterY - headRy * 0.88f),
            size = Size(headRx * 1.44f, headRy * 0.68f),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )
    } else {
        val topDrop = recede * headRy * 0.38f
        val maleHairPath = Path().apply {
            moveTo(centerX - headRx * 1.00f, headCenterY - headRy * 0.02f)
            cubicTo(
                centerX - headRx * 1.08f, headCenterY - headRy * 1.02f + topDrop,
                centerX - headRx * 0.40f, headCenterY - headRy * 1.18f + topDrop,
                centerX + headRx * 0.32f, headCenterY - headRy * 1.12f + topDrop
            )
            cubicTo(
                centerX + headRx * 1.00f, headCenterY - headRy * 1.06f + topDrop,
                centerX + headRx * 1.08f, headCenterY - headRy * 0.58f + topDrop,
                centerX + headRx * 1.00f, headCenterY - headRy * 0.02f
            )
            cubicTo(
                centerX + headRx * 0.84f, headCenterY - headRy * 0.48f + topDrop,
                centerX - headRx * 0.84f, headCenterY - headRy * 0.48f + topDrop,
                centerX - headRx * 1.00f, headCenterY - headRy * 0.02f
            )
            close()
        }
        drawPath(path = maleHairPath, color = hairColor)
        if (recede < 0.6f) {
            drawArc(
                color = hairShade.copy(alpha = 0.50f),
                startAngle = 215f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(centerX - headRx * 0.58f, headCenterY - headRy * 0.96f + topDrop),
                size = Size(headRx * 1.16f, headRy * 0.48f),
                style = Stroke(width = 2f, cap = StrokeCap.Round)
            )
        }
    }

    // Cinta deportiva lima fina en perfil Atlético (deja ver cabello, canas y entradas)
    if (isAthletic) {
        drawRoundRect(
            color = MiProfeLime,
            topLeft = Offset(centerX - headRx * 0.96f, headCenterY - headRy * 0.44f),
            size = Size(headRx * 1.92f, headRy * 0.14f),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }

    // 10. Cejas, ojos con brillo, pestañas sutiles (mujer), nariz y sonrisa
    val browY = headCenterY - headRy * 0.16f
    val browStroke = if (isFemale) 1.9f else 2.6f
    for (side in listOf(-1f, 1f)) {
        val bx = centerX + side * headRx * 0.34f
        drawLine(
            color = hairColor,
            start = Offset(bx - headRx * 0.16f, browY + (if (isFemale) 1.2f else 0.4f)),
            end = Offset(bx + headRx * 0.16f, browY + (if (isFemale && side > 0) 1.2f else 0f)),
            strokeWidth = browStroke,
            cap = StrokeCap.Round
        )
        val eyeX = centerX + side * headRx * 0.33f
        val eyeY = headCenterY + headRy * 0.02f
        val eyeR = (2.7f + youth * 0.6f)
        if (isFemale) {
            // Arco de pestaña superior
            drawArc(
                color = MiProfeOnLime,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(eyeX - eyeR * 1.45f, eyeY - eyeR * 1.45f),
                size = Size(eyeR * 2.9f, eyeR * 2.1f),
                style = Stroke(width = 1.6f, cap = StrokeCap.Round)
            )
        }
        drawCircle(color = MiProfeOnLime, radius = eyeR, center = Offset(eyeX, eyeY))
        drawCircle(color = Color.White, radius = eyeR * 0.36f, center = Offset(eyeX - eyeR * 0.32f, eyeY - eyeR * 0.32f))
    }

    // Nariz minimalista
    drawArc(
        color = SkinShadow,
        startAngle = 30f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(centerX - headRx * 0.12f, headCenterY + headRy * 0.14f),
        size = Size(headRx * 0.24f, headRy * 0.16f),
        style = Stroke(width = 1.7f, cap = StrokeCap.Round)
    )

    // Sonrisa
    drawArc(
        color = if (isFemale) Color(0xFFB35C5C) else MiProfeOnLime,
        startAngle = 18f,
        sweepAngle = 144f,
        useCenter = false,
        topLeft = Offset(centerX - headRx * 0.28f, headCenterY + headRy * 0.26f),
        size = Size(headRx * 0.56f, headRy * 0.30f),
        style = Stroke(width = 2.1f, cap = StrokeCap.Round)
    )

    // Arrugas y líneas de expresión a partir de ~38 años
    if (wrinkles > 0.02f) {
        val ink = WrinkleInk.copy(alpha = 0.55f * wrinkles)
        drawLine(
            ink,
            Offset(centerX - headRx * 0.34f, headCenterY - headRy * 0.34f),
            Offset(centerX + headRx * 0.34f, headCenterY - headRy * 0.34f),
            1.4f,
            StrokeCap.Round
        )
        for (s in listOf(-1f, 1f)) {
            drawLine(ink, Offset(centerX + s * headRx * 0.54f, headCenterY - headRy * 0.04f), Offset(centerX + s * headRx * 0.72f, headCenterY - headRy * 0.14f), 1.6f, StrokeCap.Round)
            drawLine(ink, Offset(centerX + s * headRx * 0.54f, headCenterY + headRy * 0.06f), Offset(centerX + s * headRx * 0.74f, headCenterY + headRy * 0.08f), 1.6f, StrokeCap.Round)
            drawLine(ink, Offset(centerX + s * headRx * 0.40f, headCenterY + headRy * 0.28f), Offset(centerX + s * headRx * 0.52f, headCenterY + headRy * 0.54f), 1.6f, StrokeCap.Round)
        }
    }
}

/** Dibuja un segmento de extremidad contorneado (más ancho en la base y más estrecho en la articulación). */
private fun DrawScope.drawLimbCapsule(
    start: Offset,
    end: Offset,
    startWidth: Float,
    endWidth: Float,
    fillColor: Color,
    shadowColor: Color
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val r1 = startWidth * 0.5f
    val r2 = endWidth * 0.5f

    val path = Path().apply {
        moveTo(start.x + nx * r1, start.y + ny * r1)
        lineTo(end.x + nx * r2, end.y + ny * r2)
        lineTo(end.x - nx * r2, end.y - ny * r2)
        lineTo(start.x - nx * r1, start.y - ny * r1)
        close()
    }
    drawPath(path = path, color = fillColor)
    drawCircle(color = fillColor, radius = r1, center = start)
    drawCircle(color = fillColor, radius = r2, center = end)
    // Sombra sutil en un borde para dar volumen
    drawLine(
        color = shadowColor.copy(alpha = 0.28f),
        start = Offset(start.x + nx * r1 * 0.72f, start.y + ny * r1 * 0.72f),
        end = Offset(end.x + nx * r2 * 0.72f, end.y + ny * r2 * 0.72f),
        strokeWidth = (minOf(startWidth, endWidth) * 0.20f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )
}

@Composable
private fun AvatarPhotoCircle(
    photoBitmap: ImageBitmap?,
    sizeDp: Int
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .border(2.dp, MiProfeLime.copy(alpha = 0.85f), CircleShape)
            .padding(2.dp)
            .clip(CircleShape)
            .background(Color(0xFF232325))
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = "Foto de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MiProfeLime,
                modifier = Modifier.size((sizeDp * 0.48f).dp)
            )
        }
    }
}

@Composable
private fun AvatarMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MiProfeMono),
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFA1A1A6),
            maxLines = 1
        )
    }
}
