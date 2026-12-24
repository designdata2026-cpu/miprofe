package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.miprofe.app.ui.theme.MiProfeLime

private val BandShade = Color(0xFF6FB400)
private val Frame = Color(0xFF17181C)
private val Headset = Color(0xFF25262B)

/** Rizos como círculos: x, y y radio en radios de cabeza. */
private fun DrawScope.curls(p: AvatarPose, color: Color, vararg xyr: Float) {
    for (i in xyr.indices step 3) {
        val radius = xyr[i + 2] * p.headR
        oval(p.head(xyr[i], xyr[i + 1]), radius, radius, color)
    }
}


private fun AvatarPose.strand(vararg points: Float) = curve(head(points))
private fun AvatarPose.lock(vararg points: Float) = curve(head(points), closed = true)

internal fun DrawScope.drawAvatarBackHair(p: AvatarPose) = with(p) {
    val r = headR
    if (pelo == "largo") {
        drawPath(lock(-.86f, -.6f, -1.10f, .1f, -1.06f, .8f, -1.24f, 1.5f, -.98f, 2.12f, -.5f, 2.02f, 0f, 2.2f, .52f, 2.0f, 1.0f, 2.14f, 1.22f, 1.46f, 1.05f, .8f, 1.10f, .1f, .86f, -.6f, 0f, -1.1f), hairColor)
        line(strand(.92f, .7f, 1.02f, 1.4f, .82f, 1.98f), hairShade.copy(alpha = .55f), r * .07f)
        line(strand(-.94f, .7f, -1.04f, 1.4f, -.86f, 1.96f), hairShade.copy(alpha = .55f), r * .07f)
    }
    if (pelo == "crespo") {
        curls(p, hairColor,
            -.98f, .12f, .30f, -1.10f, -.22f, .36f, -1.02f, -.66f, .40f,
            1.02f, -.66f, .40f, 1.10f, -.22f, .36f, .98f, .12f, .30f)
        if (accesorio != "gorra") curls(p, hairColor, -.70f, -1.02f, .42f, -.26f, -1.20f, .42f, .24f, -1.22f, .42f, .70f, -1.02f, .42f)
    }
    // El moño no cabe bajo la gorra.
    if (pelo == "recogido" && accesorio != "gorra") {
        drawPath(lock(-.36f, -1.12f, -.46f, -1.50f, -.12f, -1.76f, .30f, -1.70f, .50f, -1.38f, .34f, -1.06f), hairColor)
        line(strand(-.24f, -1.44f, .02f, -1.60f, .30f, -1.48f), hairShade.copy(alpha = .8f), r * .08f)
    }
}

/** Pelo sobre la frente y, en la figura atlética, la banda. */
internal fun DrawScope.drawAvatarTopHair(p: AvatarPose) = with(p) {
    val r = headR
    when (pelo) {
        "corto" -> {
            val line0 = -recede * .30f
            drawPath(lock(-.80f, -.34f, -.93f, -.66f, -.80f, -1.02f, -.46f, -1.22f + recede * .1f, -.02f, -1.25f + recede * .12f, .42f, -1.30f + recede * .18f, .80f, -1.08f, .92f, -.70f, .79f, -.34f, .72f, -.52f, .60f, -.66f + line0, .30f, -.60f + line0, .02f, -.70f + line0, -.30f, -.58f + line0, -.58f, -.62f + line0, -.72f, -.50f), hairColor)
            if (recede < .7f) {
                line(strand(-.52f, -.86f, -.16f, -1.06f, .26f, -1.02f), hairShade.copy(alpha = .8f), r * .075f)
                line(strand(.02f, -.88f, .34f, -.94f, .60f, -.84f), hairShade.copy(alpha = .6f), r * .06f)
            }
        }
        "recogido" -> {
            drawPath(lock(-.85f, .10f, -.93f, -.45f, -.72f, -.98f, -.25f, -1.20f, .25f, -1.20f, .72f, -.98f, .93f, -.45f, .85f, .10f, .77f, -.12f, .62f, -.44f, .30f, -.64f, -.06f, -.72f, -.38f, -.62f, -.64f, -.42f, -.77f, -.12f), hairColor)
            line(strand(-.56f, -.62f, -.30f, -.94f, -.02f, -1.10f), hairShade.copy(alpha = .75f), r * .06f)
            line(strand(.58f, -.62f, .38f, -.92f, .14f, -1.10f), hairShade.copy(alpha = .6f), r * .06f)
            line(strand(-.80f, .02f, -.86f, .26f, -.79f, .46f), hairColor, r * .075f)
        }
        "largo" -> {
            drawPath(lock(-.20f, -.86f, -.62f, -.56f, -.79f, -.10f, -.82f, .40f, -.92f, .86f, -.80f, 1.36f, -1.06f, 1.62f, -1.22f, 1.16f, -1.10f, .60f, -1.12f, 0f, -1.02f, -.66f, -.66f, -1.10f, -.10f, -1.24f, .50f, -1.16f, .92f, -.78f, 1.10f, -.10f, 1.08f, .58f, 1.20f, 1.10f, 1.04f, 1.48f, .86f, 1.06f, .84f, .42f, .80f, -.10f, .62f, -.52f, .22f, -.80f), hairColor)
            line(strand(-.30f, -1.0f, -.80f, -.62f, -.97f, 0f, -.98f, .6f), hairShade.copy(alpha = .7f), r * .07f)
            line(strand(.16f, -1.02f, .70f, -.76f, .95f, -.1f, .96f, .5f), hairShade.copy(alpha = .55f), r * .06f)
        }
    }
    if (pelo == "crespo") {
        if (accesorio == "gorra") {
            curls(p, hairColor, -.84f, -.30f, .17f, .84f, -.30f, .17f)
        } else {
            curls(p, hairColor,
                -.86f, -.34f, .20f, -.72f, -.66f, .27f, -.40f, -.86f, .29f, -.02f, -.92f, .30f, .38f, -.87f, .29f,
                .71f, -.67f, .27f, .86f, -.34f, .20f, -.50f, -1.12f, .32f, 0f, -1.20f, .34f, .50f, -1.12f, .32f)
            val rings = floatArrayOf(-.62f, -.98f, -.16f, -1.22f, .30f, -1.06f, .66f, -.80f, -.86f, -.52f)
            for (i in rings.indices step 2) {
                val a = rings[i]
                val b = rings[i + 1]
                line(strand(a - .12f, b + .05f, a - .02f, b - .07f, a + .11f, b - .01f), hairShade.copy(alpha = .8f), r * .055f)
            }
        }
    }
    when (accesorio) {
        "gafas" -> drawGlasses(p)
        "gorra" -> drawCap(p)
        "audifonos" -> drawHeadphones(p)
    }
    // La figura atlética lleva la banda, salvo bajo una gorra.
    if ((isAthletic && accesorio != "gorra") || accesorio == "cinta") {
        line(strand(-.80f, -.38f, -.42f, -.485f, 0f, -.515f, .42f, -.485f, .80f, -.38f), MiProfeLime, r * .165f, StrokeCap.Butt)
        line(strand(.40f, -.487f, .62f, -.445f, .80f, -.38f), BandShade.copy(alpha = .7f), r * .165f, StrokeCap.Butt)
    }
}

