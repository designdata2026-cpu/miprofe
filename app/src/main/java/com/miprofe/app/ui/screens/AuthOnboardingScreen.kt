package com.miprofe.app.ui.screens

import com.miprofe.app.ui.theme.MiProfeOnInk
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.app.Activity
import android.util.Patterns
import android.view.WindowManager
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.miprofe.app.BuildConfig
import com.miprofe.app.data.local.Greeting
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.Entry
import com.miprofe.app.ui.components.AvatarFigure
import com.miprofe.app.ui.components.ErrorTextField
import com.miprofe.app.ui.components.HeadCircle
import com.miprofe.app.ui.components.LimeField
import com.miprofe.app.ui.components.SampleCoach
import com.miprofe.app.ui.components.SampleStudent
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.liftAngles
import com.miprofe.app.ui.components.rememberReduceMotion
import com.miprofe.app.ui.components.rise
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.AlertSeverity
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.MiProfeAlertBanner
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.pressScale
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [role] llega solo después de la edad mínima; sin él no se puede registrar. Con [greeting] es "Hola otra vez". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthOnboardingScreen(
    state: MiProfeUiState,
    role: UserRole?,
    birthYear: Int?,
    greeting: Greeting?,
    entry: Entry,
    welcomeName: String?,
    onForget: () -> Unit,
    onChooseRole: () -> Unit,
    onDemoSignIn: (String) -> Unit,
    onLogin: suspend (String, String) -> Result<*>,
    onRegister: suspend (String, String, String, String, UserRole, Int) -> Result<*>,
    onReset: suspend (String) -> Result<Unit>
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var isRegisterMode by rememberSaveable { mutableStateOf(role != null) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf(greeting?.correo ?: "") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var telefono by rememberSaveable { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    var failures by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var emailFocused by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }
    var forgot by rememberSaveable { mutableStateOf(false) }
    var showDemoAccess by remember { mutableStateOf(false) }

    // Sin esto el teclado empuja toda la ventana y el personaje se sale de la pantalla.
    val window = (LocalContext.current as? Activity)?.window
    DisposableEffect(window) {
        val previous = window?.attributes?.softInputMode
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose { previous?.let { window.setSoftInputMode(it) } }
    }

    val register = isRegisterMode && role != null && greeting == null
    val busy = entry != Entry.IDLE
    val emailOk = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordOk = if (register) password.length >= 6 else password.isNotEmpty()
    // El celular es opcional: pone su disco, pero no cuenta para el botón.
    val missing = listOf(nombre.isNotBlank(), emailOk, passwordOk).count { !it }
    val discs = listOf(nombre.isNotBlank(), telefono.isNotBlank(), emailOk, password.length >= 6).count { it }
    val submitted = attempt > 0

    val submit: () -> Unit = submit@{
        attempt++
        errorText = null
        val valid = (!register || nombre.isNotBlank()) && emailOk && passwordOk
        if (!valid || busy) return@submit
        scope.launch {
            val res = if (register && role != null && birthYear != null) {
                onRegister(nombre, email, password, telefono, role, birthYear)
            } else {
                onLogin(email, password)
            }
            res.onFailure {
                // Suelta el campo: así abre los ojos y niega.
                focus.clearFocus()
                errorText = authErrorMessage(it)
                failures++
            }
        }
    }

    val figure = greeting?.avatar ?: if (role == UserRole.COACH) SampleCoach else SampleStudent
    // En apaisado el campo fijo no puede comerse el formulario.
    val fieldHeight = minOf(
        when {
            WindowInsets.isImeVisible -> 140.dp
            greeting != null -> 300.dp
            else -> 224.dp
        },
        (LocalConfiguration.current.screenHeightDp * .4f).dp
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Fijo arriba: con el teclado abierto se sigue viendo cómo cierra los ojos.
        LimeField(height = fieldHeight) {
            EntryCharacter(
                figure = figure,
                register = register,
                done = entry == Entry.DONE,
                failures = failures,
                failed = errorText != null,
                eyesClosed = passwordFocused && !showPassword,
                emailFocused = emailFocused,
                discs = discs,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxSize().rise(120, 100.dp, 420)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                greeting != null -> {
                    Text("Hola otra vez, ${greeting.nombre}", style = MaterialTheme.typography.headlineSmall, color = MiProfeInk, modifier = Modifier.rise(200))
                    Text("Entras con ${greeting.correo}", style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted, modifier = Modifier.rise(240))
                }
                register -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    HeadCircle(figure, 40.dp)
                    Text(
                        "Te registras como ${if (role == UserRole.COACH) "entrenador" else "alumno"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeInk,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onChooseRole, enabled = !busy) {
                        Text("Cambiar", color = MiProfeInk, fontWeight = FontWeight.Bold)
                    }
                }
                else -> Text("Qué bueno verte otra vez", style = MaterialTheme.typography.headlineSmall, color = MiProfeInk, modifier = Modifier.rise(200))
            }

            if (register) {
                ErrorTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = "Nombre o apodo",
                    error = if (submitted && nombre.isBlank()) "Escribe tu nombre o apodo" else null,
                    attempt = attempt,
                    supporting = "Es el que ven los demás",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it },
                    label = { Text("Celular, privado hasta que aceptes un ${if (role == UserRole.COACH) "alumno" else "profe"}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true
                )
            }
            if (greeting == null) {
                ErrorTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Correo",
                    error = if (submitted && !emailOk) "Escribe un correo válido" else null,
                    attempt = attempt,
                    modifier = Modifier.onFocusChanged { emailFocused = it.isFocused },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
                )
            }
            ErrorTextField(
                value = password,
                onValueChange = { password = it },
                label = "Contraseña",
                error = if (submitted && !passwordOk) {
                    if (register) "Mínimo 6 caracteres" else "Escribe tu contraseña"
                } else null,
                attempt = attempt,
                supporting = if (register) "Mínimo 6 caracteres" else null,
                modifier = Modifier.onFocusChanged { passwordFocused = it.isFocused },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña"
                        )
                    }
                }
            )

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

            val pending = register && missing > 0
            MiProfePrimaryButton(
                text = when {
                    entry == Entry.DONE && register -> "Cuenta creada"
                    entry == Entry.DONE -> "Hola, ${welcomeName ?: greeting?.nombre.orEmpty()}"
                    pending -> if (missing == 1) "Te falta 1 dato" else "Te faltan $missing datos"
                    register -> "Crear cuenta"
                    errorText != null -> "Probar otra vez"
                    else -> "Entrar"
                },
                loading = entry == Entry.SENDING,
                // Con datos pendientes se ve apagado, pero tocarlo dice cuál falta.
                containerColor = if (pending) MiProfeRaised else MiProfeInk,
                contentColor = if (pending) MiProfeTextMuted else MiProfeOnInk,
                height = 52.dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = submit
            )

            val center = Modifier.align(Alignment.CenterHorizontally)
            if (!register) {
                TextButton(onClick = { forgot = true }, enabled = !busy, modifier = center) {
                    Text("¿Olvidaste tu contraseña?", color = MiProfeInk, fontWeight = FontWeight.SemiBold)
                }
            }
            if (greeting != null) {
                TextButton(onClick = onForget, enabled = !busy, modifier = center) {
                    Text("¿No eres ${greeting.nombre}? Usar otra cuenta", color = MiProfeInk, textAlign = TextAlign.Center)
                }
            } else {
                TextButton(
                    enabled = !busy,
                    modifier = center,
                    onClick = {
                        if (!register && role == null) onChooseRole()
                        else {
                            isRegisterMode = !register
                            errorText = null
                            attempt = 0
                        }
                    }
                ) {
                    Text(if (register) "¿Ya tienes cuenta? Ingresar" else "¿Primera vez aquí? Crear cuenta", color = MiProfeInk)
                }
            }

            // Accesos de prueba (solo builds DEBUG)
            if (BuildConfig.DEBUG) {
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

            Text(
                text = "Versión beta",
                style = MaterialTheme.typography.labelSmall,
                color = MiProfeTextMuted,
                modifier = center
            )
        }
    }

    if (forgot) {
        ForgotPasswordSheet(initialEmail = email, figure = figure, onSend = onReset, onDismiss = { forgot = false })
    }
}

