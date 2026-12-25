package com.miprofe.app.ui.components

import com.miprofe.app.domain.model.User
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import kotlin.math.sin
import kotlin.math.cos
import com.miprofe.app.domain.catalog.Medida
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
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
 * El personaje guardado; quien no ha armado el suyo tiene peinado y colores propios, sin guardarlos.
 * Los neutros de antes se dibujan con la figura de hombre, como se veían.
 */
fun shownAvatar(saved: AvatarStyle?, generoCuerpo: String, id: String): AvatarStyle {
    // El registro guarda el estilo por defecto: eso tampoco es un personaje armado.
    if (saved != null && saved != AvatarStyle()) return saved
    val base = saved ?: legacyAvatarStyle(generoCuerpo).let { if (it.figura == "neutro") it.copy(figura = "masculino") else it }
    return base.variedFor(id)
}

fun ownAvatar(user: User) = shownAvatar(user.avatar, user.generoCuerpo, user.id)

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
    stageHeight: Dp = 232.dp,
    /** Solo la figura, sin tarjeta ni foto. */
    bare: Boolean = false,
    /** Para medirse: pose libre, más cerca y con la cinta donde diga [cinta]. */
    medir: Boolean = false,
    cinta: Medida? = null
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
    val figure: @Composable (Modifier) -> Unit = { canvas ->
        Canvas(modifier = canvas) {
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
                    stance = if (!medir && (isMuscular || isCardio)) Stance.MANCUERNA else Stance.LIBRE,
                    breath = breath
                ),
                breath,
                medir,
                cinta
            )
        }
    }
    if (bare) {
        figure(modifier.height(stageHeight).then(if (medir) Modifier.clipToBounds() else Modifier))
        return
    }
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

            figure(
                Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1C1F))
            )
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
    plates: Int = 4,
    move: Move = Move()
) {
    val reduceMotion = rememberReduceMotion()
    val breathAnim = rememberInfiniteTransition(label = "figure_idle").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "figure_breath"
    )
    Canvas(modifier = modifier) {
        val breath = if (reduceMotion) 0f else breathAnim.value
        drawGymCharacter(averagePose(style, stance, breath, angles, eyesClosed, mouthOpen, tilt, plates, move), breath)
    }
}

/** La figura con la complexión media, sin las medidas de nadie. */
private fun averagePose(
    style: AvatarStyle,
    stance: Stance,
    breath: Float = 0f,
    angles: FloatArray? = null,
    eyesClosed: Boolean = false,
    mouthOpen: Boolean = false,
    tilt: Float? = null,
    plates: Int = 4,
    move: Move = Move()
) = AvatarPose(
    heightFactor = heightFactorOf(172),
    mass = massOf(bmiOf(72f, 172)),
    softness = softnessOf(bmiOf(72f, 172), style.atletico),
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
    plates = plates,
    move = move
)

/** La cabeza, en unidades del cuadro de la figura. */
internal val HeadCrop = Rect(Offset(76.5f, 28f), Size(87f, 87f))

/** Un recorte quieto del personaje, para caras y opciones: solo se redibuja si cambia el estilo. */
@Composable
internal fun AvatarStill(style: AvatarStyle, crop: Rect?, modifier: Modifier = Modifier, stance: Stance = Stance.LIBRE) {
    Canvas(modifier = modifier.graphicsLayer()) {
        drawGymCharacter(averagePose(style, stance), 0f, crop = crop)
    }
}

private fun DrawScope.drawGymCharacter(
    p: AvatarPose,
    breath: Float,
    close: Boolean = false,
    tape: Medida? = null,
    crop: Rect? = null
) {
    // El cuadro de diseño se ajusta entero al lienzo, sin deformarse.
    // Para medirse se encuadra de la cabeza a los muslos.
    val width = crop?.width ?: if (close) p.u(.62f) else AvatarBoxWidth
    val height = crop?.height ?: if (close) p.u(.76f) else AvatarBoxHeight
    val left = crop?.left ?: if (close) p.centerX - width / 2f else AvatarBoxLeft
    val top = crop?.top ?: if (close) p.y(1.07f) else AvatarBoxTop
    val fit = minOf(size.width / width, size.height / height)
    withTransform({
        translate((size.width - width * fit) / 2f, (size.height - height * fit) / 2f)
        scale(fit, fit, Offset.Zero)
        translate(-left, -top)
    }) {
        drawAvatarShadow(p)
        val rope = p.stance == Stance.CUERDA
        if (rope) drawRope(p, inFront = false)
        translate(top = -p.u(.05f) * p.move.sube) {
            drawAvatarLegs(p)
            translate(top = drop(p) - p.u(0.006f) * breath) {
                if (p.stance == Stance.SENTADILLA) drawBackBar(p)
                rotate(p.headTilt, p.headPivot) { drawAvatarBackHair(p) }
                drawAvatarNeck(p)
                drawAvatarTorso(p)
                drawAvatarArms(p)
                rotate(p.headTilt, p.headPivot) {
                    drawAvatarHead(p)
                    drawAvatarFace(p)
                    drawAvatarTopHair(p)
                }
                if (tape != null) drawTape(p, tape)
            }
        }
        if (rope) drawRope(p, inFront = true)
    }
}

/** La cinta métrica alrededor de la parte que se mide, sobre las mismas alturas de la figura. */
private fun DrawScope.drawTape(p: AvatarPose, tape: Medida) = with(p) {
    fun band(center: Offset, rx: Float, ry: Float, degrees: Float = 0f) = rotate(degrees, center) {
        val at = Offset(center.x - rx, center.y - ry)
        val box = Size(rx * 2, ry * 2)
        drawOval(Color.White, at, box, style = Stroke(4.2f))
        drawOval(Color(0xFF171717), at, box, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 1.5f))))
    }
    when (tape) {
        Medida.BRAZO -> {
            // El brazo izquierdo de la pantalla, a media altura entre hombro y codo.
            val degrees = angles[0] + mass * 9f + softness * 4f
            val r = Math.toRadians(degrees.toDouble())
            val shoulder = Offset(centerX - u(shoulderF - .026f - mass * .006f), y(.765f))
            band(shoulder + Offset(-sin(r).toFloat(), cos(r).toFloat()) * u(.075f), u(upperArmF * 1.35f), 2.8f, degrees)
        }
        Medida.PECHO -> band(Offset(centerX, y(.71f)), u(shoulderF * .9f), 5f)
        Medida.CINTURA -> band(Offset(centerX, y(.60f)), u(waistF * 1.06f), 4f)
        Medida.ABDOMEN -> band(Offset(centerX, y(.55f)), u((waistF + hipF) / 2f * 1.08f + softness * .018f), 4f)
        Medida.PIERNA -> band(Offset(centerX - u(hipF * .5f + .008f), y(.40f)), u(thighF * 1.12f), 3f)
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
