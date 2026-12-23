package com.miprofe.app.ui.screens.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeOnInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(onPickRole: (UserRole) -> Unit, onLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    var picked by remember { mutableStateOf<UserRole?>(null) }
    val front = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val curl = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (reduceMotion) return@LaunchedEffect
        delay(700)
        repeat(2) {
            curl.animateTo(34f, tween(550, easing = EmilInOut))
            curl.animateTo(0f, tween(550, easing = EmilInOut))
        }
    }

    fun pick(role: UserRole) {
        if (picked != null) return
        picked = role
        scope.launch {
            if (!reduceMotion) {
                launch { leave.animateTo(1f, tween(200, easing = EmilEaseOut)) }
                front.animateTo(1f, tween(300, easing = EmilInOut))
            }
            onPickRole(role)
            // Al volver atrás, los dos están otra vez en su sitio.
            delay(300)
            picked = null
            front.snapTo(0f)
            leave.snapTo(0f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        LimeField(height = 320.dp) {
            Row(Modifier.align(Alignment.BottomCenter).widthIn(max = 420.dp).fillMaxWidth()) {
                listOf(UserRole.ALUMNO, UserRole.COACH).forEach { role ->
                    val student = role == UserRole.ALUMNO
                    val toCenter = if (student) 1f else -1f
                    Box(
                        Modifier
                            .weight(1f)
                            .height(270.dp)
                            .rise(if (student) 120 else 180, from = 120.dp, durationMs = 420)
                            .graphicsLayer {
                                if (picked == role) {
                                    translationX = toCenter * size.width / 2f * front.value
                                    scaleX = 1f + .12f * front.value
                                    scaleY = scaleX
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f)
                                } else if (picked != null) {
                                    translationX = -toCenter * 90.dp.toPx() * leave.value
                                    alpha = 1f - leave.value
                                }
                            }
                    ) {
                        if (student) {
                            val base = floatArrayOf(15f, 4f, 20f, 138f + curl.value)
                            AvatarFigure(SampleStudent, Stance.MANCUERNA, Modifier.fillMaxSize(), angles = base)
                        } else {
                            AvatarFigure(SampleCoach, Stance.TABLA, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Tu próximo entreno empieza con un buen profe",
                style = MaterialTheme.typography.headlineSmall,
                color = MiProfeInk,
                modifier = Modifier.rise(240)
            )
            Text(
                "Gente de tu zona, en tu horario y con tu presupuesto.",
                style = MaterialTheme.typography.bodyMedium,
                color = MiProfeTextMuted,
                modifier = Modifier.rise(280)
            )
            Button(
                onClick = { pick(UserRole.ALUMNO) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MiProfeInk, contentColor = MiProfeOnInk),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).rise(320)
            ) { RoleLabel("Quiero entrenar") }
            OutlinedButton(
                onClick = { pick(UserRole.COACH) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MiProfeTextMuted),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MiProfeInk),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).rise(360)
            ) { RoleLabel("Soy entrenador") }
            TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth().rise(400)) {
                Text("Ya tengo cuenta", color = MiProfeInk, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun RowScope.RoleLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
}
