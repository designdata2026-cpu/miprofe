package com.miprofe.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.miprofe.app.ui.theme.MiProfeLime

private val BandShade = Color(0xFF6FB400)
private val Frame = Color(0xFF17181C)
private val Lens = Color(0xFF8B93A1)
private val Gold = Color(0xFFE0B030)

/** Rizos como círculos: x, y y radio en radios de cabeza. */
private fun DrawScope.curls(p: AvatarPose, color: Color, vararg xyr: Float) {
    for (i in xyr.indices step 3) {
        val radius = xyr[i + 2] * p.headR
        oval(p.head(xyr[i], xyr[i + 1]), radius, radius, color)
    }
}


private fun AvatarPose.strand(vararg points: Float) = curve(head(points))
private fun AvatarPose.lock(vararg points: Float) = curve(head(points), closed = true)

/** Un mechón o línea: el ancho va en radios de cabeza. */
private fun DrawScope.wisp(p: AvatarPose, color: Color, width: Float, vararg points: Float) =
    line(curve(p.head(points)), color, p.headR * width)

internal fun DrawScope.drawAvatarBackHair(p: AvatarPose) = with(p) {
    when (pelo) {
        "largo" -> {
            drawPath(lock(-.86f, -.6f, -1.10f, .1f, -1.06f, .8f, -1.24f, 1.5f, -.98f, 2.12f, -.5f, 2.02f, 0f, 2.2f, .52f, 2.0f, 1.0f, 2.14f, 1.22f, 1.46f, 1.05f, .8f, 1.10f, .1f, .86f, -.6f, 0f, -1.1f), hairColor)
            wisp(p, hairShade.copy(alpha = .55f), .07f, .92f, .7f, 1.02f, 1.4f, .82f, 1.98f)
            wisp(p, hairShade.copy(alpha = .55f), .07f, -.94f, .7f, -1.04f, 1.4f, -.86f, 1.96f)
        }
        "crespo" -> {
            curls(p, hairColor,
                -.98f, .12f, .30f, -1.10f, -.22f, .36f, -1.02f, -.66f, .40f,
                1.02f, -.66f, .40f, 1.10f, -.22f, .36f, .98f, .12f, .30f)
            if (!covered) curls(p, hairColor, -.70f, -1.02f, .42f, -.26f, -1.20f, .42f, .24f, -1.22f, .42f, .70f, -1.02f, .42f)
        }
        // El moño no cabe bajo una gorra.
        "recogido" -> if (!covered) {
            drawPath(lock(-.36f, -1.12f, -.46f, -1.50f, -.12f, -1.76f, .30f, -1.70f, .50f, -1.38f, .34f, -1.06f), hairColor)
            wisp(p, hairShade.copy(alpha = .8f), .08f, -.24f, -1.44f, .02f, -1.60f, .30f, -1.48f)
        }
        "medio" -> drawPath(lock(-.86f, -.6f, -1.12f, 0f, -1.06f, .56f, -.74f, .92f, 0f, .84f, .74f, .92f, 1.06f, .56f, 1.12f, 0f, .86f, -.6f, 0f, -1.1f), hairColor)
        "melena" -> drawPath(lock(-.9f, -.6f, -1.14f, 0f, -1.17f, .62f, -1.04f, 1.06f, -.6f, 1.12f, 0f, 1.0f, .6f, 1.12f, 1.04f, 1.06f, 1.17f, .62f, 1.14f, 0f, .9f, -.6f, 0f, -1.1f), hairColor)
        "flequillo" -> drawPath(lock(-.9f, -.6f, -1.12f, .1f, -1.14f, 1.0f, -1.12f, 1.86f, -.6f, 1.98f, 0f, 1.9f, .6f, 1.98f, 1.12f, 1.86f, 1.14f, 1.0f, 1.12f, .1f, .9f, -.6f, 0f, -1.1f), hairColor)
        "rizado" -> {
            curls(p, hairColor,
                -1.04f, -.40f, .34f, 1.04f, -.40f, .34f, -1.14f, .08f, .38f, 1.14f, .08f, .38f,
                -1.16f, .58f, .40f, 1.16f, .58f, .40f, -1.10f, 1.08f, .40f, 1.10f, 1.08f, .40f,
                -.86f, 1.50f, .38f, .86f, 1.50f, .38f, -.50f, 1.30f, .42f, .50f, 1.30f, .42f)
            if (!covered) curls(p, hairColor, -.62f, -1.02f, .34f, -.2f, -1.14f, .34f, .24f, -1.14f, .34f, .66f, -1.0f, .34f)
        }
        "cola" -> {
            // Bajo una gorra la cola sale más abajo.
            val k = if (covered) .55f else 0f
            drawPath(lock(.30f, -1.14f + k, .72f, -1.62f + k, 1.22f, -1.46f + k, 1.52f, -.84f + k, 1.50f, -.10f, 1.34f, .52f, 1.42f, 1.06f, 1.08f, .66f, 1.02f, 0f, 1.0f, -.50f + k * .4f, .78f, -.86f + k), hairColor)
            wisp(p, hairShade.copy(alpha = .65f), .07f, .74f, -1.36f + k, 1.18f, -1.14f + k, 1.32f, -.42f, 1.20f, .44f)
            wisp(p, MiProfeLime, .13f, .50f, -1.34f + k, .80f, -1.02f + k)
        }
        "trenzas" -> floatArrayOf(-.98f, -.80f, -.60f, .60f, .80f, .98f).forEachIndexed { i, x ->
            wisp(p, if (i % 2 == 1) hairColor else blend(hairColor, Color.Black, .22f), .19f,
                x * .9f, -.6f, x * 1.10f, .1f, x * 1.13f, .62f, x * 1.06f, 1.06f + (i % 2) * .16f)
        }
    }
}

