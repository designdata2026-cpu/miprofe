package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.miprofe.app.ui.theme.MiProfeBlue
import com.miprofe.app.ui.theme.MiProfeLime

internal fun DrawScope.drawAvatarNeck(p: AvatarPose) = with(p) {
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
}

internal fun DrawScope.drawAvatarTorso(p: AvatarPose) = with(p) {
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
}
