package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.Size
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

private val Zipper = Color(0xFFE3E6EC)
private val Cord = Color(0xFFF4F4F5)
private val Towel = Color(0xFFF4F4F5)
private val TowelFold = Color(0xFFCDD0D6)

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
    val neck = u(neckF)
    fun at(x: Float, f: Float) = Offset(centerX + u(x), y(f))
    fun atNeck(k: Float, f: Float) = Offset(centerX + k * neck, y(f))
    if (top == "sudadera") {
        // La capota caída, detrás de los hombros.
        drawPath(curve(listOf(
            atNeck(-2.5f, ShoulderH + .002f), atNeck(-2.3f, ShoulderH + .050f), atNeck(0f, ShoulderH + .062f),
            atNeck(2.3f, ShoulderH + .050f), atNeck(2.5f, ShoulderH + .002f), atNeck(0f, ShoulderH - .05f)
        ), closed = true), shirtDark)
    }
    drawPath(torso, if (top == "sinmangas") skinBase else shirt)

    clipPath(torso) {
        if (top == "sinmangas") {
            val strap = listOf(
                .046f to ShoulderH + .03f, shoulderF * .60f to ShoulderH + .02f, shoulderF * .62f to ShoulderH - .035f,
                shoulderF * .76f to ChestH + .012f, shoulderF * 1.02f to ChestH - .030f, shoulderF * 1.2f to WaistH,
                shoulderF * 1.3f to HipH - .03f
            )
            drawPath(curve(strap.map { at(it.first, it.second) }).apply {
                val other = strap.map { at(-it.first, it.second) }.reversed()
                lineTo(other[0].x, other[0].y)
                smooth(other, join = true)
                quadraticTo(centerX, y(ChestH + .012f), centerX + u(.046f), y(ShoulderH + .03f))
                close()
            }, shirt)
        }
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

        fun band(f: Float, height: Float, color: Color) =
            drawRect(color, Offset(centerX - u(.25f), y(f)), Size(u(.5f), u(height)))
        if (design == "franja" && top != "chaqueta") {
            band(ChestH - .052f, .034f, Color.White.copy(alpha = .9f))
            band(ChestH - .092f, .012f, MiProfeLime)
        }
        if (design == "costados") {
            for (k in listOf(-1f, 1f)) drawPath(curve(listOf(
                at(k * shoulderF * .80f, ChestH + .02f), at(k * waistF * .66f, WaistH), at(k * hipF * .74f, HipH - .02f),
                at(k * hipF * 1.6f, HipH - .03f), at(k * shoulderF * 1.4f, ChestH)
            ), closed = true), MiProfeLime.copy(alpha = .95f))
        }
        if (top == "sudadera") {
            drawPath(curve(listOf(
                at(-waistF * .60f, HipH + .022f), at(-waistF * .52f, WaistH - .022f), at(-waistF * .30f, WaistH - .004f),
                at(waistF * .30f, WaistH - .004f), at(waistF * .52f, WaistH - .022f), at(waistF * .60f, HipH + .022f)
            ), closed = true), shirtDark.copy(alpha = .55f))
            line(Path().apply {
                moveTo(centerX - u(hipF * 1.2f), y(HipH + .016f))
                lineTo(centerX + u(hipF * 1.2f), y(HipH + .016f))
            }, shirtDark.copy(alpha = .8f), u(.020f))
        }
        if (top == "chaqueta") {
            fun hemLine(path: Path, edge: Float, middle: Float) = path.quadraticTo(centerX, y(middle), centerX + u(edge), y(ChestH + .012f))
            drawPath(Path().apply {
                moveTo(centerX - u(.30f), y(ShoulderH + .06f))
                lineTo(centerX + u(.30f), y(ShoulderH + .06f))
                lineTo(centerX + u(.30f), y(ChestH + .012f))
                hemLine(this, -.30f, ChestH - .03f)
                close()
            }, shirtDark)
            line(Path().apply {
                moveTo(centerX - u(.30f), y(ChestH + .010f))
                quadraticTo(centerX, y(ChestH - .032f), centerX + u(.30f), y(ChestH + .010f))
            }, Color.White, u(.010f))
            line(Path().apply {
                moveTo(centerX, y(ShoulderH - .03f))
                lineTo(centerX, y(HipH - .02f))
            }, Zipper, u(.006f))
        }
    }

    // Cuello
    when (top) {
        "sinmangas" -> line(Path().apply {
            moveTo(centerX - u(.046f), y(ShoulderH + .012f))
            quadraticTo(centerX, y(ChestH + .008f), centerX + u(.046f), y(ShoulderH + .012f))
        }, shirtDark, u(.009f))
        else -> line(Path().apply {
            moveTo(right[0].x, right[0].y)
            quadraticTo(centerX, neckline, left.last().x, left.last().y)
        }, shirtDark, u(.011f))
    }
    for (k in listOf(-1f, 1f)) {
        if (top == "sudadera") line(curve(listOf(
            atNeck(k * .55f, ShoulderH - .026f), atNeck(k * .72f, ShoulderH - .060f), atNeck(k * .60f, ShoulderH - .092f)
        )), Cord, u(.0065f))
        if (top == "chaqueta") drawPath(curve(listOf(
            atNeck(k * 2.0f, ShoulderH + .012f), atNeck(k * 1.35f, ShoulderH + .036f), atNeck(k * .9f, ShoulderH + .010f),
            Offset(centerX + k * u(.002f), y(ShoulderH - .046f)), atNeck(k * 1.4f, ShoulderH - .018f)
        ), closed = true), shirtLight)
    }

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

    if (wears("toalla")) drawTowel(p)
}

private fun DrawScope.drawTowel(p: AvatarPose) = with(p) {
    val neck = u(neckF)
    for (k in listOf(-1f, 1f)) {
        fun at(x: Float, f: Float) = Offset(centerX + k * neck * x, y(f))
        val low = ChestH + if (k > 0) .020f else -.004f
        drawPath(curve(listOf(
            at(.9f, ShoulderH + .034f), at(2.0f, ShoulderH + .022f), at(2.35f, ChestH), at(2.2f, low),
            at(1.0f, low - .002f), at(.95f, ChestH + .01f)
        ), closed = true), Towel)
        val stripe = ChestH + if (k > 0) .040f else .016f
        line(Path().apply {
            moveTo(at(1.02f, stripe - .002f).x, at(1.02f, stripe - .002f).y)
            lineTo(at(2.18f, stripe).x, at(2.18f, stripe).y)
        }, MiProfeLime, u(.010f), StrokeCap.Butt)
        line(curve(listOf(at(1.75f, ShoulderH + .004f), at(1.95f, ChestH), at(1.8f, ChestH + .05f))), TowelFold, u(.005f))
    }
}
