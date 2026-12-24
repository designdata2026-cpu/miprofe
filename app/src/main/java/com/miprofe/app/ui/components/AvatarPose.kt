package com.miprofe.app.ui.components

import com.miprofe.app.ui.theme.GearLime
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeBlue
import kotlin.math.hypot

internal class SkinTone(
    val key: String, val label: String, val light: Color, val base: Color, val shadow: Color, val ink: Color,
    val blush: Color, val blushMale: Float, val blushFemale: Float, val lip: Color
)
internal class HairTone(val key: String, val label: String, val color: Color, val shine: Color)
internal class ShirtTone(val key: String, val label: String, val base: Color, val dark: Color, val light: Color)
internal class PantsTone(val key: String, val label: String, val base: Color, val light: Color)
internal class ShoeTone(val key: String, val label: String, val color: Color)

private fun skin(
    key: String, label: String, light: Long, base: Long, shadow: Long, ink: Long,
    blush: Long, male: Float, female: Float, lip: Long
) = SkinTone(key, label, Color(light), Color(base), Color(shadow), Color(ink), Color(blush), male, female, Color(lip))

// En las pieles oscuras el rubor es un ladrillo cálido y suave: el rojo claro se veía como una mancha.
internal val SkinTones = listOf(
    skin("clara", "Clara", 0xFFFBE3D3, 0xFFF6D0B8, 0xFFE0AB8E, 0xFFA87860, 0xFFF08C7C, .34f, .60f, 0xFFB34F4A),
    skin("rosada", "Rosada", 0xFFFBDDD3, 0xFFF1C2B3, 0xFFD89A89, 0xFF9A6054, 0xFFE97E74, .34f, .58f, 0xFFAE4746),
    skin("media", "Media", 0xFFF6CFB0, 0xFFEDBC96, 0xFFD69B72, 0xFF9C6B4E, 0xFFE5836A, .34f, .56f, 0xFFA8463F),
    skin("dorada", "Dorada", 0xFFEEC493, 0xFFE0AC75, 0xFFC08850, 0xFF855830, 0xFFD97B55, .32f, .50f, 0xFFA04836),
    skin("trigueña", "Trigueña", 0xFFE0AE85, 0xFFCE9568, 0xFFAF764C, 0xFF7C5034, 0xFFCB6E4C, .30f, .46f, 0xFF963F33),
    skin("canela", "Canela", 0xFFCE996C, 0xFFBA8053, 0xFF996138, 0xFF6A4125, 0xFFBE6244, .26f, .40f, 0xFF8A352C),
    skin("morena", "Morena", 0xFFBC845C, 0xFFA66C45, 0xFF87522F, 0xFF5E3720, 0xFFB45C40, .22f, .34f, 0xFF7B2C27),
    skin("oscura", "Oscura", 0xFF956446, 0xFF7E4F35, 0xFF613A25, 0xFF432516, 0xFF9A5540, .18f, .32f, 0xFFB8695B),
    skin("profunda", "Profunda", 0xFF74493A, 0xFF5B3729, 0xFF43271C, 0xFF26140E, 0xFF85483A, .16f, .30f, 0xFFA65C52)
)
internal val HairColors = listOf(
    HairTone("negro", "Negro", Color(0xFF231F20), Color(0xFF3E3A3C)),
    HairTone("castaño", "Castaño", Color(0xFF5A3A24), Color(0xFF7D5638)),
    HairTone("rubio", "Rubio", Color(0xFFC99A4B), Color(0xFFE6C27C)),
    HairTone("rojo", "Rojo", Color(0xFF8E3B22), Color(0xFFB8583A)),
    HairTone("gris", "Gris", Color(0xFFC0C7D2), Color(0xFFDDE2EA)),
    HairTone("miel", "Miel", Color(0xFFA06C34), Color(0xFFC69556)),
    HairTone("cobrizo", "Cobrizo", Color(0xFFB4531F), Color(0xFFDB7B42)),
    HairTone("azul", "Azul", Color(0xFF2447B8), Color(0xFF5F80E6)),
    HairTone("rosado", "Rosado", Color(0xFFC93F78), Color(0xFFEC82AC))
)
internal val ShirtColors = listOf(
    ShirtTone("azul", "Azul", MiProfeBlue, Color(0xFF0047B3), Color(0xFF2B82FF)),
    ShirtTone("morado", "Morado", Color(0xFF7446D8), Color(0xFF4F2AA0), Color(0xFF9169EC)),
    ShirtTone("naranja", "Naranja", Color(0xFFE8710A), Color(0xFFAD5200), Color(0xFFFF9433)),
    ShirtTone("gris", "Gris", Color(0xFF6B7280), Color(0xFF444A55), Color(0xFF8B93A1)),
    ShirtTone("rojo", "Rojo", Color(0xFFD22F3B), Color(0xFF981B26), Color(0xFFEC5D66)),
    ShirtTone("turquesa", "Turquesa", Color(0xFF0C8D99), Color(0xFF07616A), Color(0xFF35B4BF)),
    ShirtTone("negro", "Negro", Color(0xFF33353C), Color(0xFF1C1D21), Color(0xFF565963))
)

