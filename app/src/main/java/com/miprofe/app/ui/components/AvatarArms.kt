package com.miprofe.app.ui.components

import kotlin.math.abs
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.miprofe.app.ui.theme.GearLime
import kotlin.math.cos
import kotlin.math.sin

private val PlateOuter = Color(0xFF3A3F4A)
private val PlateInner = Color(0xFF4A505D)
private val BoardCheck = Color(0xFF5FA000)
private val BoardText = Color(0xFFA9ADB6)

internal fun DrawScope.drawAvatarArms(p: AvatarPose) = with(p) {
    // Los brazos se separan un poco cuando el tronco es más ancho.
    val spread = mass * 9f + softness * 4f
    fun open(a: Float) = if (a > 0f && a < 60f) a + spread else a
    val dumbbell = stance == Stance.MANCUERNA
    // En la cadera, cruzado y con la tabla la mano va cerrada y por delante de la manga.
    val leftFront = stance == Stance.CADERA || stance == Stance.CRUZADO || stance == Stance.TABLA
    val rightFront = stance == Stance.CRUZADO || stance == Stance.TABLA
    val both = stance == Stance.CURL || stance == Stance.PRESS
    val closed = stance == Stance.FESTEJA || stance.barbell || stance.grips
    fun left() = drawArm(
        p, -1f, open(angles[0]), angles[1],
        fist = leftFront || closed, front = leftFront, dumbbell = both,
        watch = stance != Stance.TABLA && !stance.barbell && !stance.grips,
        open = stance == Stance.SALTO
    )
    fun right() = drawArm(
        p, 1f, open(angles[2]), angles[3],
        fist = rightFront || closed || dumbbell, front = rightFront, dumbbell = dumbbell || both,
        open = stance == Stance.SALUDA || stance == Stance.SALTO
    )
    if (stance.barbell) drawBarbell(p, open(angles[0]), angles[1])
    if (stance == Stance.TABLA) {
        right()
        drawBoard(p)
        left()
    } else {
        left()
        right()
    }
}

/** Dirección de un miembro; 0° apunta abajo y crece hacia afuera. */
private fun direction(side: Float, degrees: Float): Offset {
    val r = Math.toRadians(degrees.toDouble())
    return Offset(side * sin(r).toFloat(), cos(r).toFloat())
}

/** Sombra por el lado derecho del dibujo, según hacia dónde apunte el miembro. */
private fun shade(axis: List<Joint>, down: Boolean) = limb(axis.map {
    if (down) Joint(it.x, it.y, -it.right * 0.30f, it.right) else Joint(it.x, it.y, it.left, -it.left * 0.30f)
})