private fun DrawScope.drawGlasses(p: AvatarPose) = with(p) {
    val r = headR
    for (side in listOf(-1f, 1f)) {
        val corner = head(side * .33f - .215f, -.155f)
        val size = Size(r * .43f, r * .39f)
        val round = CornerRadius(r * .15f)
        drawRoundRect(Color.White.copy(alpha = .2f), corner, size, round)
        drawRoundRect(Frame, corner, size, round, style = Stroke(r * .062f))
        line(strand(side * .545f, -.02f, side * .70f, -.05f, side * .84f, -.03f), Frame, r * .055f)
    }
    line(strand(-.115f, 0f, 0f, -.045f, .115f, 0f), Frame, r * .055f)
}

/** Del color de la camiseta, con la doble flecha del logo. */
private fun DrawScope.drawCap(p: AvatarPose) = with(p) {
    val r = headR
    drawPath(lock(-.95f, -.36f, -1.0f, -.74f, -.74f, -1.22f, -.28f, -1.44f, .28f, -1.44f, .74f, -1.22f, 1.0f, -.74f, .95f, -.36f, .48f, -.53f, 0f, -.58f, -.48f, -.53f), shirt)
    drawPath(lock(.30f, -1.42f, .74f, -1.22f, 1.0f, -.74f, .95f, -.36f, .62f, -.48f, .66f, -.9f), shirtDark.copy(alpha = .6f))
    drawPath(lock(-.80f, -.47f, -.40f, -.60f, 0f, -.64f, .40f, -.60f, .80f, -.47f, .98f, -.24f, .52f, -.33f, 0f, -.37f, -.52f, -.33f, -.98f, -.24f), shirtDark)
    line(strand(-.72f, -.47f, 0f, -.60f, .72f, -.47f), MiProfeLime, r * .05f)
    for ((shift, color) in listOf(0f to Color.White, .17f to MiProfeLime)) {
        val start = head(shift - .14f, -1.12f)
        val arrow = Path().apply {
            moveTo(start.x, start.y)
            relativeLineTo(r * .13f, r * .13f)
            relativeLineTo(-r * .13f, r * .13f)
        }
        drawPath(arrow, color, style = Stroke(r * .075f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
    }
}

private fun DrawScope.drawHeadphones(p: AvatarPose) = with(p) {
    val r = headR
    line(strand(-.96f, -.02f, -1.02f, -.62f, -.66f, -1.22f, 0f, -1.44f, .66f, -1.22f, 1.02f, -.62f, .96f, -.02f), Headset, r * .13f)
    for (side in listOf(-1f, 1f)) {
        oval(head(side * .96f, .06f), r * .17f, r * .27f, Headset)
        oval(head(side * 1.0f, .06f), r * .07f, r * .15f, MiProfeLime)
    }
}
