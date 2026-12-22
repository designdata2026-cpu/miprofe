package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.miprofe.app.ui.theme.MiProfeOnLime

internal fun DrawScope.drawAvatarHead(p: AvatarPose) = with(p) {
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
}

internal fun DrawScope.drawAvatarFace(p: AvatarPose) = with(p) {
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
