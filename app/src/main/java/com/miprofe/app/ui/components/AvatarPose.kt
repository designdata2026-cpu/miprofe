package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal val SkinLight = Color(0xFFF6CFB0)
internal val SkinBase = Color(0xFFEDBC96)
internal val SkinShadow = Color(0xFFD69B72)
internal val CheekTint = Color(0xFFE08B78)
internal val HairDark = Color(0xFF231F20)
internal val HairHighlight = Color(0xFF3E3A3C)
internal val HairGray = Color(0xFFC0C7D2)
internal val WrinkleInk = Color(0xFF9C6B4E)
internal val ShirtDark = Color(0xFF0047B3)
internal val ShirtHighlight = Color(0xFF2B82FF)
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
    val isFemale: Boolean,
    val isAthletic: Boolean,
    val isMuscular: Boolean,
    val isCardio: Boolean
) {
    val centerX = w * 0.54f
    val groundY = h * 0.90f
    val breathLift = breath * 2.8f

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
