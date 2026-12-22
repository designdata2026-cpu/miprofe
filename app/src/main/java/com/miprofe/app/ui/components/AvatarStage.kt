package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.miprofe.app.ui.theme.MiProfeLime

internal fun DrawScope.drawAvatarGround(p: AvatarPose) = with(p) {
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
}

internal fun DrawScope.drawAvatarShadow(p: AvatarPose) = with(p) {
    // Sombra en el suelo (se ensancha con el peso real del cuerpo)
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
}
