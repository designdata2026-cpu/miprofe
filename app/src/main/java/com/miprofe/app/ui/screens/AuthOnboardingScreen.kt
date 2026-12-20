package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.util.Patterns
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.miprofe.app.BuildConfig
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.GeoLocation
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.AlertSeverity
import com.miprofe.app.ui.components.AnimatedMiProfeLogo
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.MiProfeAlertBanner
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.pressScale
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeErrorFg
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeSuccessFg
import com.miprofe.app.ui.theme.MiProfeSurface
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
    var submitted by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showDemoAccess by remember { mutableStateOf(false) }

    var logoVisible by remember { mutableStateOf(false) }
    var cardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        logoVisible = true
        delay(50)
        cardVisible = true
    }

    val logoScale by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0.94f,
        animationSpec = tween(durationMillis = 220, easing = EmilEaseOut),
        label = "hero_logo_scale"
    )

    val emailOk = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordOk = if (isRegisterMode) password.length >= 6 else password.isNotEmpty()
    val nombreError = submitted && isRegisterMode && nombre.isBlank()
    val emailError = submitted && !emailOk
    val passwordError = submitted && !passwordOk

    // La ubicación se pide después, en el perfil: aquí va la del valor por defecto.
    val submit: () -> Unit = submit@{
        submitted = true
        errorText = null
        val valid = (!isRegisterMode || nombre.isNotBlank()) && emailOk && passwordOk
        if (!valid || busy) return@submit
        busy = true
        scope.launch {
            val res = if (isRegisterMode) {
                onRegister(nombre, email, password, telefono, selectedRole, GeoLocation())
            } else {
                onLogin(email, password)
            }
            busy = false
            res.onFailure { errorText = authErrorMessage(it) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Compact Hero Lockup so the Login card sits comfortably above the fold
            AnimatedVisibility(
                visible = logoVisible,
                enter = fadeIn(tween(durationMillis = 200, easing = EmilEaseOut))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                    }
                ) {
                    AnimatedMiProfeLogo(size = 72.dp)

                    Text(
                        text = "Mi Profe",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MiProfeInk
                    )

                    Text(
                        text = "Encuentra un coach verificado cerca de ti, o alumnos que entrenan en tu zona",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
}
            }

            // Primary Auth Card with crisp border hierarchy
            AnimatedVisibility(
                visible = cardVisible,
                enter = fadeIn(tween(durationMillis = 210, easing = EmilEaseOut)) +
                    slideInVertically(
                        initialOffsetY = { (it * 0.04f).toInt() },
                        animationSpec = tween(durationMillis = 210, easing = EmilEaseOut)
                    )
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MiProfeCard,
                    border = BorderStroke(1.dp, MiProfeBorder),
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Segmented Mode Switcher
                        Surface(
                            color = MiProfeRaised,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MiProfeBorder.copy(alpha = 0.6f)),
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
                                    onClick = { isRegisterMode = false; errorText = null; submitted = false },
                                    modifier = Modifier.weight(1f)
                                )
                                ModePillButton(
                                    text = "Crear cuenta",
                                    selected = isRegisterMode,
                                    onClick = { isRegisterMode = true; errorText = null; submitted = false },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Contextual Card Title
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isRegisterMode) "Crear cuenta" else "Iniciar sesión",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MiProfeInk
                            )
                            Text(
                                text = if (isRegisterMode) {
                                    "Luego ajustarás tu avatar y tus horarios."
                                } else {
                                    "Entra con tu correo y contraseña."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MiProfeTextMuted
                            )
                        }

                        AnimatedContent(
                            targetState = isRegisterMode,
                            transitionSpec = {
                                (fadeIn(tween(180, easing = EmilEaseOut)) + expandVertically(tween(180, easing = EmilEaseOut))) togetherWith
                                    (fadeOut(tween(130, easing = EmilEaseOut)) + shrinkVertically(tween(130, easing = EmilEaseOut)))
                            },
                            label = "auth_mode_fields"
                        ) { register ->
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (register) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Soy",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MiProfeInk
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            RoleOptionCard(
                                                title = "Alumno",
                                                subtitle = "Busco entrenador",
                                                selected = selectedRole == UserRole.ALUMNO,
                                                onClick = { selectedRole = UserRole.ALUMNO },
                                                modifier = Modifier.weight(1f)
                                            )
                                            RoleOptionCard(
                                                title = "Coach",
                                                subtitle = "Entreno alumnos",
                                                selected = selectedRole == UserRole.COACH,
                                                onClick = { selectedRole = UserRole.COACH },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "Tus datos",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MiProfeInk
                                        )
                                        OutlinedTextField(
                                            value = nombre,
                                            onValueChange = { nombre = it },
                                            label = { Text("Nombre completo") },
                                            leadingIcon = { Icon(Icons.Default.Person, null) },
                                            isError = nombreError,
                                            supportingText = if (nombreError) {
                                                { Text("Escribe tu nombre", color = MiProfeErrorFg) }
                                            } else null,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = telefono,
                                            onValueChange = { telefono = it },
                                            label = { Text("Celular (privado hasta match)") },
                                            leadingIcon = { Icon(Icons.Default.Phone, null) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            singleLine = true
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Correo electrónico") },
                                leadingIcon = { Icon(Icons.Default.Email, null) },
                                isError = emailError,
                                supportingText = if (emailError) {
                                    { Text("Escribe un correo válido", color = MiProfeErrorFg) }
                                } else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Contraseña") },
                                isError = passwordError,
                                supportingText = if (isRegisterMode || passwordError) {
                                    {
                                        Text(
                                            text = if (isRegisterMode) "Mínimo 6 caracteres" else "Escribe tu contraseña",
                                            color = when {
                                                passwordError -> MiProfeErrorFg
                                                password.length >= 6 -> MiProfeSuccessFg
                                                else -> MiProfeTextMuted
                                            }
                                        )
                                    }
                                } else null,
                                leadingIcon = { Icon(Icons.Default.Lock, null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña"
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                        }

                        AnimatedVisibility(
                            visible = !errorText.isNullOrBlank(),
                            enter = fadeIn(tween(170, easing = EmilEaseOut)) + expandVertically(tween(170, easing = EmilEaseOut)),
                            exit = fadeOut(tween(120, easing = EmilEaseOut)) + shrinkVertically(tween(120, easing = EmilEaseOut))
                        ) {
                            MiProfeAlertBanner(
                                title = "No pudimos continuar",
                                message = errorText.orEmpty(),
                                severity = AlertSeverity.ERROR
                            )
                        }

                        MiProfePrimaryButton(
                            text = if (isRegisterMode) "Crear cuenta" else "Entrar",
                            loading = busy,
                            enabled = !busy,
                            height = 52.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = submit
                        )
                    }
                }
            }

            // Secondary collapsible Demo / Seed Quick Access (solo builds DEBUG)
            if (BuildConfig.DEBUG) {
                AnimatedVisibility(visible = cardVisible) {
                    Surface(
                        color = MiProfeRaised,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MiProfeBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            val toggleInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(toggleInteraction),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { showDemoAccess = !showDemoAccess },
                                    interactionSource = toggleInteraction,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Acceso rápido Demo (DEBUG)",
                                        color = MiProfeInk,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (showDemoAccess) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MiProfeInk
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showDemoAccess,
                                enter = fadeIn(tween(180, easing = EmilEaseOut)) + expandVertically(tween(180, easing = EmilEaseOut)),
                                exit = fadeOut(tween(130, easing = EmilEaseOut)) + shrinkVertically(tween(130, easing = EmilEaseOut))
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
                                ) {
                                    Text(
                                        "Alumnos",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MiProfeTextMuted
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.users.filter { it.rol == UserRole.ALUMNO }) { user ->
                                            DemoUserPill(
                                                label = "${user.nombre} · ${user.ubicacionBase.barrio}",
                                                onClick = { onDemoSignIn(user.id) }
                                            )
                                        }
                                    }

                                    Text(
                                        "Coaches",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MiProfeTextMuted
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.users.filter { it.rol == UserRole.COACH }) { user ->
                                            DemoUserPill(
                                                label = "${user.nombre} · ${user.ubicacionBase.barrio}",
                                                onClick = { onDemoSignIn(user.id) }
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { onDemoSignIn("seed_admin") },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MiProfeBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MiProfeInk),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Panel Administrador Mi Profe", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Versión beta",
                style = MaterialTheme.typography.labelSmall,
                color = MiProfeTextMuted
            )
        }
    }
}

@Composable
private fun DemoUserPill(
    label: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = MiProfeCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        modifier = Modifier.pressScale(interactionSource)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MiProfeInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) MiProfeRaised else MiProfeCard,
        animationSpec = tween(160, easing = EmilEaseOut),
        label = "role_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MiProfeInk else MiProfeBorder,
        animationSpec = tween(160, easing = EmilEaseOut),
        label = "role_border"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderColor),
        modifier = modifier.pressScale(interactionSource)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MiProfeInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MiProfeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MiProfeInk,
                    modifier = Modifier.size(16.dp)
                )
            }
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
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) MiProfeInk else Color.Transparent,
        animationSpec = tween(160, easing = EmilEaseOut),
        label = "mode_bg"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        modifier = modifier.pressScale(interactionSource)
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else MiProfeTextMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
        )
    }
}

/**
 * Traduce las excepciones de Firebase a frases cortas en español. Los mensajes propios de la app
 * (IllegalArgument/IllegalState) ya vienen en español y se muestran tal cual.
 */
private fun authErrorMessage(error: Throwable): String = when (error) {
    is FirebaseAuthInvalidCredentialsException,
    is FirebaseAuthInvalidUserException -> "Correo o contraseña incorrectos"
    is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo"
    is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil. Usa al menos 6 caracteres"
    is FirebaseNetworkException -> "Sin conexión. Revisa tu internet e inténtalo de nuevo"
    is IllegalArgumentException, is IllegalStateException -> error.message ?: "No pudimos continuar. Inténtalo de nuevo"
    else -> "No pudimos continuar. Inténtalo de nuevo"
}