internal val PantsColors = listOf(
    PantsTone("negro", "Negro", Color(0xFF25262B), Color(0xFF3A3C43)),
    PantsTone("gris", "Gris", Color(0xFF5A606C), Color(0xFF747B88)),
    PantsTone("noche", "Azul noche", Color(0xFF1D2B4F), Color(0xFF33447A)),
    PantsTone("vino", "Vino", Color(0xFF5E1F33), Color(0xFF7F3149)),
    PantsTone("arena", "Arena", Color(0xFFA08A66), Color(0xFFBDA784))
)
internal val ShoeColors = listOf(
    ShoeTone("negro", "Negro", Color(0xFF34363D)),
    ShoeTone("blanco", "Blanco", Color(0xFFE9EAEE)),
    ShoeTone("lima", "Lima", GearLime),
    ShoeTone("rojo", "Rojo", Color(0xFFC8323D)),
    ShoeTone("azul", "Azul", Color(0xFF1F5FD0))
)

internal val FaceInk = Color(0xFF171717)
/** Negro neutro de la correa del reloj, los audífonos y los guantes. */
internal val GearDark = Color(0xFF25262B)
internal val DumbbellMetal = Color(0xFFCBD2DC)

/** Cuadro de diseño de la figura: x de 20 a 220, y de 14 a 258. */
internal const val AvatarBoxLeft = 20f
internal const val AvatarBoxTop = 14f
internal const val AvatarBoxWidth = 200f
internal const val AvatarBoxHeight = 244f

/** Mezcla en sRGB; `lerp` de Compose mezcla en Oklab y daría otros tonos. */
internal fun blend(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t,
    a.green + (b.green - a.green) * t,
    a.blue + (b.blue - a.blue) * t
)

/** Poses del personaje: brazo y antebrazo izquierdos, brazo y antebrazo derechos, en grados desde abajo hacia afuera. */
enum class Stance(internal val angles: FloatArray) {
    LIBRE(floatArrayOf(15f, 6f, 15f, 6f)),
    MANCUERNA(floatArrayOf(15f, 4f, 20f, 138f)),
    CADERA(floatArrayOf(44f, -34f, 15f, 6f)),
    CRUZADO(floatArrayOf(44f, -34f, 44f, -34f)),
    TABLA(floatArrayOf(16f, -96f, 40f, -34f)),
    FESTEJA(floatArrayOf(128f, 158f, 128f, 158f)),
    SALUDA(floatArrayOf(15f, 4f, 104f, 168f)),
    CARGA(floatArrayOf(13f, 3f, 13f, 3f)),
    HOMBRO(floatArrayOf(34f, 160f, 34f, 160f)),
    LEVANTA(floatArrayOf(142f, 176f, 142f, 176f)),
    CURL(floatArrayOf(14f, 4f, 14f, 138f)),
    PRESS(floatArrayOf(96f, 176f, 96f, 176f)),
    SENTADILLA(floatArrayOf(52f, 150f, 52f, 150f)),
    SALTO(floatArrayOf(18f, 10f, 18f, 10f)),
    CUERDA(floatArrayOf(24f, 52f, 24f, 52f));

    /** Las dos manos van en la barra. */
    val barbell get() = this == CARGA || this == HOMBRO || this == LEVANTA

    /** Las manos sostienen algo: van cerradas y sin reloj. */
    internal val grips get() = this == CURL || this == PRESS || this == SENTADILLA || this == CUERDA
}

/** Lo que mueve el cuerpo entero al entrenar: sentadilla, salto y vuelta del lazo, de 0 a 1. */
class Move(val baja: Float = 0f, val abre: Float = 0f, val sube: Float = 0f, val giro: Float = 0f)