/** Saluda, mira el correo, cierra los ojos en la clave, niega si falla y festeja al entrar. */
@Composable
private fun EntryCharacter(
    figure: AvatarStyle,
    register: Boolean,
    done: Boolean,
    failures: Int,
    failed: Boolean,
    eyesClosed: Boolean,
    emailFocused: Boolean,
    discs: Int,
    modifier: Modifier
) {
    val reduceMotion = rememberReduceMotion()
    val shake = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    var blink by remember { mutableStateOf(false) }

    LaunchedEffect(failures) {
        if (failures > 0 && !reduceMotion) shake.animateTo(0f, keyframes {
            durationMillis = 420
            -7f at 105
            7f at 210
            -5f at 315
        })
    }
    // Rebote al entrar, o al completar un dato del registro.
    LaunchedEffect(done, discs) {
        if (reduceMotion) return@LaunchedEffect
        val to = when {
            register && !done && discs > 0 -> 5f
            !register && done -> -16f
            else -> return@LaunchedEffect
        }
        val half = if (register) 110 else 190
        hop.animateTo(to, tween(half, easing = EmilEaseOut))
        hop.animateTo(0f, tween(half, easing = EmilEaseOut))
    }
    LaunchedEffect(register, done) {
        when {
            !register || !done -> lift.snapTo(0f)
            reduceMotion -> lift.snapTo(2f)
            else -> {
                lift.animateTo(1f, tween(400))
                delay(100)
                lift.animateTo(2f, tween(440))
            }
        }
    }
    LaunchedEffect(reduceMotion) {
        while (!reduceMotion) {
            delay(4200)
            blink = true
            delay(130)
            blink = false
        }
    }

    val stance = when {
        register && done -> Stance.LEVANTA
        register -> Stance.CARGA
        done -> Stance.FESTEJA
        failed || emailFocused || eyesClosed -> Stance.LIBRE
        else -> Stance.SALUDA
    }
    AvatarFigure(
        style = figure,
        stance = stance,
        modifier = modifier.graphicsLayer { translationY = hop.value.dp.toPx() },
        angles = if (stance == Stance.LEVANTA) liftAngles(lift.value) else null,
        eyesClosed = (eyesClosed && !done) || blink,
        mouthOpen = done,
        // La negación y la mirada al correo solo mueven la cabeza.
        tilt = if (shake.value != 0f) shake.value else if (emailFocused && !register) 6f else null,
        plates = discs
    )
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
