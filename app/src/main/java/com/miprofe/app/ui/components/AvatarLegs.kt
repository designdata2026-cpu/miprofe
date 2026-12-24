package com.miprofe.app.ui.components

import kotlin.math.pow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import com.miprofe.app.ui.theme.GearLime

// Alturas como fracción de la figura: cadera, rodilla y tobillo.
private const val HipH = 0.505f
private const val KneeH = 0.262f
private const val AnkleH = 0.058f

private val Sock = Color(0xFFF1F1F3)
private val SockShade = Color(0xFFCDD0D6)
private val ShoeDetail = Color(0xFF25262B)
private val Sole = Color(0xFFF4F4F5)
private val SoleLine = Color(0xFFC3C6CE)

internal fun DrawScope.drawAvatarLegs(p: AvatarPose) = with(p) {
    drawLeg(p, -1f)
    drawLeg(p, 1f)
    if (p.bottom == "falda" || p.bottom == "faldalarga") drawSkirt(p) else drawShorts(p)
}

/** Cuánto baja la cadera en la sentadilla. */
internal fun drop(p: AvatarPose) = p.u(.125f) * p.move.baja

private fun DrawScope.drawLeg(p: AvatarPose, side: Float) = with(p) {
    val extra = if (side > 0) 1f else 0f
    val hipX = centerX + side * u(hipF * 0.5f)
    val kneeX = centerX + side * u(hipF * 0.5f + 0.012f + extra * 0.008f + .062f * move.baja + .052f * move.abre)
    val footX = centerX + side * u(hipF * 0.5f + 0.014f + extra * 0.014f + .030f * move.baja + .105f * move.abre)
    // En la sentadilla la cadera baja y los pies se quedan quietos.
    val hipY = y(HipH) + drop(p)
    val kneeY = y(KneeH) + u(.020f) * move.baja
    val ankleY = y(AnkleH)
    fun thighX(t: Float) = hipX + (kneeX - hipX) * t
    fun shinX(t: Float) = kneeX + (footX - kneeX) * t
    fun thighY(t: Float) = hipY + (kneeY - hipY) * t
    fun shinY(t: Float) = kneeY + (ankleY - kneeY) * t

    // Lados externo e interno distintos: el gemelo sube más por fuera.
    fun joint(x: Float, y: Float, outer: Float, inner: Float) =
        if (side < 0) Joint(x, y, u(outer), u(inner)) else Joint(x, y, u(inner), u(outer))

    val axis = listOf(
        joint(thighX(0f), thighY(0f), thighF * 1.02f, thighF * 0.9f),
        joint(thighX(0.4f), thighY(0.4f), thighF * 1.06f, thighF * 0.94f),
        joint(thighX(0.8f), thighY(0.8f), thighF * 0.80f, thighF * 0.74f),
        joint(thighX(1f), thighY(1f), calfF, calfF * 1.02f),
        joint(shinX(0.16f), shinY(0.16f), calfF * 0.98f, calfF * 0.94f),
        joint(shinX(0.38f), shinY(0.38f), calfF * 1.20f, calfF * 1.02f),
        joint(shinX(0.62f), shinY(0.62f), calfF * 0.98f, calfF * 0.90f),
        joint(shinX(0.88f), shinY(0.88f), calfF * 0.62f, calfF * 0.60f),
        joint(shinX(1.05f), shinY(1.05f), calfF * 0.60f, calfF * 0.58f)
    )
    val jogger = bottom == "jogger"
    val cloth = jogger || bottom == "licra"
    val leg = if (!cloth) axis else axis.mapIndexed { i, q ->
        val wide = if (jogger) 1.16f else 1.02f
        val knee = if (jogger && i in 5..7) u(.004f) else 0f
        Joint(q.x, q.y, q.left * wide + knee, q.right * wide + knee)
    }
    drawPath(limb(leg), if (cloth) pants else skinBase)
    drawPath(
        limb(leg.map { Joint(it.x, it.y, -it.right * 0.38f, it.right) }),
        if (cloth) Color.Black.copy(alpha = .22f) else skinShadow.copy(alpha = .55f)
    )
    if (cloth) {
        drawPath(limb(leg.map { Joint(it.x, it.y, it.left * .62f, -it.left * .30f) }), pantsLight.copy(alpha = .7f))
        if (jogger) line(curve(leg.map { Offset(it.x + side * (if (side < 0) it.left else it.right) * .86f, it.y) }), GearLime, u(.009f))
    } else {
        line(Path().apply {
            moveTo(kneeX - u(0.012f), thighY(1f) + u(0.012f))
            relativeQuadraticTo(u(0.012f), u(0.008f), u(0.024f), 0f)
        }, skinShadow, u(0.006f))
    }

    fun sock(t: Float, at: Float, left: Float, right: Float) = Joint(shinX(t), shinY(at), u(calfF * left), u(calfF * right))
    if (jogger) {
        // Puño de la sudadera sobre el tobillo.
        drawPath(limb(listOf(sock(0.90f, 0.90f, 0.80f, 0.80f), sock(1.02f, 1.02f, 0.72f, 0.72f))), pants)
        line(Path().apply {
            moveTo(shinX(0.92f) - u(calfF * 0.74f), shinY(0.90f))
            relativeLineTo(u(calfF * 1.48f), 0f)
        }, pantsLight, u(.005f))
    } else {
        // Media
        drawPath(limb(listOf(sock(0.72f, 0.70f, 0.86f, 0.86f), sock(0.86f, 0.86f, 0.72f, 0.72f), sock(1.08f, 1.08f, 0.74f, 0.74f))), Sock)
        drawPath(limb(listOf(sock(0.72f, 0.70f, -0.30f, 0.86f), sock(0.86f, 0.86f, -0.25f, 0.72f), sock(1.08f, 1.08f, -0.25f, 0.74f))), SockShade)
        line(Path().apply {
            moveTo(shinX(0.76f) - u(calfF * 0.80f), shinY(0.765f))
            quadraticTo(shinX(0.76f), shinY(0.79f), shinX(0.76f) + u(calfF * 0.80f), shinY(0.765f))
        }, GearLime, u(0.0075f))
    }

    // Tenis en tres cuartos, punta hacia afuera.
    val grow = 1f + mass * 0.16f
    fun foot(vararg points: Float) = List(points.size / 2) {
        Offset(footX + side * u(points[it * 2] * grow), y(points[it * 2 + 1]))
    }
    drawPath(curve(foot(-.036f, .012f, -.038f, .036f, -.030f, .060f, -.006f, .054f, .022f, .062f, .036f, .050f, .062f, .040f, .088f, .030f, .097f, .012f, .05f, .006f, 0f, .006f), closed = true), shoe)
    drawPath(curve(foot(.030f, .052f, .044f, .045f, .030f, .018f, .006f, .016f), closed = true), if (darkShoe) shirt else ShoeDetail)
    drawPath(curve(foot(-.040f, .016f, -.02f, .0165f, .04f, .0165f, .098f, .0175f, .102f, .006f, .088f, -.002f, .03f, -.003f, -.03f, -.003f, -.042f, .004f), closed = true), Sole)
    line(curve(foot(-.036f, .0035f, .03f, .0025f, .094f, .0045f)), SoleLine, u(0.004f))
    for (k in 0..2) {
        line(curve(foot(.012f + k * .013f, .054f - k * .005f, .024f + k * .013f, .044f - k * .005f)), Sole, u(0.0045f))
    }
}

