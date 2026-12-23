package com.miprofe.app.ui.components

import com.miprofe.app.ui.theme.MiProfeStage
import android.graphics.BitmapFactory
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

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

/** El personaje de una cuenta que solo guardó `genero_cuerpo`, tal como se veía. */
fun legacyAvatarStyle(generoCuerpo: String): AvatarStyle {
    val (base, athletic) = parseBodyStyle(generoCuerpo)
    return AvatarStyle(figura = base, pelo = if (base == "femenino") "largo" else "corto", colorPelo = "", atletico = athletic)
}

/**
 * Etiqueta legible del estilo de personaje para subtítulos y chips.
 */
fun bodyStyleLabel(style: AvatarStyle): String {
    val figure = when (style.figura) {
        "femenino" -> "Mujer"
        "neutro" -> "Neutro"
        else -> "Hombre"
    }
    return if (style.atletico) "$figure · Atlético" else "$figure · Estándar"
}

/**
 * Personaje ilustrado que responde de forma continua a las medidas del usuario:
 * - Peso (IMC sin zona muerta ni tope temprano): escala hombros, pecho, brazos, antebrazos,
 *   cintura, abdomen, cadera, muslos, pantorrillas, cuello, rostro y postura de apoyo.
 * - Edad: proporciones juveniles, canas, entradas (en hombre), arrugas y leve encorvamiento.
 * - Estatura: altura total de la figura.
 * - Estilo: Hombre / Mujer con rasgos y cabello propios, combinables con complexión Atlética.
 */
