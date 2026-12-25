package com.miprofe.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath

private val DarkLipDepth = Color(0xFF170A07)
private val MouthInside = Color(0xFF5B1F1F)
private val LipDepth = Color(0xFF3A1712)
private val BrowDepth = Color(0xFF231F20)

/** Orejas y cara, con el pelo corto o rapado que queda pegado a la piel. */
internal fun DrawScope.drawAvatarHead(p: AvatarPose) = with(p) {
    val r = headR
    for (side in listOf(-1f, 1f)) {
        val ear = head(side * .82f, .06f)
        oval(ear, r * .15f, r * .23f, skinBase)
        if (side > 0) oval(ear.copy(x = ear.x + r * .03f, y = ear.y + r * .02f), r * .12f, r * .19f, skinShadow.copy(alpha = .6f))
        line(curve(head(floatArrayOf(side * .86f, -.06f, side * .90f, .05f, side * .84f, .16f))), skinShadow, r * .045f)
    }

    val cheek = .78f + softness * .07f + mass * .02f
    val jaw = mix(.60f, .50f) + softness * .13f + tone * mix(.04f, 0f)
    val chin = mix(.27f, .20f) + softness * .05f
    val face = curve(head(floatArrayOf(
        0f, -1f, .46f, -.88f, .76f, -.48f, .81f, -.05f, cheek, .32f, jaw, .72f, chin, .965f, 0f, 1.0f,
        -chin, .965f, -jaw, .72f, -cheek, .32f, -.81f, -.05f, -.76f, -.48f, -.46f, -.88f
    )), closed = true)
    drawPath(face, skinBase)

    clipPath(face) {
        fun area(vararg points: Float) = curve(head(points), closed = true)
        drawPath(area(.44f, -1.1f, .60f, -.4f, .60f, .2f, .38f, .72f, .02f, 1.08f, 1.2f, 1.1f, 1.2f, -1f), skinShadow.copy(alpha = .42f))
        // Dos óvalos, uno dentro del otro, dejan el borde suave.
        for (side in listOf(-1f, 1f)) {
            oval(head(side * .47f, .35f), r * .215f, r * .140f, blush.copy(alpha = blushAlpha * .45f))
            oval(head(side * .47f, .35f), r * .145f, r * .088f, blush.copy(alpha = blushAlpha * .62f))
        }
        if (pelo == "degradado" || pelo == "copete") {
            drawPath(area(-1.0f, .10f, -1.1f, -1f, 1.1f, -1f, 1.0f, .10f, .79f, .06f, .72f, -.3f, .60f, -.7f, -.60f, -.7f, -.72f, -.3f, -.79f, .06f), hairColor.copy(alpha = .34f))
            drawPath(area(-1.0f, -.22f, -1.1f, -1f, 1.1f, -1f, 1.0f, -.22f, .74f, -.30f, .60f, -.7f, -.60f, -.7f, -.74f, -.30f), hairColor.copy(alpha = .5f))
        }
        if (pelo == "rapado") {
            drawPath(area(
                -1.0f, .06f, -1.1f, -1.2f, 1.1f, -1.2f, 1.0f, .06f, .77f, .04f, .70f, -.34f, .52f, -.56f - recede * .2f,
                .2f, -.58f - recede * .26f, -.2f, -.58f - recede * .26f, -.52f, -.56f - recede * .2f, -.70f, -.34f, -.77f, .04f
            ), hairColor.copy(alpha = .62f))
        }
        if (pelo == "corto" || pelo == "lado") {
            drawPath(area(-1.0f, .16f, -1.1f, -1f, 1.1f, -1f, 1.0f, .16f, .78f, .12f, .70f, -.3f, .60f, -.7f, -.60f, -.7f, -.70f, -.3f, -.78f, .12f), hairColor.copy(alpha = .72f))
        }
        if (barba == "sombra" || barba == "corta" || barba == "tupida" || barba == "larga") {
            val thick = barba == "tupida" || barba == "larga"
            val beard = area(-1.1f, -.02f, -.77f, .06f, -.66f, .34f, -.44f, .47f, -.24f, .41f, 0f, .385f, .24f, .41f, .44f, .47f, .66f, .34f, .77f, .06f, 1.1f, -.02f, 1.2f, 1.2f, -1.2f, 1.2f)
            drawPath(beard, blend(hairColor, BrowDepth, .12f).copy(alpha = if (thick) .94f else if (barba == "sombra") .17f else .42f))
            // La tupida deja libre la boca, que se dibuja encima.
            if (thick) oval(head(.01f, .575f), r * .33f, r * .105f, skinBase)
        }
    }

    // Las barbas que sobresalen de la cara o van sueltas.
    val beardColor = blend(hairColor, BrowDepth, .12f)
    fun shape(vararg points: Float) = curve(head(points), closed = true)
    when (barba) {
        "larga" -> {
            drawPath(shape(-.80f, .04f, -.86f, .52f, -.70f, 1.04f, -.36f, 1.42f, 0f, 1.54f, .36f, 1.42f, .70f, 1.04f, .86f, .52f, .80f, .04f, .68f, .36f, .44f, .48f, .24f, .41f, 0f, .385f, -.24f, .41f, -.44f, .48f, -.68f, .36f), beardColor)
            oval(head(.01f, .575f), r * .33f, r * .105f, skinBase)
            line(curve(head(floatArrayOf(-.40f, .86f, -.28f, 1.12f, -.10f, 1.30f))), hairShade.copy(alpha = .55f), r * .05f)
            line(curve(head(floatArrayOf(.44f, .84f, .34f, 1.10f, .18f, 1.28f))), hairShade.copy(alpha = .45f), r * .05f)
        }
        "candado" -> {
            drawPath(shape(-.36f, .46f, -.16f, .375f, 0f, .40f, .16f, .375f, .36f, .46f, .41f, .68f, .26f, .95f, 0f, 1.02f, -.26f, .95f, -.41f, .68f), beardColor.copy(alpha = .95f))
            oval(head(.01f, .585f), r * .27f, r * .13f, skinBase)
        }
        "bigote" -> drawPath(shape(-.40f, .51f, -.27f, .42f, -.13f, .365f, 0f, .395f, .13f, .365f, .27f, .42f, .40f, .51f, .22f, .50f, 0f, .475f, -.22f, .50f), beardColor)
    }
}

