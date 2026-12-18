package com.miprofe.app.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.ui.theme.MiProfeBlue
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeNavy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

/**
 * Personaje atlético interactivo con respiración, curl de mancuerna animado,
 * anatomía estilizada y adaptación en tiempo real según peso, estatura, género y objetivo.
 */
@Composable
fun DynamicGymAvatar(
    pesoKg: Float,
    estaturaCm: Int,
    generoCuerpo: String,
    objetivo: String,
    fotoPerfilUri: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var photoBitmap by remember(fotoPerfilUri) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }

    LaunchedEffect(fotoPerfilUri) {
        photoBitmap = if (fotoPerfilUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(fotoPerfilUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else null
    }

    val heightFactorTarget = ((estaturaCm - 140) / 70f).coerceIn(0f, 1f)
    val bmi = pesoKg / ((estaturaCm / 100f).pow(2)).coerceAtLeast(1f)
    val widthFactorTarget = ((bmi - 16f) / 18f).coerceIn(0f, 1f)

    val heightFactor by animateFloatAsState(
        targetValue = heightFactorTarget,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "avatar_height"
    )
    val widthFactor by animateFloatAsState(
        targetValue = widthFactorTarget,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "avatar_width"
    )

    val infinite = rememberInfiniteTransition(label = "avatar_idle")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_breath"
    )

    val isMuscular = objetivo == "hipertrofia" || objetivo == "fuerza_maxima"
    val isCardio = objetivo == "perdida_grasa" || objetivo == "acondicionamiento_funcional"
    val isFemale = generoCuerpo == "femenino"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MiProfeNavy
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A1624), Color(0xFF142D4C))
                    )
                )
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1D3557))
                    .border(2.dp, MiProfeLime, CircleShape)
            ) {
                val bmp = photoBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MiProfeLime,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val centerX = w * 0.55f
                    val groundY = h * 0.92f
                    val breathOffset = breath * 4f

                    // Height ruler
                    val rulerX = w * 0.13f
                    drawLine(
                        color = Color.White.copy(alpha = 0.25f),
                        start = Offset(rulerX, h * 0.08f),
                        end = Offset(rulerX, groundY),
                        strokeWidth = 3f
                    )
                    for (i in 0..5) {
                        val tickY = groundY - (h * 0.82f) * (i / 5f)
                        drawLine(
                            color = MiProfeLime.copy(alpha = 0.6f),
                            start = Offset(rulerX - 8f, tickY),
                            end = Offset(rulerX + 8f, tickY),
                            strokeWidth = 2.5f
                        )
                    }

                    val bodyScaleH = 0.72f + heightFactor * 0.28f
                    val totalCharHeight = h * 0.80f * bodyScaleH
                    val headRadius = (w * 0.088f) * (0.95f + widthFactor * 0.06f)

                    val shoulderExtra = if (isMuscular) 12f else 0f
                    val shoulderHalfW = (if (isFemale) w * 0.12f else w * 0.145f) + widthFactor * (w * 0.055f) + shoulderExtra
                    val waistHalfW = (if (isFemale) w * 0.082f else w * 0.105f) + widthFactor * (w * 0.065f)
                    val limbStroke = (w * 0.055f) + widthFactor * (w * 0.032f) + (if (isMuscular) 5f else 0f)

                    val footY = groundY
                    val hipY = footY - totalCharHeight * 0.42f
                    val shoulderY = hipY - totalCharHeight * 0.36f - breathOffset
                    val headCenterY = shoulderY - headRadius * 1.55f

                    // Energy aura for cardio / functional
                    if (isCardio) {
                        drawCircle(
                            color = MiProfeLime.copy(alpha = 0.12f + breath * 0.12f),
                            radius = shoulderHalfW * (1.7f + breath * 0.25f),
                            center = Offset(centerX, (shoulderY + hipY) / 2f),
                            style = Stroke(width = 4f)
                        )
                    }

                    // Floor shadow
                    drawOval(
                        color = Color.Black.copy(alpha = 0.35f),
                        topLeft = Offset(centerX - shoulderHalfW * 1.15f, groundY - 6f),
                        size = Size(shoulderHalfW * 2.3f, 12f)
                    )

                    // Calves (skin) + Athletic Shorts
                    val legOffset = waistHalfW * 0.60f
                    val kneeY = (hipY + footY) * 0.52f
                    // Calves
                    drawLine(
                        color = Color(0xFFF0C2A0),
                        start = Offset(centerX - legOffset, kneeY),
                        end = Offset(centerX - legOffset * 1.06f, footY - 8f),
                        strokeWidth = limbStroke * 0.85f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFF0C2A0),
                        start = Offset(centerX + legOffset, kneeY),
                        end = Offset(centerX + legOffset * 1.06f, footY - 8f),
                        strokeWidth = limbStroke * 0.85f,
                        cap = StrokeCap.Round
                    )
                    // Shorts
                    drawLine(
                        color = Color(0xFF1A2E47),
                        start = Offset(centerX - legOffset, hipY),
                        end = Offset(centerX - legOffset * 1.02f, kneeY),
                        strokeWidth = limbStroke * 1.12f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF1A2E47),
                        start = Offset(centerX + legOffset, hipY),
                        end = Offset(centerX + legOffset * 1.02f, kneeY),
                        strokeWidth = limbStroke * 1.12f,
                        cap = StrokeCap.Round
                    )

                    // Sneakers
                    drawRoundRect(
                        color = MiProfeLime,
                        topLeft = Offset(centerX - legOffset * 1.06f - limbStroke * 0.55f, footY - 12f),
                        size = Size(limbStroke * 1.3f, 12f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = MiProfeLime,
                        topLeft = Offset(centerX + legOffset * 1.06f - limbStroke * 0.55f, footY - 12f),
                        size = Size(limbStroke * 1.3f, 12f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )

                    // Left arm (resting / athletic stance)
                    val armTopY = shoulderY + 8f
                    val leftHandY = hipY + 10f
                    drawLine(
                        color = Color(0xFFF0C2A0),
                        start = Offset(centerX - shoulderHalfW, armTopY),
                        end = Offset(centerX - shoulderHalfW - limbStroke * 0.72f, leftHandY),
                        strokeWidth = limbStroke * 0.82f,
                        cap = StrokeCap.Round
                    )

                    // Right arm (animated curl with dumbbell!)
                    val rightElbow = Offset(centerX + shoulderHalfW + limbStroke * 0.55f, (armTopY + hipY) * 0.55f)
                    val curlLift = if (isMuscular || objetivo == "funcional") breath * 26f else breath * 8f
                    val rightHand = Offset(rightElbow.x + 6f, hipY - 4f - curlLift)

                    drawLine(
                        color = Color(0xFFF0C2A0),
                        start = Offset(centerX + shoulderHalfW, armTopY),
                        end = rightElbow,
                        strokeWidth = limbStroke * 0.85f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFF0C2A0),
                        start = rightElbow,
                        end = rightHand,
                        strokeWidth = limbStroke * 0.78f,
                        cap = StrokeCap.Round
                    )

                    if (isMuscular || objetivo == "funcional") {
                        drawLine(
                            color = MiProfeLime,
                            start = Offset(rightHand.x - 13f, rightHand.y),
                            end = Offset(rightHand.x + 13f, rightHand.y),
                            strokeWidth = 6f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = MiProfeBlue, radius = 9.5f, center = Offset(rightHand.x - 15f, rightHand.y))
                        drawCircle(color = MiProfeBlue, radius = 9.5f, center = Offset(rightHand.x + 15f, rightHand.y))
                    }

                    // Tapered Athletic Torso (Path from broad shoulders to waist)
                    val torsoPath = Path().apply {
                        moveTo(centerX - shoulderHalfW, shoulderY)
                        lineTo(centerX + shoulderHalfW, shoulderY)
                        lineTo(centerX + waistHalfW, hipY + 8f)
                        lineTo(centerX - waistHalfW, hipY + 8f)
                        close()
                    }
                    drawPath(path = torsoPath, color = MiProfeBlue)

                    // Deltoid caps
                    drawCircle(color = MiProfeBlue, radius = limbStroke * 0.58f, center = Offset(centerX - shoulderHalfW, shoulderY + 8f))
                    drawCircle(color = MiProfeBlue, radius = limbStroke * 0.58f, center = Offset(centerX + shoulderHalfW, shoulderY + 8f))

                    // Athletic chest stripe + core highlight
                    drawLine(
                        color = MiProfeLime,
                        start = Offset(centerX - shoulderHalfW * 0.6f, shoulderY + (hipY - shoulderY) * 0.30f),
                        end = Offset(centerX + shoulderHalfW * 0.6f, shoulderY + (hipY - shoulderY) * 0.30f),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )

                    // Neck
                    drawLine(
                        color = Color(0xFFF0C2A0),
                        start = Offset(centerX, shoulderY),
                        end = Offset(centerX, headCenterY + headRadius * 0.6f),
                        strokeWidth = headRadius * 0.65f
                    )

                    // Head
                    drawCircle(
                        color = Color(0xFFF3C6A5),
                        radius = headRadius,
                        center = Offset(centerX, headCenterY)
                    )
                    // Hair
                    drawArc(
                        color = Color(0xFF1B263B),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(centerX - headRadius, headCenterY - headRadius * 1.05f),
                        size = Size(headRadius * 2f, headRadius * 1.2f)
                    )
                    // Athletic headband
                    drawRoundRect(
                        color = MiProfeLime,
                        topLeft = Offset(centerX - headRadius * 0.96f, headCenterY - headRadius * 0.42f),
                        size = Size(headRadius * 1.92f, headRadius * 0.32f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    // Eyes & smile
                    drawCircle(color = MiProfeNavy, radius = 2.6f, center = Offset(centerX - headRadius * 0.32f, headCenterY + 1f))
                    drawCircle(color = MiProfeNavy, radius = 2.6f, center = Offset(centerX + headRadius * 0.32f, headCenterY + 1f))
                    drawArc(
                        color = MiProfeNavy,
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(centerX - headRadius * 0.32f, headCenterY + headRadius * 0.15f),
                        size = Size(headRadius * 0.64f, headRadius * 0.38f),
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = MiProfeBlue.copy(alpha = 0.35f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${pesoKg.toInt()} kg",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(color = MiProfeLime.copy(alpha = 0.25f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "$estaturaCm cm",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MiProfeLime,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "IMC ${"%.1f".format(bmi)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}