private fun DrawScope.drawShorts(p: AvatarPose) = with(p) {
    val length = when (bottom) {
        "corta" -> .36f
        "jogger", "licra" -> .42f
        else -> mix(0.70f, 0.52f)
    }
    val hem = y(HipH + (KneeH - HipH) * length) + drop(p) * .62f
    fun legX(side: Float) = centerX + side * u(hipF * 0.5f + 0.008f + .034f * move.baja + .030f * move.abre)
    val legHalf = thighF * if (bottom == "licra") 1.01f else 1.13f
    val width = u(hipF)
    val top = y(HipH + 0.045f) + drop(p)
    val outL = Offset(legX(-1f) - u(legHalf), hem - u(0.004f))
    val inL = Offset(legX(-1f) + u(legHalf * 0.93f), hem + u(0.006f))
    val inR = Offset(legX(1f) - u(legHalf * 0.93f), hem + u(0.006f))
    val outR = Offset(legX(1f) + u(legHalf), hem - u(0.004f))
    val crotch = Offset(centerX, hem - u(0.030f))

    val shorts = Path().apply {
        moveTo(centerX - width * 0.95f, top)
        cubicTo(centerX - width * 1.10f, top + u(0.05f), outL.x - u(0.004f), outL.y - u(0.07f), outL.x, outL.y)
        quadraticTo((outL.x + inL.x) / 2f, hem + u(0.016f), minOf(inL.x, centerX - 1f), inL.y)
        quadraticTo(centerX - u(0.006f), crotch.y + u(0.012f), crotch.x, crotch.y)
        quadraticTo(centerX + u(0.006f), crotch.y + u(0.012f), maxOf(inR.x, centerX + 1f), inR.y)
        quadraticTo((outR.x + inR.x) / 2f, hem + u(0.016f), outR.x, outR.y)
        cubicTo(outR.x + u(0.004f), outR.y - u(0.07f), centerX + width * 1.10f, top + u(0.05f), centerX + width * 0.95f, top)
        close()
    }
    drawPath(shorts, pants)

    if (bottom != "jogger" && bottom != "licra") clipPath(shorts) {
        fun fold(side: Float, a: Float, b: Float, c: Float, d: Float) = limb(listOf(
            Joint(legX(side), y(HipH), u(legHalf * a), u(legHalf * b)),
            Joint(legX(side), hem + u(0.044f), u(legHalf * c), u(legHalf * d))
        ))
        drawPath(fold(-1f, 0.55f, 0.05f, 0.5f, 0f), pantsLight.copy(alpha = 0.85f))
        drawPath(fold(1f, 0.6f, -0.05f, 0.55f, -0.1f), pantsLight.copy(alpha = 0.6f))
        for (side in listOf(-1f, 1f)) {
            line(Path().apply {
                moveTo(centerX + side * width, y(HipH + 0.02f))
                lineTo(legX(side) + side * u(legHalf * 0.93f), hem + u(0.02f))
            }, GearLime, u(0.012f))
        }
    }
}