internal fun DrawScope.drawAvatarFace(p: AvatarPose) = with(p) {
    val r = headR
    fun strand(vararg points: Float) = curve(head(points))
    val eyeY = .03f
    val brow = if (pelo == "rapado" || gray < .5f) blend(hairColor, BrowDepth, .25f) else hairColor

    for (side in listOf(-1f, 1f)) {
        val x = side * .33f
        drawPath(curve(head(floatArrayOf(
            side * .16f, -.285f, x, -.325f - fem * .02f, side * .51f, -.215f,
            side * .34f, -.255f + fem * .012f, side * .17f, -.225f - fem * .01f
        )), closed = true), brow)

        val eye = head(x, eyeY)
        val rx = r * (.082f + youth * .008f)
        val ry = r * (.118f + youth * .010f)
        if (eyesClosed) {
            line(strand(x - .11f, eyeY + .01f, x, eyeY + .075f, x + .11f, eyeY + .01f), FaceInk, r * .055f)
            continue
        }
        // En piel oscura un halo claro separa el ojo de la piel.
        if (darkSkin) oval(eye, rx * 1.42f, ry * 1.24f, blend(skinLight, Color.White, .55f).copy(alpha = .75f))
        oval(eye, rx, ry, FaceInk)
        oval(eye.copy(x = eye.x - rx * .30f, y = eye.y - ry * .36f), rx * .36f, ry * .32f, Color.White)
        if (isFemale) {
            line(strand(x - .135f, eyeY - .03f, x - .05f, eyeY - .135f, x + .06f, eyeY - .135f, x + .135f, eyeY - .03f), FaceInk, r * .045f)
            line(strand(side * .455f, eyeY - .045f, side * .53f, eyeY - .115f), FaceInk, r * .042f)
        }
    }

    // Nariz y boca
    line(strand(.02f, .16f, .085f, .29f, 0f, .335f, -.06f, .315f), skinInk.copy(alpha = .75f), r * .05f)
    if (mouthOpen) {
        drawPath(curve(head(floatArrayOf(-.25f, .50f, 0f, .545f, .25f, .50f, .15f, .70f, 0f, .745f, -.15f, .70f)), closed = true), MouthInside)
        drawPath(curve(head(floatArrayOf(-.20f, .515f, 0f, .55f, .20f, .515f, .14f, .585f, -.14f, .585f)), closed = true), Color.White)
    } else {
        val lips = if (isFemale) lip else blend(skinInk, if (darkSkin) DarkLipDepth else LipDepth, .45f)
        line(strand(-.23f, .52f, -.10f, .605f, .08f, .615f, .25f, .505f), lips, r * if (isFemale) .070f else .062f)
        if (!isFemale) line(strand(.25f, .505f, .285f, .485f), skinInk, r * .04f)
    }

    if (wrinkles > .02f) {
        val ink = skinInk.copy(alpha = .7f * wrinkles)
        line(strand(-.30f, -.50f, 0f, -.54f, .30f, -.50f), ink, r * .03f)
        for (side in listOf(-1f, 1f)) {
            line(strand(side * .33f, .35f, side * .43f, .47f, side * .42f, .60f), ink, r * .035f)
            line(strand(side * .56f, .02f, side * .68f, -.03f), ink, r * .03f)
            line(strand(side * .56f, .08f, side * .68f, .10f), ink, r * .03f)
        }
    }
}
