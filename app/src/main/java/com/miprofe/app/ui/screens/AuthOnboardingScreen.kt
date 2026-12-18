package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.GeoLocation
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.AnimatedMiProfeLogo
import com.miprofe.app.ui.components.LocationPickerField
import com.miprofe.app.ui.theme.MiProfeBlue
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeNavy
import com.miprofe.app.ui.theme.MiProfeNavyLight
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthOnboardingScreen(
    state: MiProfeUiState,
    onDemoSignIn: (String) -> Unit,
    onLogin: suspend (String, String) -> Result<*>,
    onRegister: suspend (String, String, String, String, UserRole, GeoLocation) -> Result<*>
) {
    val scope = rememberCoroutineScope()
    var isRegisterMode by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var telefono by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.ALUMNO) }
    var selectedLocation by remember { mutableStateOf(GeoLocation()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showDemoAccess by remember { mutableStateOf(false) }

    // Staggered entrance animation states
    var logoVisible by remember { mutableStateOf(false) }
    var cardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        logoVisible = true
        delay(220)
        cardVisible = true
    }

    val logoScale by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0.65f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hero_logo_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF060E18),
                        MiProfeNavy,
                        MiProfeNavyLight,
                        Color(0xFF0E1D2F)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Hero Logo & Gym Branding
            AnimatedVisibility(
                visible = logoVisible,
                enter = fadeIn(tween(500))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.scale(logoScale)
                ) {
                    AnimatedMiProfeLogo(size = 128.dp, pulseEnabled = true)

                    Text(
                        text = "MI PROFE",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    Surface(
                        color = MiProfeBlue.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FitnessCenter,
                                contentDescription = null,
                                tint = MiProfeLime,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "COACHES DE GIMNASIO · VALLE DE ABURRÁ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeLime
                            )
                        }
                    }

                    Text(
                        text = "Conecta con tu entrenador personal ideal o consigue nuevos alumnos cerca de tu gimnasio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Prioritized Animated Login / Register Card
            AnimatedVisibility(
                visible = cardVisible,
                enter = fadeIn(tween(450)) + slideInVertically(
                    initialOffsetY = { it / 3 },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Mode Switcher
                        Surface(
                            color = Color(0xFFF0F4FA),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ModePillButton(
                                    text = "Iniciar sesión",
                                    selected = !isRegisterMode,
                                    onClick = { isRegisterMode = false; errorText = null },
                                    modifier = Modifier.weight(1f)
                                )
                                ModePillButton(
                                    text = "Crear cuenta",
                                    selected = isRegisterMode,
                                    onClick = { isRegisterMode = true; errorText = null },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = isRegisterMode,
                            transitionSpec = {
                                (fadeIn(tween(260)) + expandVertically()) togetherWith
                                    (fadeOut(tween(180)) + shrinkVertically())
                            },
                            label = "auth_mode_fields"
                        ) { register ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (register) {
                                    OutlinedTextField(
                                        value = nombre,
                                        onValueChange = { nombre = it },
                                        label = { Text("Nombre completo") },
                                        leadingIcon = { Icon(Icons.Default.Person, null) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = telefono,
                                        onValueChange = { telefono = it },
                                        label = { Text("Celular (oculto hasta match)") },
                                        leadingIcon = { Icon(Icons.Default.Phone, null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        singleLine = true
                                    )
                                    Text(
                                        text = "Soy:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MiProfeNavy
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(UserRole.ALUMNO, UserRole.COACH).forEach { role ->
                                            FilterChip(
                                                selected = selectedRole == role,
                                                onClick = { selectedRole = role },
                                                label = { Text(role.label) }
                                            )
                                        }
                                    }
                                    LocationPickerField(
                                        location = selectedLocation,
                                        label = "Selecciona en el mapa dónde vives",
                                        onLocationSelected = { selectedLocation = it }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Correo electrónico") },
                            leadingIcon = { Icon(Icons.Default.Email, null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Contraseña") },
                            leadingIcon = { Icon(Icons.Default.Lock, null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Mostrar contraseña"
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        AnimatedVisibility(visible = !errorText.isNullOrBlank()) {
                            Surface(
                                color = Color(0xFFFFE4E6),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorText.orEmpty(),
                                    color = Color(0xFF9F1239),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                busy = true
                                errorText = null
                                scope.launch {
                                    val res = if (isRegisterMode) {
                                        onRegister(nombre, email, password, telefono, selectedRole, selectedLocation)
                                    } else {
                                        onLogin(email, password)
                                    }
                                    busy = false
                                    res.onFailure { errorText = it.message }
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MiProfeBlue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = if (isRegisterMode) "Crear cuenta y comenzar" else "Entrar a Mi Profe",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }

            // Secondary collapsible Demo / Seed Quick Access
            AnimatedVisibility(visible = cardVisible) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TextButton(
                            onClick = { showDemoAccess = !showDemoAccess },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Modo Demo · Probar perfiles del Valle de Aburrá",
                                color = MiProfeLime,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showDemoAccess) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MiProfeLime
                            )
                        }

                        AnimatedVisibility(visible = showDemoAccess) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Text("Alumnos:", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.users.filter { it.rol == UserRole.ALUMNO }) { user ->
                                        FilledTonalButton(onClick = { onDemoSignIn(user.id) }) {
                                            Text("${user.nombre} · ${user.ubicacionBase.barrio}")
                                        }
                                    }
                                }

                                Text("Coaches:", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.users.filter { it.rol == UserRole.COACH }) { user ->
                                        FilledTonalButton(onClick = { onDemoSignIn(user.id) }) {
                                            Text("${user.nombre} · ${user.ubicacionBase.barrio}")
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onDemoSignIn("seed_admin") },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Text("Panel Administrador Mi Profe")
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "V1 Beta · Gimnasio y Entrenamiento Personal",
                style = MaterialTheme.typography.labelSmall,
                color = MiProfeTextMuted
            )
        }
    }
}

@Composable
private fun ModePillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MiProfeNavy else Color.Transparent,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else MiProfeTextMuted,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 10.dp)
        )
    }
}
