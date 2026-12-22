package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.miprofe.app.ui.theme.MiProfeLime
import kotlin.math.hypot

internal fun DrawScope.drawAvatarArms(p: AvatarPose) = with(p) {
    // 4. Brazo izquierdo (integrado al hombro, fuera de la cadera, con reloj deportivo)
    drawLimbCapsule(leftShoulder, leftElbow, upperArmW * 0.96f, forearmW * 0.98f, skinBase, skinShadow)
    drawLimbCapsule(leftElbow, leftWrist, forearmW * 0.98f, forearmW * 0.78f, skinBase, skinShadow)
    drawRoundRect(
        color = ShortsBase,
        topLeft = Offset(leftWrist.x - forearmW * 0.44f, leftWrist.y - 4f),
        size = Size(forearmW * 0.88f, 6f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawCircle(color = MiProfeLime, radius = 1.8f, center = Offset(leftWrist.x, leftWrist.y - 1f))
    drawOval(
        color = skinBase,
        topLeft = Offset(leftWrist.x - forearmW * 0.42f, leftWrist.y + 1f),
        size = Size(forearmW * 0.84f, forearmW * 1.04f)
    )

    // 5. Brazo derecho (siempre separado del torso; en curl horizontal visible si lleva mancuerna)
    drawLimbCapsule(rightShoulder, rightElbow, upperArmW * 0.98f, forearmW * 0.98f, skinBase, skinShadow)
    drawLimbCapsule(rightElbow, rightWrist, forearmW * 0.98f, forearmW * 0.78f, skinBase, skinShadow)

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
        drawCircle(color = skinBase, radius = forearmW * 0.48f, center = rightWrist)
    } else {
        drawOval(
            color = skinBase,
            topLeft = Offset(rightWrist.x - forearmW * 0.42f, rightWrist.y + 1f),
            size = Size(forearmW * 0.84f, forearmW * 1.04f)
        )
    }
}

/** Dibuja un segmento de extremidad contorneado (más ancho en la base y más estrecho en la articulación). */
internal fun DrawScope.drawLimbCapsule(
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