private fun DrawScope.drawArm(
    p: AvatarPose,
    side: Float,
    upper: Float,
    lower: Float,
    fist: Boolean,
    front: Boolean,
    dumbbell: Boolean = false,
    watch: Boolean = true,
    open: Boolean = false
) = with(p) {
    val shoulder = Offset(centerX + side * u(shoulderF - .026f - mass * .006f), y(.795f - .030f))
    val upperLen = u(.150f)
    val lowerLen = u(.132f)
    val d1 = direction(side, upper)
    val d2 = direction(side, lower)
    val elbow = shoulder + d1 * upperLen
    val wrist = elbow + d2 * lowerLen
    fun joint(at: Offset, left: Float, right: Float = left) = Joint(at.x, at.y, u(left), u(right))
    fun at(k: Float, w: Float) = joint(shoulder + d1 * (upperLen * k), w)
    fun af(k: Float, w: Float) = joint(elbow + d2 * (lowerLen * k), w)

    val bicep = tone * .004f
    val wide = if (longSleeves) 1.16f else 1f
    val fill = if (longSleeves) shirt else skinBase
    val dim = (if (longSleeves) shirtDark else skinShadow).copy(alpha = .6f)
    fun widen(axis: List<Joint>) = axis.map { Joint(it.x, it.y, it.left * wide, it.right * wide) }
    val arm = widen(listOf(
        at(-.02f, upperArmF),
        at(.35f, upperArmF * 1.08f + bicep),
        joint(shoulder + d1 * (upperLen * .62f), upperArmF * 1.02f + bicep, upperArmF * 1.04f + bicep),
        at(.90f, forearmF * 1.05f),
        at(1f, forearmF)
    ))
    if (top == "sinmangas") drawCircle(skinBase, u(upperArmF * 1.08f), shoulder + Offset(-side * u(.004f), u(.002f)))
    drawPath(limb(arm), fill)
    drawCircle(fill, u(forearmF * wide), elbow)
    drawPath(shade(arm, d1.y >= 0f), dim)

    fun forearm() {
        // Antebrazo y mano
        val forearm = widen(listOf(af(0f, forearmF), af(.28f, forearmF * 1.16f), af(.62f, forearmF * .92f), af(1.02f, forearmF * .68f)))
        drawPath(limb(forearm), fill)
        drawCircle(fill, u(forearmF * wide), elbow)
        drawPath(shade(forearm, d2.y >= 0f), dim)
        if (longSleeves) {
            val cuff = elbow + d2 * (lowerLen * .95f)
            val half = Offset(d2.y, -d2.x) * u(forearmF * .86f)
            line(Path().apply {
                moveTo(cuff.x - half.x, cuff.y - half.y)
                lineTo(cuff.x + half.x, cuff.y + half.y)
            }, shirtDark, u(.018f), StrokeCap.Butt)
        }
        drawHand(p, wrist, -side * lower, side, fist, dumbbell, open)
        if (side < 0 && watch && !longSleeves) {
            // Reloj
            val center = elbow + d2 * (lowerLen * .90f)
            val half = Offset(d2.y, -d2.x) * u(forearmF * .80f)
            line(Path().apply {
                moveTo(center.x - half.x, center.y - half.y)
                lineTo(center.x + half.x, center.y + half.y)
            }, GearDark, u(.013f), StrokeCap.Butt)
            drawCircle(GearLime, u(.0085f), center)
        }
    }

    fun sleeve() {
        if (top == "sinmangas") return
        val sleeveColor = if (design == "mangas") shirtLight else shirt
        if (longSleeves) {
            val cloth = listOf(at(-.02f, upperArmF * 1.14f), at(.3f, upperArmF * 1.22f), at(.5f, upperArmF * 1.14f))
            drawCircle(sleeveColor, u(upperArmF * 1.12f), shoulder)
            drawPath(limb(cloth), sleeveColor)
            if (top == "chaqueta") {
                val r = Math.toRadians(upper.toDouble())
                val out = Offset(side * cos(r).toFloat(), -sin(r).toFloat()) * u(upperArmF * .95f)
                line(curve(listOf(-.05f, .5f, 1f).map { shoulder + d1 * (upperLen * it) + out }), Color.White, u(.008f))
            }
            return
        }
        // Manga con caída y dobladillo
        val cloth = listOf(
            at(0f, upperArmF * 1.02f), at(.14f, upperArmF * 1.20f + .002f),
            at(.34f, upperArmF * 1.30f + .004f), at(.54f, upperArmF * 1.24f + .006f)
        )
        drawPath(limb(cloth), sleeveColor)
        drawCircle(sleeveColor, u(upperArmF * 1.02f), Offset(cloth[0].x, cloth[0].y))
        drawPath(shade(cloth.drop(1), d1.y >= 0f), shirtDark.copy(alpha = .62f))
        val hem = shoulder + d1 * (upperLen * .50f)
        val half = Offset(-d1.y, d1.x) * u(upperArmF * 1.20f + .005f)
        line(Path().apply {
            moveTo(hem.x + half.x, hem.y + half.y)
            quadraticTo(hem.x + d1.x * u(.012f), hem.y + d1.y * u(.012f), hem.x - half.x, hem.y - half.y)
        }, shirtDark, u(.006f))
    }

    if (front) {
        sleeve()
        forearm()
    } else {
        forearm()
        sleeve()
    }
}