@Composable
fun DynamicGymAvatar(
    pesoKg: Float?,
    estaturaCm: Int?,
    generoCuerpo: String,
    avatar: AvatarStyle?,
    figuraFija: Boolean,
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
    // Con figura fija, el dibujo tampoco usa las medidas.
    val peso = pesoKg.takeUnless { figuraFija } ?: 72f
    val estatura = estaturaCm.takeUnless { figuraFija } ?: 172
    val years = edad ?: 25
    val bmi = bmiOf(peso, estatura)

    val stageLabel = when {
        years < 30 -> "Joven"
        years < 45 -> "Adulto"
        years < 60 -> "Maduro"
        else -> "Senior"
    }

    val style = avatar ?: legacyAvatarStyle(generoCuerpo)
    val isAthletic = style.atletico
    val fem = when (style.figura) {
        "femenino" -> 1f
        // Un "neutro" de antes de las opciones se sigue viendo como se veía.
        "neutro" -> if (avatar == null) 0f else 0.5f
        else -> 0f
    }
    val isMuscular = isAthletic || objetivo == "hipertrofia" || objetivo == "fuerza_maxima" || objetivo == "fuerza"
    val isCardio = objetivo == "perdida_grasa" || objetivo == "acondicionamiento_funcional" || objetivo == "funcional"

    val spec = tween<Float>(durationMillis = 160, easing = EmilEaseOut)
    val heightFactor by animateFloatAsState(heightFactorOf(estatura), spec, label = "avatar_height")
    // Escalado continuo en todo el rango (42-135 kg) sin zona muerta ni tope en ~98 kg.
    val massTarget = massOf(bmi)
    val softnessTarget = softnessOf(bmi, isAthletic)
    val athleticTarget = when {
        isAthletic -> 1f
        isMuscular -> 0.55f
        else -> 0f
    }
    val mass by animateFloatAsState(massTarget, spec, label = "avatar_mass")
    val softness by animateFloatAsState(softnessTarget, spec, label = "avatar_softness")
    val athleticTone by animateFloatAsState(athleticTarget, spec, label = "avatar_athletic")
    val ageF by animateFloatAsState(ageFactorOf(years), spec, label = "avatar_age")

    val infinite = rememberInfiniteTransition(label = "avatar_idle")
    val reduceMotion = rememberReduceMotion()
    val breathAnim = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_breath"
    )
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
                                text = subtitle ?: listOf(bodyStyleLabel(style), GymCatalogs.objetivoLabel(objetivo))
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
                        if (isAthletic) {
                            Text(
                                text = "Atlético",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1A6),
                                maxLines = 1
                            )
                        }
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
                    // Se lee aquí para que la respiración solo vuelva a dibujar, sin recomponer.
                    val breath = if (reduceMotion) 0f else breathAnim.value
                    drawGymCharacter(
                        AvatarPose(
                            heightFactor = heightFactor,
                            mass = mass,
                            softness = softness,
                            tone = athleticTone,
                            ageF = ageF,
                            fem = fem,
                            style = style,
                            isAthletic = isAthletic,
                            stance = if (isMuscular || isCardio) Stance.MANCUERNA else Stance.LIBRE,
                            breath = breath
                        ),
                        breath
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
                            Triple("Edad", edad?.toString() ?: "—", Color.White)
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

private fun bmiOf(kg: Float, cm: Int) = kg / (cm / 100f).pow(2).coerceAtLeast(1f)
private fun heightFactorOf(cm: Int) = ((cm - 140) / 70f).coerceIn(0f, 1f)
private fun massOf(bmi: Float) = ((bmi - 14f) / 28f).coerceIn(0f, 1.35f)
private fun softnessOf(bmi: Float, athletic: Boolean) =
    ((bmi - 19f) / 22f).coerceIn(0f, 1.25f) * (if (athletic) 0.30f else 1f)
private fun ageFactorOf(years: Int) = ((years - 15) / 55f).coerceIn(0f, 1f)

/**
 * El personaje solo, con la complexión media: para acompañar mensajes, sin usar las medidas de nadie.
 */
@Composable
fun AvatarFigure(
    style: AvatarStyle,
    stance: Stance,
    modifier: Modifier = Modifier,
    angles: FloatArray? = null,
    eyesClosed: Boolean = false,
    mouthOpen: Boolean = false,
    tilt: Float? = null,
    plates: Int = 4
) {
    val reduceMotion = rememberReduceMotion()
    val breathAnim = rememberInfiniteTransition(label = "figure_idle").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "figure_breath"
    )
    val bmi = bmiOf(72f, 172)
    Canvas(modifier = modifier) {
        val breath = if (reduceMotion) 0f else breathAnim.value
        drawGymCharacter(
            AvatarPose(
                heightFactor = heightFactorOf(172),
                mass = massOf(bmi),
                softness = softnessOf(bmi, style.atletico),
                tone = if (style.atletico) 1f else 0f,
                ageF = ageFactorOf(25),
                fem = when (style.figura) {
                    "femenino" -> 1f
                    "neutro" -> 0.5f
                    else -> 0f
                },
                style = style,
                isAthletic = style.atletico,
                stance = stance,
                breath = breath,
                override = angles,
                eyesClosed = eyesClosed,
                mouthOpen = mouthOpen,
                tilt = tilt,
                plates = plates
            ),
            breath
        )
    }
}

private fun DrawScope.drawGymCharacter(p: AvatarPose, breath: Float) {
    // El cuadro de diseño se ajusta entero al lienzo, sin deformarse.
    val fit = minOf(size.width / AvatarBoxWidth, size.height / AvatarBoxHeight)
    withTransform({
        translate((size.width - AvatarBoxWidth * fit) / 2f, (size.height - AvatarBoxHeight * fit) / 2f)
        scale(fit, fit, Offset.Zero)
        translate(-AvatarBoxLeft, -AvatarBoxTop)
    }) {
        drawAvatarShadow(p)
        drawAvatarLegs(p)
        translate(top = -p.u(0.006f) * breath) {
            rotate(p.headTilt, p.headPivot) { drawAvatarBackHair(p) }
            drawAvatarNeck(p)
            drawAvatarTorso(p)
            drawAvatarArms(p)
            rotate(p.headTilt, p.headPivot) {
                drawAvatarHead(p)
                drawAvatarFace(p)
                drawAvatarTopHair(p)
            }
        }
    }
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
