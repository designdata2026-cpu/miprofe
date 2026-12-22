package com.miprofe.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.miprofe.app.ui.theme.MiProfeLime

private val BandShade = Color(0xFF6FB400)

private fun AvatarPose.strand(vararg points: Float) = curve(head(points))
private fun AvatarPose.lock(vararg points: Float) = curve(head(points), closed = true)

internal fun DrawScope.drawAvatarBackHair(p: AvatarPose) = with(p) {
    val r = headR
    if (pelo == "largo") {
        drawPath(lock(-.86f, -.6f, -1.10f, .1f, -1.06f, .8f, -1.24f, 1.5f, -.98f, 2.12f, -.5f, 2.02f, 0f, 2.2f, .52f, 2.0f, 1.0f, 2.14f, 1.22f, 1.46f, 1.05f, .8f, 1.10f, .1f, .86f, -.6f, 0f, -1.1f), hairColor)
        line(strand(.92f, .7f, 1.02f, 1.4f, .82f, 1.98f), hairShade.copy(alpha = .55f), r * .07f)
        line(strand(-.94f, .7f, -1.04f, 1.4f, -.86f, 1.96f), hairShade.copy(alpha = .55f), r * .07f)
    }
    if (pelo == "recogido") {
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
    if (isAthletic) {
        line(strand(-.80f, -.38f, -.42f, -.485f, 0f, -.515f, .42f, -.485f, .80f, -.38f), MiProfeLime, r * .165f, StrokeCap.Butt)
        line(strand(.40f, -.487f, .62f, -.445f, .80f, -.38f), BandShade.copy(alpha = .7f), r * .165f, StrokeCap.Butt)
    }
}