private fun DrawScope.drawHand(p: AvatarPose, wrist: Offset, degrees: Float, side: Float, fist: Boolean, dumbbell: Boolean, open: Boolean) = with(p) {
    val scale = 1f + mass * .12f + tone * .05f - fem * .06f
    // x positiva hacia el cuerpo (pulgar); las fracciones son de la altura.
    fun pts(vararg v: Float) = List(v.size / 2) { Offset(v[it * 2] * -side * u(scale), v[it * 2 + 1] * u(scale)) }
    fun crease(vararg v: Float) = line(curve(pts(*v)), skinShadow, u(.0035f))

    withTransform({
        translate(wrist.x, wrist.y)
        rotate(degrees, Offset.Zero)
    }) {
        if (open) {
            drawPath(curve(pts(-.011f, -.006f, -.017f, .012f, -.018f, .026f, 0f, .032f, .017f, .026f, .016f, .008f, .010f, -.006f), closed = true), skinBase)
            fun finger(x1: Float, y1: Float, x2: Float, y2: Float, width: Float) =
                line(curve(pts(x1, y1, (x1 + x2) / 2f, (y1 + y2) / 2f, x2, y2)), skinBase, u(width))
            finger(-.0135f, .024f, -.022f, .046f, .0098f)
            finger(-.0045f, .026f, -.0065f, .054f, .0102f)
            finger(.0045f, .026f, .0075f, .054f, .0102f)
            finger(.0125f, .022f, .021f, .045f, .0098f)
            finger(.012f, .006f, .029f, .021f, .0108f)
            line(curve(pts(-.008f, .016f, .002f, .012f, .010f, .018f)), skinShadow.copy(alpha = .8f), u(.0035f))
        } else if (fist) {
            if (dumbbell) drawDumbbell(p)
            drawPath(curve(pts(-.011f, -.007f, -.0195f, .006f, -.0205f, .022f, -.012f, .034f, .004f, .036f, .0165f, .028f, .0185f, .012f, .011f, -.007f), closed = true), skinBase)
            crease(-.0105f, .019f, -.0105f, .033f)
            crease(-.002f, .019f, -.002f, .035f)
            crease(.0065f, .019f, .0065f, .033f)
            line(curve(pts(.017f, .010f, .006f, .0165f, -.008f, .0155f)), skinLight, u(.0105f))
            line(curve(pts(.014f, .018f, .004f, .0225f, -.010f, .021f)), skinShadow, u(.003f))
        } else {
            drawPath(curve(pts(-.010f, -.006f, -.0165f, .010f, -.0165f, .028f, -.011f, .046f, -.001f, .052f, .009f, .046f, .0125f, .030f, .013f, .012f, .010f, -.006f), closed = true), skinBase)
            drawPath(curve(pts(.006f, 0f, .016f, .010f, .021f, .024f, .018f, .033f, .011f, .028f, .007f, .018f), closed = true), skinBase)
            crease(-.006f, .030f, -.005f, .047f)
            crease(.003f, .030f, .004f, .046f)
            crease(.010f, .015f, .0115f, .026f)
        }
        if (wears("guantes")) {
            drawPath(curve(pts(-.012f, -.010f, -.0205f, .006f, -.021f, .020f, 0f, .024f, .018f, .020f, .0185f, .006f, .012f, -.010f), closed = true), GearDark)
            line(curve(pts(-.013f, -.004f, .013f, -.004f)), GearLime, u(.007f))
        }
    }
}

private val PlateColors = listOf(GearLime, Color(0xFF0066FF), Color(0xFFF4F4F5), Color(0xFF8B93A1))
private val PlateEdge = Color(0xFF171717)

/** La barra sigue a las manos en cualquier ángulo, así basta con animar los brazos. */
private fun DrawScope.drawBarbell(p: AvatarPose, upper: Float, lower: Float) = with(p) {
    val y = y(.795f - .030f) + direction(1f, upper).y * u(.150f) + direction(1f, lower).y * u(.132f + .016f)
    line(Path().apply {
        moveTo(centerX - u(.36f), y)
        lineTo(centerX + u(.36f), y)
    }, DumbbellMetal, u(.013f))
    for (side in listOf(-1f, 1f)) for (i in 0 until plates.coerceAtMost(4)) {
        val half = u(floatArrayOf(.115f, .115f, .09f, .07f)[i])
        val topLeft = Offset(centerX + side * (u(.235f) + i * u(.026f)) - u(.011f), y - half)
        val size = Size(u(.022f), half * 2f)
        drawRoundRect(PlateColors[i], topLeft, size, CornerRadius(u(.007f)))
        drawRoundRect(PlateEdge, topLeft, size, CornerRadius(u(.007f)), style = Stroke(.6f))
    }
}