/** Sigue la cadera: se ensancha con el cuerpo y cae hasta el muslo o la pantorrilla. */
private fun DrawScope.drawSkirt(p: AvatarPose) = with(p) {
    val long = bottom == "faldalarga"
    val waist = y(HipH + .048f) + drop(p)
    val hem = y(HipH + (KneeH - HipH) * if (long) 1.32f else .60f) + drop(p) * .75f
    val half = u(hipF * 1.035f)
    val flare = u(hipF + (if (long) .034f else .044f) + .034f * move.baja + .045f * move.abre)
    val pleats = if (long) 5 else 7
    fun column(i: Float) = -1f + 2f * i / pleats
    fun point(k: Float, f: Float) = Offset(
        centerX + k * (half + (flare - half) * f.pow(.72f)),
        waist + (hem - waist) * f + if (f == 1f) u(.010f) * (1f - k * k) else 0f
    )
    fun side(k: Float) = listOf(point(k, 0f), point(k, .35f), point(k, .7f), point(k, 1f))

    val skirt = curve(side(-1f)).apply {
        for (i in 1..pleats) {
            val mid = point(column(i - .5f), 1f)
            val end = point(column(i.toFloat()), 1f)
            quadraticTo(mid.x, mid.y + u(if (long) .006f else .011f), end.x, end.y)
        }
        smooth(side(1f).reversed(), join = true)
        close()
    }
    drawPath(skirt, pants)
    clipPath(skirt) {
        for (i in 0 until pleats) {
            val from = point(column(i.toFloat()), .12f)
            val low = point(column(i.toFloat()), 1f)
            val next = point(column(i + .42f), 1f)
            drawPath(Path().apply {
                moveTo(from.x, from.y)
                lineTo(low.x, low.y + u(.02f))
                lineTo(next.x, next.y + u(.02f))
                close()
            }, if (i < pleats / 2f) pantsLight.copy(alpha = .75f) else Color.Black.copy(alpha = .20f))
        }
        val middle = Offset(centerX, waist + (hem - waist) * .90f + u(.010f))
        line(curve(listOf(point(-1f, .90f), middle, point(1f, .90f))), if (matching) Color.White else GearLime, u(.008f))
    }
}