/** Ángulos de la levantada: 0 carga, 1 al hombro, 2 arriba. */
fun liftAngles(t: Float): FloatArray {
    val (from, to) = if (t <= 1f) Stance.CARGA to Stance.HOMBRO else Stance.HOMBRO to Stance.LEVANTA
    val k = if (t <= 1f) t else t - 1f
    return FloatArray(4) { from.angles[it] + (to.angles[it] - from.angles[it]) * k }
}

/** Medidas de la figura en unidades del cuadro de diseño; todo sale de `tall`, su altura. */
internal class AvatarPose(
    heightFactor: Float,
    val mass: Float,
    val softness: Float,
    val tone: Float,
    ageF: Float,
    /** 0 figura de hombre, 1 de mujer, 0,5 neutra. */
    val fem: Float,
    style: AvatarStyle,
    val isAthletic: Boolean,
    val stance: Stance,
    /** 0..1: con mancuerna, el antebrazo derecho acompaña la respiración. */
    breath: Float = 0f,
    /** Ángulos a medio camino entre dos poses; sin ellos, los de [stance]. */
    override: FloatArray? = null,
    val eyesClosed: Boolean = false,
    val mouthOpen: Boolean = false,
    tilt: Float? = null,
    /** Discos a cada lado de la barra. */
    val plates: Int = 4,
    val move: Move = Move()
) {
    val angles = (override ?: stance.angles).copyOf().also { if (stance == Stance.MANCUERNA) it[3] += breath * 4f }

    /** Rasgos propios de la figura de mujer (pestañas, labios). */
    val isFemale = fem == 1f
    val pelo = style.pelo.ifBlank { "corto" }
    val barba = style.barba
    private val extras = style.extras.toSet()
    fun wears(extra: String) = extra in extras
    /** Gorra, gorra hacia atrás o gorro: tapan el pelo de arriba. */
    val covered = wears("gorra") || wears("atras") || wears("gorro")

    private val dress = style.prenda == "vestido"
    /** El vestido es la prenda sin mangas más una falda del mismo color; lo de abajo no se ve. */
    val top = if (dress) "sinmangas" else style.prenda
    val bottom = if (dress) "falda" else style.inferior
    val design = style.diseno
    val longSleeves = top == "mangalarga" || top == "sudadera" || top == "chaqueta"
    val matching = dress || style.inferiorColor == "juego"

    fun mix(male: Float, female: Float) = male * (1f - fem) + female * fem

    private val skinTone = SkinTones.firstOrNull { it.key == style.piel } ?: SkinTones.first { it.key == "media" }
    val skinLight = skinTone.light
    val skinBase = skinTone.base
    val skinShadow = skinTone.shadow
    val skinInk = skinTone.ink
    val blush = skinTone.blush
    val blushAlpha = mix(skinTone.blushMale, skinTone.blushFemale)
    val lip = skinTone.lip
    val darkSkin = style.piel == "oscura" || style.piel == "profunda"

    private val shirtTone = ShirtColors.firstOrNull { it.key == style.ropa } ?: ShirtColors[0]
    val shirt = shirtTone.base
    val shirtDark = shirtTone.dark
    val shirtLight = shirtTone.light

    private val pantsTone = PantsColors.firstOrNull { it.key == style.inferiorColor } ?: PantsColors[0]
    val pants = if (matching) shirt else pantsTone.base
    val pantsLight = if (matching) shirtLight else pantsTone.light

    private val shoeTone = ShoeColors.firstOrNull { it.key == style.tenis } ?: ShoeColors[0]
    val shoe = shoeTone.color
    val darkShoe = shoeTone.key == "negro"

    // Factores de edad: juventud (<25), canas (>35), arrugas (>38), leve encorvamiento (>45).
    val youth = (1f - ageF / 0.18f).coerceIn(0f, 1f)
    val elder = ((ageF - 0.52f) / 0.48f).coerceIn(0f, 1f)
    val gray = ((ageF - 0.36f) / 0.48f).coerceIn(0f, 1f)
    val wrinkles = ((ageF - 0.42f) / 0.42f).coerceIn(0f, 1f)
    val recede = mix(((ageF - 0.46f) / 0.54f).coerceIn(0f, 1f), 0f)

    private val hairTone = HairColors.firstOrNull { it.key == style.colorPelo }
    val hairColor = hairTone?.color ?: blend(HairColors[0].color, HairColors[4].color, gray)
    val hairShade = hairTone?.shine ?: blend(HairColors[0].shine, HairColors[4].shine, gray)

    val tall = 206f * (0.82f + heightFactor * 0.18f) * (1f - elder * 0.02f)
    val centerX = 120f
    val groundY = 246f

    /** Fracción de la altura convertida a unidades. */
    fun u(f: Float) = tall * f

    /** Altura sobre el suelo, como fracción, convertida a coordenada vertical. */
    fun y(f: Float) = groundY - tall * f

    // Anchos (mitades), como fracción de la altura.
    val shoulderF = mix(0.121f, 0.103f) + mass * 0.034f + tone * mix(0.017f, 0.007f) + softness * 0.006f
    val waistF = mix(0.079f, 0.066f) + mass * 0.046f + softness * 0.040f - tone * 0.008f
    val hipF = mix(0.084f, 0.094f) + mass * 0.042f + softness * 0.026f
    val neckF = mix(0.029f, 0.023f) + mass * 0.010f + tone * 0.006f
    val upperArmF = 0.0215f + mass * 0.0135f + tone * 0.0065f - fem * 0.002f
    val forearmF = 0.018f + mass * 0.0095f + tone * 0.004f - fem * 0.002f
    val thighF = 0.040f + mass * 0.026f + tone * 0.007f + fem * 0.003f
    val calfF = 0.027f + mass * 0.015f + tone * 0.005f

    val headR = u(0.0965f) * (1f + youth * 0.05f)
    val headY = y(0.920f) + u(0.0097f) * elder

    /** Punto relativo a la cabeza, en radios. */
    fun head(x: Float, y: Float) = Offset(centerX + x * headR, headY + y * headR)
    fun head(points: FloatArray) = List(points.size / 2) { head(points[it * 2], points[it * 2 + 1]) }

    /** La cabeza y el pelo de atrás giran juntos sobre la base del cuello. */
    val headTilt = tilt ?: when (stance) {
        Stance.SALUDA -> -4f
        Stance.TABLA -> 3f
        else -> -2f
    }
    val headPivot = Offset(centerX, headY + headR)
}