/** Pelo sobre la frente. */
private fun DrawScope.drawHairstyle(p: AvatarPose) = with(p) {
    val r = headR
    val shine = hairShade
    val dark = blend(hairColor, Color.Black, .45f)
    val hairline = -recede * .30f
    when (pelo) {
        "corto" -> {
            drawPath(lock(-.80f, -.34f, -.93f, -.66f, -.80f, -1.02f, -.46f, -1.22f + recede * .1f, -.02f, -1.25f + recede * .12f, .42f, -1.30f + recede * .18f, .80f, -1.08f, .92f, -.70f, .79f, -.34f, .72f, -.52f, .60f, -.66f + hairline, .30f, -.60f + hairline, .02f, -.70f + hairline, -.30f, -.58f + hairline, -.58f, -.62f + hairline, -.72f, -.50f), hairColor)
            if (recede < .7f) {
                wisp(p, shine.copy(alpha = .8f), .075f, -.52f, -.86f, -.16f, -1.06f, .26f, -1.02f)
                wisp(p, shine.copy(alpha = .6f), .06f, .02f, -.88f, .34f, -.94f, .60f, -.84f)
            }
        }
        "recogido", "cola", "trenza" -> {
            drawPath(lock(-.85f, .10f, -.93f, -.45f, -.72f, -.98f, -.25f, -1.20f, .25f, -1.20f, .72f, -.98f, .93f, -.45f, .85f, .10f, .77f, -.12f, .62f, -.44f, .30f, -.64f, -.06f, -.72f, -.38f, -.62f, -.64f, -.42f, -.77f, -.12f), hairColor)
            wisp(p, shine.copy(alpha = .75f), .06f, -.56f, -.62f, -.30f, -.94f, -.02f, -1.10f)
            wisp(p, shine.copy(alpha = .6f), .06f, .58f, -.62f, .38f, -.92f, .14f, -1.10f)
            wisp(p, hairColor, .075f, -.80f, .02f, -.86f, .26f, -.79f, .46f)
            if (pelo == "trenza") drawSideBraid(p)
        }
        "calvo" -> if (!covered) wisp(p, skinLight.copy(alpha = .9f), .09f, -.44f, -.74f, -.20f, -.88f, .06f, -.90f)
        "degradado" -> if (!covered) {
            drawPath(lock(-.76f, -.50f, -.86f, -.82f, -.70f, -1.16f, -.28f, -1.31f, .28f, -1.33f, .72f, -1.17f, .87f, -.82f, .76f, -.50f, .64f, -.62f + hairline, .32f, -.66f + hairline, 0f, -.645f + hairline, -.32f, -.66f + hairline, -.64f, -.62f + hairline), hairColor)
            val tufts = floatArrayOf(-.46f, -.92f, -.14f, -1.04f, .18f, -1.06f, .50f, -.94f, -.28f, -.78f, .30f, -.80f)
            for (i in tufts.indices step 2) {
                val a = tufts[i]
                val b = tufts[i + 1]
                wisp(p, shine.copy(alpha = .7f), .055f, a - .07f, b + .07f, a + .02f, b - .05f, a + .10f, b - .09f)
            }
        }
        "copete" -> if (!covered) {
            drawPath(lock(-.77f, -.48f, -.90f, -.88f, -.78f, -1.26f, -.40f, -1.56f, .14f, -1.72f, .64f, -1.60f, .95f, -1.20f, .90f, -.80f, .77f, -.48f, .62f, -.70f, .28f, -.84f, -.12f, -.80f, -.46f, -.68f, -.66f, -.60f), hairColor)
            wisp(p, shine.copy(alpha = .8f), .08f, -.56f, -.80f, -.34f, -1.18f, .10f, -1.44f, .48f, -1.42f)
            wisp(p, shine.copy(alpha = .65f), .065f, -.18f, -.92f, .10f, -1.16f, .52f, -1.22f)
            wisp(p, shine.copy(alpha = .5f), .055f, .24f, -.94f, .50f, -1.02f, .72f, -.96f)
        }
        "lado" -> {
            drawPath(lock(-.82f, -.16f, -.95f, -.60f, -.84f, -1.00f, -.50f, -1.22f, .06f, -1.34f, .60f, -1.22f, .94f, -.80f, .84f, -.16f, .75f, -.38f, .68f, -.56f, .40f, -.47f, .02f, -.52f, -.28f, -.70f, -.44f, -.90f, -.56f, -.62f, -.73f, -.42f), hairColor)
            wisp(p, blend(hairColor, Color.Black, .4f), .05f, -.44f, -.88f, -.50f, -1.04f, -.47f, -1.20f)
            wisp(p, shine.copy(alpha = .7f), .07f, -.30f, -.92f, .10f, -.76f, .52f, -.70f)
            wisp(p, shine.copy(alpha = .6f), .06f, -.32f, -1.08f, .14f, -1.02f, .62f, -.88f)
        }
        "afro" -> {
            if (covered) {
                drawPath(lock(-.84f, .04f, -.98f, -.36f, -.80f, -.7f, .80f, -.7f, .98f, -.36f, .84f, .04f, .76f, -.2f, .72f, -.5f, -.72f, -.5f, -.76f, -.2f), hairColor)
            } else {
                drawPath(lock(-.84f, .04f, -1.04f, -.36f, -1.05f, -.86f, -.74f, -1.32f, -.26f, -1.52f, .26f, -1.52f, .74f, -1.32f, 1.05f, -.86f, 1.04f, -.36f, .84f, .04f, .77f, -.18f, .73f, -.50f, .38f, -.60f, 0f, -.62f, -.38f, -.60f, -.73f, -.50f, -.77f, -.18f), hairColor)
                val coils = floatArrayOf(-.72f, -.82f, -.44f, -1.14f, -.08f, -1.32f, .30f, -1.20f, .62f, -.96f, -.30f, -.84f, .10f, -.96f, .42f, -.78f, .84f, -.62f, -.88f, -.52f)
                for (i in coils.indices step 2) {
                    val a = coils[i]
                    val b = coils[i + 1]
                    wisp(p, shine.copy(alpha = .75f), .05f, a - .06f, b + .02f, a, b - .05f, a + .06f, b + .02f)
                }
            }
        }
        "trenzas" -> {
            drawPath(lock(-.84f, 0f, -.96f, -.46f, -.76f, -.98f, -.26f, -1.22f, .26f, -1.22f, .76f, -.98f, .96f, -.46f, .84f, 0f, .75f, -.30f, .56f, -.56f, .28f, -.68f, 0f, -.70f, -.28f, -.68f, -.56f, -.56f, -.75f, -.30f), hairColor)
            if (!covered) for (x in floatArrayOf(-.62f, -.36f, -.12f, .12f, .36f, .62f)) {
                wisp(p, dark, .035f, x * .86f, -.62f - (1f - kotlin.math.abs(x)) * .08f, x * .9f, -.92f, x * .55f, -1.17f)
            }
            for (k in listOf(-1f, 1f)) {
                wisp(p, hairColor, .19f, k * .86f, -.30f, k * .97f, .16f, k * .95f, .60f, k * .99f, .92f)
                wisp(p, blend(hairColor, Color.Black, .2f), .15f, k * .80f, -.42f, k * .83f, .10f, k * .80f, .46f, k * .84f, .74f)
                wisp(p, MiProfeLime, .17f, k * .975f, .74f, k * .985f, .84f)
                for (i in 0..3) wisp(p, shine.copy(alpha = .6f), .03f, k * .97f - .07f, .02f + i * .18f, k * .97f + .07f, .08f + i * .18f)
            }
        }
        "medio" -> {
            drawPath(lock(.10f, -.92f, -.34f, -.70f, -.66f, -.34f, -.78f, .10f, -.84f, .50f, -.98f, .74f, -1.13f, .36f, -1.10f, -.30f, -.94f, -.88f, -.52f, -1.24f, .06f, -1.34f, .60f, -1.20f, .98f, -.80f, 1.12f, -.26f, 1.13f, .36f, .98f, .74f, .86f, .46f, .80f, .06f, .70f, -.34f, .44f, -.70f), hairColor)
            wisp(p, shine.copy(alpha = .7f), .07f, -.10f, -1.02f, -.58f, -.76f, -.88f, -.24f, -.96f, .36f)
            wisp(p, shine.copy(alpha = .6f), .06f, .26f, -1.06f, .70f, -.78f, .93f, -.22f, .98f, .36f)
        }
        "melena" -> {
            drawPath(lock(-.32f, -.94f, -.64f, -.56f, -.79f, -.08f, -.78f, .46f, -.70f, .94f, -.96f, 1.10f, -1.17f, .80f, -1.15f, .02f, -1.02f, -.66f, -.64f, -1.12f, 0f, -1.28f, .62f, -1.14f, 1.02f, -.66f, 1.15f, .02f, 1.17f, .80f, .96f, 1.10f, .70f, .94f, .78f, .46f, .80f, 0f, .70f, -.36f, .36f, -.52f, 0f, -.70f), hairColor)
            wisp(p, shine.copy(alpha = .7f), .07f, -.42f, -1.02f, -.82f, -.60f, -.97f, 0f, -.96f, .72f)
            wisp(p, shine.copy(alpha = .65f), .065f, -.10f, -1.04f, .40f, -.86f, .80f, -.52f, .96f, 0f)
        }
        "flequillo" -> {
            drawPath(lock(-.72f, -.42f, -.80f, .06f, -.82f, .70f, -.86f, 1.40f, -1.02f, 1.80f, -1.17f, 1.20f, -1.14f, .04f, -1.02f, -.66f, -.64f, -1.12f, 0f, -1.28f, .64f, -1.12f, 1.02f, -.66f, 1.14f, .04f, 1.17f, 1.20f, 1.02f, 1.80f, .86f, 1.40f, .82f, .70f, .80f, .06f, .72f, -.42f, .40f, -.39f, 0f, -.375f, -.40f, -.39f), hairColor)
            for (x in floatArrayOf(-.44f, -.16f, .14f, .42f)) {
                wisp(p, blend(hairColor, Color.Black, .35f).copy(alpha = .7f), .035f, x * .8f, -1.02f, x, -.74f, x * 1.04f, -.48f)
            }
            wisp(p, shine.copy(alpha = .7f), .07f, -.62f, -.98f, -.94f, -.40f, -1.0f, .40f, -.99f, 1.20f)
            wisp(p, shine.copy(alpha = .55f), .06f, .62f, -.98f, .94f, -.40f, 1.0f, .40f, .99f, 1.20f)
        }
        "rizado" -> {
            if (covered) {
                curls(p, hairColor, -.88f, -.26f, .19f, .88f, -.26f, .19f, -.98f, .16f, .22f, .98f, .16f, .22f)
            } else {
                curls(p, hairColor,
                    -.90f, -.20f, .21f, -.86f, -.54f, .27f, -.58f, -.82f, .28f, -.24f, -.92f, .26f, .14f, -.90f, .27f,
                    .50f, -.80f, .28f, .82f, -.56f, .28f, .92f, -.20f, .22f, -1.0f, .18f, .23f, 1.0f, .18f, .23f,
                    -1.0f, .62f, .25f, 1.0f, .62f, .25f, -.98f, 1.06f, .26f, .98f, 1.06f, .26f,
                    -.40f, -1.10f, .27f, .02f, -1.16f, .28f, .44f, -1.08f, .27f)
                ringlets(p, .12f, .055f, floatArrayOf(-.70f, -.86f, -.20f, -1.08f, .28f, -1.02f, .70f, -.72f, -.98f, -.30f, 1.0f, -.10f, -1.06f, .36f, 1.04f, .46f, -1.04f, .90f, 1.02f, .98f))
            }
        }
        "pixie" -> {
            drawPath(lock(-.84f, .18f, -.99f, -.30f, -.92f, -.84f, -.52f, -1.22f, .04f, -1.34f, .58f, -1.22f, .95f, -.80f, .98f, -.28f, .84f, .20f, .80f, -.06f, .74f, -.32f, .48f, -.29f, .16f, -.42f, -.14f, -.62f, -.34f, -.86f, -.50f, -.58f, -.72f, -.30f, -.78f, -.04f), hairColor)
            wisp(p, shine.copy(alpha = .75f), .075f, -.26f, -1.02f, .12f, -.76f, .62f, -.50f)
            wisp(p, shine.copy(alpha = .6f), .06f, -.12f, -1.16f, .38f, -.98f, .80f, -.62f)
            wisp(p, shine.copy(alpha = .5f), .05f, -.50f, -1.02f, -.76f, -.70f, -.84f, -.30f)
        }
        "largo" -> {
            drawPath(lock(-.20f, -.86f, -.62f, -.56f, -.79f, -.10f, -.82f, .40f, -.92f, .86f, -.80f, 1.36f, -1.06f, 1.62f, -1.22f, 1.16f, -1.10f, .60f, -1.12f, 0f, -1.02f, -.66f, -.66f, -1.10f, -.10f, -1.24f, .50f, -1.16f, .92f, -.78f, 1.10f, -.10f, 1.08f, .58f, 1.20f, 1.10f, 1.04f, 1.48f, .86f, 1.06f, .84f, .42f, .80f, -.10f, .62f, -.52f, .22f, -.80f), hairColor)
            line(strand(-.30f, -1.0f, -.80f, -.62f, -.97f, 0f, -.98f, .6f), shine.copy(alpha = .7f), r * .07f)
            line(strand(.16f, -1.02f, .70f, -.76f, .95f, -.1f, .96f, .5f), shine.copy(alpha = .55f), r * .06f)
        }
        "crespo" -> {
            if (covered) {
                curls(p, hairColor, -.84f, -.30f, .17f, .84f, -.30f, .17f)
            } else {
                curls(p, hairColor,
                    -.86f, -.34f, .20f, -.72f, -.66f, .27f, -.40f, -.86f, .29f, -.02f, -.92f, .30f, .38f, -.87f, .29f,
                    .71f, -.67f, .27f, .86f, -.34f, .20f, -.50f, -1.12f, .32f, 0f, -1.20f, .34f, .50f, -1.12f, .32f)
                ringlets(p, .12f, .055f, floatArrayOf(-.62f, -.98f, -.16f, -1.22f, .30f, -1.06f, .66f, -.80f, -.86f, -.52f))
            }
        }
    }
}