/** La barra de la sentadilla, detrás de la cabeza y sobre los hombros. */
internal fun DrawScope.drawBackBar(p: AvatarPose) = with(p) {
    val y = y(.799f)
    line(Path().apply {
        moveTo(centerX - u(.40f), y)
        lineTo(centerX + u(.40f), y)
    }, DumbbellMetal, u(.013f))
    for (side in listOf(-1f, 1f)) floatArrayOf(.115f, .09f, .07f).forEachIndexed { i, tall ->
        val half = u(tall)
        val topLeft = Offset(centerX + side * (u(.292f) + i * u(.026f)) - u(.011f), y - half)
        val size = Size(u(.022f), half * 2f)
        drawRoundRect(PlateColors[i], topLeft, size, CornerRadius(u(.007f)))
        drawRoundRect(PlateEdge, topLeft, size, CornerRadius(u(.007f)), style = Stroke(.6f))
    }
}

/** El lazo: pasa por delante o por detrás según la vuelta; los mangos quedan siempre delante. */
internal fun DrawScope.drawRope(p: AvatarPose, inFront: Boolean) = with(p) {
    val turn = move.giro * 2f * Math.PI.toFloat()
    val a = Math.toRadians(angles[0] + (mass * 9f + softness * 4f).toDouble())
    val b = Math.toRadians(angles[1].toDouble())
    val half = u(shoulderF - .026f) + (sin(a) * u(.150f) + sin(b) * u(.148f)).toFloat()
    val hand = y(.765f) + (cos(a) * u(.150f) + cos(b) * u(.148f)).toFloat() - u(.05f) * move.sube
    val reach = if (cos(turn) > 0f) (groundY + u(.012f) - hand) / .75f else (hand - y(1.13f)) / .75f
    val arc = hand + cos(turn) * reach
    val bulge = u(.05f) + u(.13f) * abs(sin(turn))
    if ((sin(turn) > 0f) == inFront) line(Path().apply {
        moveTo(centerX - half, hand)
        cubicTo(centerX - half - bulge, arc, centerX + half + bulge, arc, centerX + half, hand)
    }, GearLime, u(.012f))
    if (inFront) for (side in listOf(-1f, 1f)) line(Path().apply {
        moveTo(centerX + side * (half - u(.012f)), hand)
        lineTo(centerX + side * (half + u(.030f)), hand + u(.006f))
    }, GearDark, u(.016f))
}

private fun DrawScope.drawDumbbell(p: AvatarPose) = with(p) {
    val axis = u(.014f)
    line(Path().apply {
        moveTo(-u(.058f), axis)
        lineTo(u(.058f), axis)
    }, DumbbellMetal, u(.014f))
    fun block(x: Float, height: Float, color: Color, radius: Float) = drawRoundRect(
        color, Offset(u(x), axis - u(height) / 2f), Size(u(.017f), u(height)), CornerRadius(u(radius))
    )
    block(-.066f, .060f, PlateOuter, .006f)
    block(-.050f, .074f, PlateInner, .006f)
    block(.049f, .060f, PlateOuter, .006f)
    block(.033f, .074f, PlateInner, .006f)
    block(-.050f, .012f, GearLime, 0f)
    block(.033f, .012f, GearLime, 0f)
}

/** Tabla con la lista marcada, sostenida contra el pecho. */
private fun DrawScope.drawBoard(p: AvatarPose) = with(p) {
    val bx = centerX - u(.012f)
    val by = y(.655f)
    withTransform({ rotate(-7f, Offset(bx, by)) }) {
        fun rect(x: Float, top: Float, w: Float, h: Float, radius: Float, color: Color) = drawRoundRect(
            color, Offset(bx + u(x), by + u(top)), Size(u(w), u(h)), CornerRadius(u(radius))
        )
        rect(-.052f, -.066f, .104f, .134f, .010f, PlateOuter)
        rect(-.044f, -.052f, .088f, .112f, .004f, Color.White)
        rect(-.020f, -.073f, .040f, .017f, .005f, DumbbellMetal)
        repeat(3) { i ->
            val top = by - u(.028f) + u(.024f) * i
            line(Path().apply {
                moveTo(bx - u(.034f), top)
                lineTo(bx - u(.029f), top + u(.005f))
                lineTo(bx - u(.020f), top - u(.005f))
            }, BoardCheck, u(.0055f))
            line(Path().apply {
                moveTo(bx - u(.010f), top)
                lineTo(bx - u(.010f) + u(.040f - i * .007f), top)
            }, BoardText, u(.006f))
        }
    }
}
