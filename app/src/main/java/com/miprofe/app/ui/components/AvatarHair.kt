package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.miprofe.app.ui.theme.MiProfeLime

internal fun DrawScope.drawAvatarBackHair(p: AvatarPose) = with(p) {
    // 1. Cabello trasero femenino (coleta alta visible + melena larga bajo los hombros)
    if (pelo == "recogido") {
        drawCircle(color = hairColor, radius = headRx * 0.46f, center = Offset(centerX, headCenterY - headRy * 1.08f))
    }
    if (pelo == "largo") {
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
}

internal fun DrawScope.drawAvatarTopHair(p: AvatarPose) = with(p) {
    // 9. Cabello superior bien asentado sobre la cabeza (diferenciado Mujer vs Hombre + canas y entradas)
    if (pelo == "largo" || pelo == "recogido") {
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
        val shaved = pelo == "rapado"
        if (shaved) {
            // Recortado al contorno de la cabeza: rapado no tiene volumen.
            val head = Path().apply {
                addOval(Rect(centerX - headRx, headCenterY - headRy, centerX + headRx, headCenterY + headRy))
            }
            clipPath(head) { drawPath(path = maleHairPath, color = hairColor.copy(alpha = 0.55f)) }
        } else {
            drawPath(path = maleHairPath, color = hairColor)
        }
        if (!shaved && recede < 0.6f) {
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
}