/** El brillo de cada rizo. */
private fun DrawScope.ringlets(p: AvatarPose, reach: Float, width: Float, at: FloatArray) {
    for (i in at.indices step 2) {
        val a = at[i]
        val b = at[i + 1]
        wisp(p, p.hairShade.copy(alpha = .8f), width, a - reach, b + .05f, a - .02f, b - .07f, a + reach - .01f, b - .01f)
    }
}

private fun DrawScope.drawSideBraid(p: AvatarPose) = with(p) {
    val r = headR
    wisp(p, hairColor, .26f, .80f, .02f, .86f, .24f, .90f, .40f)
    val knots = floatArrayOf(.84f, .34f, .98f, .64f, 1.04f, .96f, 1.02f, 1.28f, .94f, 1.58f, .84f, 1.86f)
    for (i in 0 until knots.size / 2) {
        val at = head(knots[i * 2], knots[i * 2 + 1])
        val odd = i % 2 == 1
        rotate(if (odd) 28f else -28f, at) {
            oval(at, r * (.24f - i * .016f), r * (.185f - i * .010f), if (odd) blend(hairColor, hairShade, .35f) else hairColor)
        }
    }
    wisp(p, MiProfeLime, .12f, .75f, 1.99f, .87f, 2.02f)
    drawPath(lock(.74f, 2.04f, .88f, 2.06f, .86f, 2.30f, .74f, 2.40f, .68f, 2.22f), hairColor)
}