/** Curva suave (Catmull-Rom convertida a `cubicTo`). Con `join`, sigue el trazo anterior. */
internal fun Path.smooth(points: List<Offset>, closed: Boolean = false, join: Boolean = false): Path {
    val n = points.size
    fun at(i: Int) = points[if (closed) (i + n) % n else i.coerceIn(0, n - 1)]
    if (!join) moveTo(points[0].x, points[0].y)
    for (i in 0 until if (closed) n else n - 1) {
        val a = at(i - 1)
        val b = at(i)
        val c = at(i + 1)
        val d = at(i + 2)
        cubicTo(
            b.x + (c.x - a.x) / 6f, b.y + (c.y - a.y) / 6f,
            c.x - (d.x - b.x) / 6f, c.y - (d.y - b.y) / 6f,
            c.x, c.y
        )
    }
    if (closed) close()
    return this
}

internal fun curve(points: List<Offset>, closed: Boolean = false) = Path().smooth(points, closed)

/** Punto del eje de un miembro, con un ancho distinto a cada lado. */
internal class Joint(val x: Float, val y: Float, val left: Float, val right: Float)

/** Contorno de un miembro a partir de su eje. */
internal fun limb(axis: List<Joint>): Path {
    val left = ArrayList<Offset>(axis.size)
    val right = ArrayList<Offset>(axis.size)
    axis.forEachIndexed { i, q ->
        val a = axis[maxOf(0, i - 1)]
        val b = axis[minOf(axis.lastIndex, i + 1)]
        val len = hypot(b.x - a.x, b.y - a.y).takeIf { it > 0f } ?: 1f
        val nx = -(b.y - a.y) / len
        val ny = (b.x - a.x) / len
        left.add(Offset(q.x + nx * q.left, q.y + ny * q.left))
        right.add(Offset(q.x - nx * q.right, q.y - ny * q.right))
    }
    right.reverse()
    return Path().smooth(left).apply {
        lineTo(right[0].x, right[0].y)
        smooth(right, join = true)
        close()
    }
}

internal fun DrawScope.line(path: Path, color: Color, width: Float, cap: StrokeCap = StrokeCap.Round) =
    drawPath(path, color, style = Stroke(width, cap = cap, join = StrokeJoin.Round))

internal fun DrawScope.oval(center: Offset, rx: Float, ry: Float, color: Color) =
    drawOval(color, topLeft = Offset(center.x - rx, center.y - ry), size = Size(rx * 2f, ry * 2f))
