package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.theme.MiProfeBlue

internal class SkinTone(val key: String, val label: String, val light: Color, val base: Color, val shadow: Color, val ink: Color)
internal class HairTone(val key: String, val label: String, val color: Color, val shine: Color)
internal class ShirtTone(val key: String, val label: String, val base: Color, val dark: Color, val light: Color)

private fun skin(key: String, label: String, light: Long, base: Long, shadow: Long, ink: Long) =
    SkinTone(key, label, Color(light), Color(base), Color(shadow), Color(ink))

internal val SkinTones = listOf(
    skin("clara", "Clara", 0xFFFBE3D3, 0xFFF6D0B8, 0xFFE0AB8E, 0xFFA87860),
    skin("media", "Media", 0xFFF6CFB0, 0xFFEDBC96, 0xFFD69B72, 0xFF9C6B4E),
    skin("trigueña", "Trigueña", 0xFFE0AE85, 0xFFCE9568, 0xFFAF764C, 0xFF7C5034),
    skin("morena", "Morena", 0xFFBC845C, 0xFFA66C45, 0xFF87522F, 0xFF5E3720),
    skin("oscura", "Oscura", 0xFF956446, 0xFF7E4F35, 0xFF613A25, 0xFF432516)
)
internal val HairColors = listOf(
    HairTone("negro", "Negro", Color(0xFF231F20), Color(0xFF3E3A3C)),
    HairTone("castaño", "Castaño", Color(0xFF5A3A24), Color(0xFF7D5638)),
    HairTone("rubio", "Rubio", Color(0xFFC99A4B), Color(0xFFE6C27C)),
    HairTone("rojo", "Rojo", Color(0xFF8E3B22), Color(0xFFB8583A)),
    HairTone("gris", "Gris", Color(0xFFC0C7D2), Color(0xFFDDE2EA))
)
internal val ShirtColors = listOf(
    ShirtTone("azul", "Azul", MiProfeBlue, Color(0xFF0047B3), Color(0xFF2B82FF)),
    ShirtTone("morado", "Morado", Color(0xFF7446D8), Color(0xFF4F2AA0), Color(0xFF9169EC)),
    ShirtTone("naranja", "Naranja", Color(0xFFE8710A), Color(0xFFAD5200), Color(0xFFFF9433)),
    ShirtTone("gris", "Gris", Color(0xFF6B7280), Color(0xFF444A55), Color(0xFF8B93A1))
)

internal val CheekTint = Color(0xFFE08B78)
internal val ShortsBase = Color(0xFF27282D)
internal val ShortsHighlight = Color(0xFF3A3C43)
internal val ShoeMidsole = Color(0xFFF1F1F3)
internal val DumbbellMetal = Color(0xFFCBD2DC)
internal val PlateDark = Color(0xFF1F242C)
internal val PlateAccent = Color(0xFF0055D4)

/** Medidas en píxeles de la figura para un lienzo y un instante de la animación. */
internal class AvatarPose(
    val w: Float,
    val h: Float,
    val heightFactor: Float,
    val mass: Float,
    val softness: Float,
    val athleticTone: Float,
    val ageF: Float,
    val breath: Float,
    /** 0 figura de hombre, 1 de mujer, 0,5 neutra. */
    val fem: Float,
    style: AvatarStyle,
    val isAthletic: Boolean,
    val isMuscular: Boolean,
    val isCardio: Boolean
) {
    /** Rasgos propios de la figura de mujer (pestañas, cejas, labios). */
    val isFemale = fem == 1f
    val pelo = style.pelo

    fun mix(male: Float, female: Float) = male * (1f - fem) + female * fem

    private val skinTone = SkinTones.firstOrNull { it.key == style.piel } ?: SkinTones[1]
    val skinLight = skinTone.light
    val skinBase = skinTone.base
    val skinShadow = skinTone.shadow
    val wrinkleInk = skinTone.ink

    private val shirtTone = ShirtColors.firstOrNull { it.key == style.ropa } ?: ShirtColors[0]
    val shirt = shirtTone.base
    val shirtDark = shirtTone.dark
    val shirtLight = shirtTone.light

    private val hairTone = HairColors.firstOrNull { it.key == style.colorPelo }
    val centerX = w * 0.54f
    val groundY = h * 0.90f
    val breathLift = breath * 2.8f

    // Factores de edad: juventud (<25), canas (>35), arrugas (>38), leve encorvamiento (>45).
    val youth = (1f - ageF / 0.18f).coerceIn(0f, 1f)
    val elder = ((ageF - 0.52f) / 0.48f).coerceIn(0f, 1f)
    val gray = ((ageF - 0.36f) / 0.48f).coerceIn(0f, 1f)
    val wrinkles = ((ageF - 0.42f) / 0.42f).coerceIn(0f, 1f)
    val recede = mix(((ageF - 0.46f) / 0.54f).coerceIn(0f, 1f), 0f)
    val hairColor = hairTone?.color ?: lerp(HairColors[0].color, HairColors[4].color, gray)
    val hairShade = hairTone?.shine ?: lerp(HairColors[0].shine, HairColors[4].shine, gray)

    // Proporciones generales acotadas para que nunca se salga del lienzo incluso a 135 kg / 145 cm.
    val bodyScaleH = (0.74f + heightFactor * 0.26f) * (1f - youth * 0.05f - elder * 0.03f)
    val charH = h * 0.80f * bodyScaleH
    val refW = minOf(w * 0.90f, h * 0.76f)
    val maxHalfSpan = w * 0.34f

    val headRy = (refW * 0.095f) * (1f + youth * 0.09f)
    val headRx = headRy * (0.90f + mass * 0.07f + softness * 0.09f)

    // Hombros siempre equilibrados con el torso para evitar efecto de "pera" o pads flotantes.
    val shoulderHalfW = (
        mix(refW * 0.158f, refW * 0.136f) +
            mass * refW * (0.056f + athleticTone * 0.020f) +
            softness * refW * 0.024f +
            athleticTone * refW * mix(0.026f, 0.014f)
        ).coerceAtMost(maxHalfSpan * 0.88f) * (1f - youth * 0.08f - elder * 0.04f)

    val chestHalfW = shoulderHalfW * mix(0.95f, 0.93f)
    val waistHalfW = (
        mix(refW * 0.112f, refW * 0.086f) +
            mass * refW * (if (isAthletic) 0.032f else 0.062f) +
            softness * refW * mix(0.062f, 0.050f) -
            athleticTone * refW * 0.014f
        ).coerceIn(refW * 0.072f, maxHalfSpan * 0.90f)

    val hipHalfW = (
        mix(refW * 0.116f, refW * 0.128f) +
            mass * refW * mix(0.052f, 0.062f) +
            softness * refW * mix(0.026f, 0.036f) +
            athleticTone * refW * mix(0.006f, 0.010f)
        ).coerceAtMost(maxHalfSpan * 0.92f)

    val upperArmW = (refW * 0.046f + mass * refW * 0.030f + athleticTone * refW * 0.014f).coerceAtMost(refW * 0.098f)
    val forearmW = (refW * 0.036f + mass * refW * 0.022f + athleticTone * refW * 0.009f).coerceAtMost(upperArmW * 0.88f)
    val thighHalfW = (refW * 0.046f + mass * refW * 0.034f + athleticTone * refW * 0.014f + mix(0f, refW * 0.007f)).coerceAtMost(hipHalfW * 0.54f)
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

    val stanceHalfW = (hipHalfW * 0.52f).coerceAtLeast(refW * 0.068f)
    val shadowHalfW = maxOf(shoulderHalfW, waistHalfW, hipHalfW) * 1.12f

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
}