/** Peinado, extras de la cabeza y, en la figura atlética, la banda. */
internal fun DrawScope.drawAvatarTopHair(p: AvatarPose) = with(p) {
    val r = headR
    drawHairstyle(p)
    if (wears("gafas")) drawGlasses(p)
    if (wears("sol")) drawSunglasses(p)
    if (wears("aretes")) for (side in listOf(-1f, 1f)) {
        drawCircle(Gold, r * .09f, head(side * .90f, .38f), style = Stroke(r * .045f))
    }
    if (wears("gorra")) drawCap(p)
    if (wears("atras")) drawBackwardsCap(p)
    if (wears("gorro")) drawBeanie(p)
    if (wears("audifonos")) drawHeadphones(p)
    // La figura atlética lleva la banda, salvo bajo una gorra.
    if ((isAthletic || wears("cinta")) && !covered) {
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

private fun DrawScope.drawSunglasses(p: AvatarPose) = with(p) {
    for (k in listOf(-1f, 1f)) {
        drawPath(lock(k * .12f, -.13f, k * .34f, -.165f, k * .58f, -.12f, k * .56f, .10f, k * .36f, .20f, k * .17f, .11f), Frame)
        wisp(p, Lens.copy(alpha = .9f), .05f, k * .22f, -.06f, k * .32f, -.09f)
        wisp(p, Frame, .055f, k * .56f, -.07f, k * .70f, -.08f, k * .84f, -.04f)
    }
    wisp(p, Frame, .06f, -.13f, -.08f, 0f, -.115f, .13f, -.08f)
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

/** La visera queda atrás: por delante se ve el ajuste con el pelo que asoma. */
private fun DrawScope.drawBackwardsCap(p: AvatarPose) = with(p) {
    drawPath(lock(-.95f, -.30f, -1.0f, -.74f, -.74f, -1.22f, -.28f, -1.44f, .28f, -1.44f, .74f, -1.22f, 1.0f, -.74f, .95f, -.30f, .48f, -.47f, 0f, -.52f, -.48f, -.47f), shirt)
    drawPath(lock(.30f, -1.42f, .74f, -1.22f, 1.0f, -.74f, .95f, -.30f, .62f, -.42f, .66f, -.9f), shirtDark.copy(alpha = .6f))
    drawPath(lock(-.34f, -.53f, -.26f, -.80f, 0f, -.90f, .26f, -.80f, .34f, -.53f, 0f, -.56f), if (pelo == "calvo") skinBase else hairColor)
    wisp(p, shirtDark, .10f, -.92f, -.33f, -.46f, -.49f, 0f, -.54f, .46f, -.49f, .92f, -.33f)
    wisp(p, MiProfeLime, .10f, -.30f, -.525f, 0f, -.545f, .30f, -.525f)
}

private fun DrawScope.drawBeanie(p: AvatarPose) = with(p) {
    drawPath(lock(-.92f, -.44f, -.96f, -.90f, -.68f, -1.36f, -.22f, -1.56f, .22f, -1.56f, .68f, -1.36f, .96f, -.90f, .92f, -.44f, 0f, -.62f), shirt)
    drawPath(lock(.24f, -1.55f, .68f, -1.36f, .96f, -.90f, .92f, -.44f, .62f, -.55f, .64f, -1.0f), shirtDark.copy(alpha = .55f))
    drawPath(lock(-.97f, -.40f, -1.0f, -.66f, -.5f, -.84f, 0f, -.88f, .5f, -.84f, 1.0f, -.66f, .97f, -.40f, .5f, -.54f, 0f, -.58f, -.5f, -.54f), shirtDark)
    for (x in floatArrayOf(-.7f, -.42f, -.14f, .14f, .42f, .7f)) {
        val lift = (1f - x * x) * .10f
        wisp(p, shirt.copy(alpha = .7f), .04f, x, -.50f - lift, x, -.76f - lift)
    }
    wisp(p, MiProfeLime, .045f, -.97f, -.40f, -.5f, -.54f, 0f, -.58f, .5f, -.54f, .97f, -.40f)
}

private fun DrawScope.drawHeadphones(p: AvatarPose) = with(p) {
    val r = headR
    line(strand(-.96f, -.02f, -1.02f, -.62f, -.66f, -1.22f, 0f, -1.44f, .66f, -1.22f, 1.02f, -.62f, .96f, -.02f), GearDark, r * .13f)
    for (side in listOf(-1f, 1f)) {
        oval(head(side * .96f, .06f), r * .17f, r * .27f, GearDark)
        oval(head(side * 1.0f, .06f), r * .07f, r * .15f, MiProfeLime)
    }
}
