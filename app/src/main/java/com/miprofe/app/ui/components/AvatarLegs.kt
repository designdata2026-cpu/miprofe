package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.miprofe.app.ui.theme.MiProfeLime

internal fun DrawScope.drawAvatarLegs(p: AvatarPose) = with(p) {
    // 2. Piernas anatómicas contorneadas (muslos, shorts/mallas, rodillas, pantorrillas, calcetines, zapatillas)
    for (side in listOf(-1f, 1f)) {
        val hipX = centerX + side * stanceHalfW * 0.94f
        val kneeX = centerX + side * stanceHalfW * 1.00f
        val ankleX = centerX + side * stanceHalfW * 1.04f

        // Pantorrilla (piel)
        val calfPath = Path().apply {
            moveTo(kneeX - kneeHalfW * 0.88f, kneeY - 2f)
            cubicTo(
                kneeX - calfHalfW * 1.18f, (kneeY + ankleY) * 0.44f,
                ankleX - calfHalfW * 0.96f, (kneeY + ankleY) * 0.68f,
                ankleX - ankleHalfW, ankleY
            )
            lineTo(ankleX + ankleHalfW, ankleY)
            cubicTo(
                ankleX + calfHalfW * 0.96f, (kneeY + ankleY) * 0.68f,
                kneeX + calfHalfW * 1.18f, (kneeY + ankleY) * 0.44f,
                kneeX + kneeHalfW * 0.88f, kneeY - 2f
            )
            close()
        }
        drawPath(
            path = calfPath,
            brush = Brush.horizontalGradient(
                colors = if (side < 0) listOf(SkinShadow, SkinBase, SkinLight) else listOf(SkinLight, SkinBase, SkinShadow),
                startX = kneeX - calfHalfW,
                endX = kneeX + calfHalfW
            )
        )

        // Calcetín deportivo unido al tobillo y dentro de la zapatilla
        val sockTopY = ankleY - (footY - ankleY) * 0.72f
        val shoeTopY = groundY - 12f
        drawRoundRect(
            color = ShoeMidsole,
            topLeft = Offset(ankleX - ankleHalfW * 1.02f, sockTopY),
            size = Size(ankleHalfW * 2.04f, (shoeTopY - sockTopY + 5f).coerceAtLeast(8f)),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawLine(
            color = ShortsBase,
            start = Offset(ankleX - ankleHalfW * 0.98f, sockTopY + 2.5f),
            end = Offset(ankleX + ankleHalfW * 0.98f, sockTopY + 2.5f),
            strokeWidth = 1.8f
        )

        // Muslo (piel bajo el short/malla, solapa para no dejar huecos)
        val shortsEndY = if (isFemale) (hipY + kneeY) * 0.50f else (hipY + kneeY) * 0.62f
        val exposedThighPath = Path().apply {
            moveTo(hipX - thighHalfW * 0.92f, shortsEndY - 4f)
            lineTo(kneeX - kneeHalfW * 0.94f, kneeY + 4f)
            lineTo(kneeX + kneeHalfW * 0.94f, kneeY + 4f)
            lineTo(hipX + thighHalfW * 0.92f, shortsEndY - 4f)
            close()
        }
        drawPath(path = exposedThighPath, color = SkinBase)

        // Short / Malla deportiva
        val shortsLegPath = Path().apply {
            moveTo(hipX - thighHalfW * 1.04f, hipY - 2f)
            cubicTo(
                hipX - thighHalfW * 1.10f, (hipY + shortsEndY) * 0.5f,
                hipX - thighHalfW * 0.98f, shortsEndY,
                hipX - thighHalfW * 0.96f, shortsEndY
            )
            lineTo(hipX + thighHalfW * 0.96f, shortsEndY)
            cubicTo(
                hipX + thighHalfW * 0.98f, shortsEndY,
                hipX + thighHalfW * 1.10f, (hipY + shortsEndY) * 0.5f,
                hipX + thighHalfW * 1.04f, hipY - 2f
            )
            close()
        }
        drawPath(
            path = shortsLegPath,
            brush = Brush.horizontalGradient(
                colors = listOf(ShortsBase, ShortsHighlight, ShortsBase),
                startX = hipX - thighHalfW,
                endX = hipX + thighHalfW
            )
        )
        // Ribete lateral lima en el short
        drawLine(
            color = MiProfeLime.copy(alpha = 0.72f),
            start = Offset(hipX + side * thighHalfW * 0.88f, hipY + 2f),
            end = Offset(hipX + side * thighHalfW * 0.84f, shortsEndY - 2f),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )

        // Zapatilla deportiva firme en el suelo, proporcional al tobillo
        val shoeLen = (ankleHalfW * 3.1f).coerceIn(22f, 40f)
        val shoeStartX = if (side < 0) ankleX - shoeLen * 0.68f else ankleX - shoeLen * 0.32f
        val shoePath = Path().apply {
            moveTo(shoeStartX + 2f, groundY - 3.5f)
            lineTo(shoeStartX + shoeLen - 2f, groundY - 3.5f)
            cubicTo(
                shoeStartX + shoeLen, groundY - 3.5f,
                shoeStartX + shoeLen, groundY - 11f,
                shoeStartX + shoeLen * (if (side > 0) 0.62f else 0.74f), groundY - 12f
            )
            lineTo(shoeStartX + shoeLen * (if (side < 0) 0.38f else 0.26f), groundY - 12f)
            cubicTo(
                shoeStartX, groundY - 11f,
                shoeStartX, groundY - 3.5f,
                shoeStartX + 2f, groundY - 3.5f
            )
            close()
        }
        drawPath(path = shoePath, color = Color(0xFF2B2D33))
        drawRoundRect(
            color = ShoeMidsole,
            topLeft = Offset(shoeStartX, groundY - 4f),
            size = Size(shoeLen, 4f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = MiProfeLime,
            topLeft = Offset(shoeStartX + shoeLen * 0.28f, groundY - 8.5f),
            size = Size(shoeLen * 0.44f, 2.2f),
            cornerRadius = CornerRadius(1.2f, 1.2f)
        )
    }

    // Puente de cadera del short/malla
    drawRoundRect(
        color = ShortsBase,
        topLeft = Offset(centerX - hipHalfW, hipY - 4f),
        size = Size(hipHalfW * 2f, (crotchY - hipY + 8f).coerceAtLeast(10f)),
        cornerRadius = CornerRadius(hipHalfW * 0.32f, hipHalfW * 0.32f)
    )
    drawRoundRect(
        color = MiProfeLime.copy(alpha = 0.85f),
        topLeft = Offset(centerX - hipHalfW * 0.96f, hipY - 4f),
        size = Size(hipHalfW * 1.92f, 4.5f),
        cornerRadius = CornerRadius(2.5f, 2.5f)
    )
}
