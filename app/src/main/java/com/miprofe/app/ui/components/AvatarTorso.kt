package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.miprofe.app.ui.theme.MiProfeLime

// Alturas como fracción de la figura: hombro, pecho, cintura y cadera.
private const val ShoulderH = 0.795f
private const val ChestH = 0.71f
private const val WaistH = 0.60f
private const val HipH = 0.505f

internal fun DrawScope.drawAvatarNeck(p: AvatarPose) = with(p) {
    val neck = u(neckF)
    val top = headY + headR * 0.55f
    drawPath(Path().apply {
        moveTo(centerX - neck * 1.02f, top)
        cubicTo(centerX - neck, y(ShoulderH + .045f), centerX - neck * 1.25f, y(ShoulderH + .022f), centerX - neck * 2.1f, y(ShoulderH + .006f))
        lineTo(centerX, y(ShoulderH - .05f))
        lineTo(centerX + neck * 2.1f, y(ShoulderH + .006f))
        cubicTo(centerX + neck * 1.25f, y(ShoulderH + .022f), centerX + neck, y(ShoulderH + .045f), centerX + neck * 1.02f, top)
        close()
    }, skinBase)
    drawPath(curve(listOf(
        Offset(centerX - neck, headY + headR * 0.80f),
        Offset(centerX, headY + headR * 1.10f),
        Offset(centerX + neck * 1.02f, headY + headR * 0.72f),
        Offset(centerX + neck * 1.25f, y(ShoulderH + .018f)),
        Offset(centerX + neck * 0.3f, y(ShoulderH + .012f)),
        Offset(centerX - neck * 0.7f, y(ShoulderH + .034f))
    ), closed = true), skinShadow.copy(alpha = 0.75f))
}

internal fun DrawScope.drawAvatarTorso(p: AvatarPose) = with(p) {
    val bust = fem * .004f
    val belly = softness * .018f
    // Borde derecho del tronco: pares (mitad de ancho, altura).
    val edge = listOf(
        neckF * 1.9f to ShoulderH + .018f,
        shoulderF * .66f to ShoulderH + .010f,
        shoulderF * .93f to ShoulderH - .008f,
        shoulderF * .985f to ShoulderH - .055f,
        shoulderF * .90f + bust to ChestH - .005f,
        (shoulderF * .84f + waistF) / 2f + softness * .006f to (ChestH + WaistH) / 2f,
        waistF + belly * .5f to WaistH,
        (waistF + hipF) / 2f + belly to WaistH - .050f,
        hipF * 1.03f to HipH + .012f
    )
    val right = edge.map { Offset(centerX + u(it.first), y(it.second)) }
    val left = edge.map { Offset(centerX - u(it.first), y(it.second)) }.reversed()
    val bottom = y(HipH + .002f) + u(softness * .012f)
    val neckline = y(ShoulderH - .034f - fem * .006f)

    val torso = curve(right).apply {
        quadraticTo(centerX, bottom + u(.012f), left[0].x, left[0].y)
        smooth(left, join = true)
        quadraticTo(centerX, neckline, right[0].x, right[0].y)
        close()
    }
    drawPath(torso, shirt)

    clipPath(torso) {
        fun at(x: Float, f: Float) = Offset(centerX + u(x), y(f))
        drawPath(curve(listOf(
            at(shoulderF * .55f, ShoulderH + .03f), at(shoulderF * .62f, ChestH), at(waistF * .52f, WaistH),
            at(hipF * .62f, HipH - .02f), at(hipF * 1.5f, HipH - .03f), at(shoulderF * 1.4f, ChestH),
            at(shoulderF * 1.2f, ShoulderH + .05f)
        ), closed = true), shirtDark.copy(alpha = .62f))
        drawPath(curve(listOf(
            at(-shoulderF * 1.1f, ShoulderH + .03f), at(-shoulderF * .35f, ShoulderH + .016f),
            at(-shoulderF * .62f, ShoulderH - .045f), at(-shoulderF * .78f, ChestH - .01f),
            at(-shoulderF * 1.15f, ChestH - .02f)
        ), closed = true), shirtLight.copy(alpha = .7f))

        // Pliegues y volumen
        val chest = y(ChestH - .028f)
        if (tone > .3f || isFemale) {
            line(Path().apply {
                moveTo(centerX - u(shoulderF * .60f), chest - u(.004f))
                quadraticTo(centerX - u(shoulderF * .32f), chest + u(.016f), centerX - u(.008f), chest)
                moveTo(centerX + u(.008f), chest)
                quadraticTo(centerX + u(shoulderF * .32f), chest + u(.016f), centerX + u(shoulderF * .60f), chest - u(.004f))
            }, shirtDark.copy(alpha = .35f + .35f * tone), u(.006f))
        }
        if (softness > .30f) {
            line(Path().apply {
                moveTo(centerX - u(waistF * .62f), y(HipH + .045f))
                quadraticTo(centerX, y(HipH + .012f), centerX + u(waistF * .66f), y(HipH + .048f))
            }, shirtDark.copy(alpha = softness.coerceIn(.3f, .7f)), u(.007f))
        }
        line(Path().apply {
            moveTo(centerX - u(waistF * .96f), y(WaistH - .012f))
            relativeQuadraticTo(u(.022f), u(.004f), u(.036f), -u(.008f))
            moveTo(centerX - u(waistF * .98f), y(WaistH - .040f))
            relativeQuadraticTo(u(.018f), u(.002f), u(.030f), -u(.004f))
        }, shirtDark.copy(alpha = .6f), u(.005f))
    }

    // Cuello de la camiseta
    line(Path().apply {
        moveTo(right[0].x, right[0].y)
        quadraticTo(centerX, neckline, left.last().x, left.last().y)
    }, shirtDark, u(.011f))

    // Doble flecha del logo
    val logoX = centerX + u(shoulderF * .30f)
    val logoY = y(ChestH + .030f)
    val k = u(.017f)
    fun arrow(dx: Float, color: Color) = drawPath(
        Path().apply {
            moveTo(logoX + dx, logoY - k)
            relativeLineTo(k, k)
            relativeLineTo(-k, k)
        },
        color,
        style = Stroke(u(.010f), cap = StrokeCap.Butt, join = StrokeJoin.Miter)
    )
    arrow(-k * .3f, Color.White)
    arrow(k * .75f, MiProfeLime)
}
