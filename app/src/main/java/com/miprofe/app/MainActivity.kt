package com.miprofe.app

import com.miprofe.app.domain.model.mainRateCop
import androidx.compose.animation.EnterExitState
import com.miprofe.app.ui.navigation.panelClearance
import androidx.compose.animation.core.animateDpAsState
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miprofe.app.ui.MainViewModel
import com.miprofe.app.data.local.DevicePrefs
import com.miprofe.app.data.local.Greeting
import com.miprofe.app.ui.Entry
import com.miprofe.app.ui.components.EmilInOut
import com.miprofe.app.ui.components.ownAvatar
import com.miprofe.app.ui.components.rememberReduceMotion
import com.miprofe.app.domain.model.AgeStatus
import com.miprofe.app.domain.model.StudentProfile
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.MiProfeToastHost
import com.miprofe.app.ui.components.coachSchedulesToPairs
import com.miprofe.app.ui.components.studentSchedulesToPairs
import com.miprofe.app.ui.navigation.OnboardingNavHost
import com.miprofe.app.ui.screens.onboarding.AgeScreen
import com.miprofe.app.ui.screens.onboarding.StudentQuestionnaireScreen
import com.miprofe.app.ui.screens.onboarding.UnderageScreen
import com.miprofe.app.ui.screens.admin.AdminPanelScreen
import com.miprofe.app.ui.screens.AuthOnboardingScreen
import com.miprofe.app.ui.screens.coach.CoachPanelScreen
import com.miprofe.app.ui.screens.ProfileSetupScreen
import com.miprofe.app.ui.screens.SplashScreen
import com.miprofe.app.ui.screens.student.StudentPanelScreen
import com.miprofe.app.ui.screens.student.SuggestionsScreen
import com.miprofe.app.ui.theme.MiProfeTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MiProfeTheme { dark ->
                // Los iconos de las barras del sistema siguen al tema de la app, no al del teléfono.
                // Efecto de composición y no corrutina: corre antes que LimeStatusBar y no lo pisa.
                DisposableEffect(dark) {
                    val clear = android.graphics.Color.TRANSPARENT
                    val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    onDispose {}
                }
                // El ViewModel sobrevive a rotaciones y al cambio de tema; el repositorio
                // vive en la Application, así que la sesión ya no se pierde.
                val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory)
                val state by viewModel.uiState.collectAsState()
                val entry by viewModel.entry.collectAsState()
                val editingBodyProfile by viewModel.editingBodyProfile.collectAsState()
                val showSuggestions by viewModel.showSuggestions.collectAsState()
                val editingStep by viewModel.editingStep.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val reduceMotion = rememberReduceMotion()

                var snackbarIsError by remember { mutableStateOf(false) }
                LaunchedEffect(state.statusMessage) {
                    val msg = state.statusMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarIsError = state.statusIsError
                        snackbarHostState.showSnackbar(
                            message = msg,
                            duration = if (snackbarIsError) SnackbarDuration.Long else SnackbarDuration.Short
                        )
                        viewModel.clearMessage()
                    }
                }

                // Con sesión no hay recorrido, y queda guardado lo que necesita "Hola otra vez".
                val prefs = remember { DevicePrefs(applicationContext) }
                val me = state.currentUser
                LaunchedEffect(state.sessionRestoring, me?.id, me?.nombre, me?.avatar, me?.generoCuerpo) {
                    if (state.sessionRestoring || me != null) prefs.tourSeen = true
                    val correo = me?.let { viewModel.accountEmail(it.id) } ?: return@LaunchedEffect
                    val figure = ownAvatar(me)
                    prefs.save(Greeting(me.nombre, correo, figure))
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Mientras se restaura una sesión guardada se mantiene el splash,
                    // así no aparece un instante la pantalla de login.
                    // Mientras el personaje celebra el ingreso, la entrada sigue en pantalla.
                    val rootState = if (entry == Entry.IDLE) state else state.copy(currentUser = null)
                    val session = rootState.currentUser
                    val loading = entry == Entry.IDLE && (state.sessionRestoring || (session != null &&
                        (state.ageStatus == AgeStatus.UNKNOWN || (!session.perfilCompletado && !state.setupLoaded))))
                    val partsDone = listOf(
                        session != null,
                        state.ageStatus != AgeStatus.UNKNOWN,
                        session?.perfilCompletado == true || state.setupLoaded,
                        !state.sessionRestoring
                    ).count { it }
                    if (!loading) {
                        // Al volver del cuestionario o del editor, el panel sigue en la pestaña donde estaba.
                        val panelState = rememberSaveableStateHolder()
                        AnimatedContent(
                            targetState = Triple(rootState, editingBodyProfile to showSuggestions, editingStep),
                            // La pantalla saliente conserva su estado: si no, al cerrar sesión habría dos onboarding.
                            contentKey = { (s, flags, step) ->
                                // Sin sesión la entrada es una sola: si no, al ingresar se rehacía a media celebración.
                                if (s.currentUser == null) "entrada" else listOf(s.currentUser?.id, s.currentUser?.perfilCompletado, s.ageStatus, flags, step)
                            },
                            transitionSpec = {
                                fadeIn(tween(durationMillis = 200, easing = EmilEaseOut)) togetherWith
                                    fadeOut(tween(durationMillis = 150, easing = EmilEaseOut))
                            },
                            label = "root_screen_transition"
                        ) { (shown, flags, step) ->
                            val (editing, suggesting) = flags
                            val user = shown.currentUser
                            if (user == null) {
                                OnboardingNavHost { role, birthYear, greeting, onForget, onChooseRole ->
                                    AuthOnboardingScreen(
                                        state = shown,
                                        role = role,
                                        birthYear = birthYear,
                                        greeting = greeting,
                                        entry = entry,
                                        welcomeName = state.currentUser?.nombre,
                                        onForget = onForget,
                                        onReset = viewModel.sendPasswordReset,
                                        onChooseRole = onChooseRole,
                                        onDemoSignIn = viewModel::signInWithDemoUser,
                                        onLogin = viewModel::loginWithEmail,
                                        onRegister = viewModel::registerWithEmail
                                    )
                                }
                            } else if (shown.ageStatus == AgeStatus.NEEDED) {
                                AgeScreen(
                                    intro = "Necesitamos confirmar tu año de nacimiento, porque MiProfe es para mayores de 18. Solo lo ves tú.",
                                    onAdult = { viewModel.confirmAge(it) },
                                    onUnderage = { viewModel.declareUnderage() },
                                    onSignOut = viewModel::signOut,
                                    figure = ownAvatar(user)
                                )
                            } else if (shown.ageStatus == AgeStatus.UNDERAGE) {
                                UnderageScreen(onDelete = viewModel::deleteAccount)
                            } else if (user.rol == UserRole.ALUMNO && (!user.perfilCompletado || step != null)) {
                                StudentQuestionnaireScreen(
                                    user = user,
                                    profile = shown.studentProfiles[user.id] ?: StudentProfile(userId = user.id),
                                    health = shown.health,
                                    progress = shown.setupProgress,
                                    singleStep = step,
                                    onSave = viewModel::saveStudentStep,
                                    onSaveHealth = viewModel.saveHealth,
                                    onClose = viewModel::closeStep
                                )
                            } else if (!user.perfilCompletado || editing) {
                                val sp = shown.studentProfiles[user.id]
                                val cp = shown.coachProfiles[user.id]
                                val initHorarios = when {
                                    sp != null -> studentSchedulesToPairs(sp.horariosDisponibles)
                                    cp != null -> coachSchedulesToPairs(cp.disponibilidadHoraria)
                                    else -> emptySet()
                                }
                                ProfileSetupScreen(
                                    user = user,
                                    progress = shown.setupProgress,
                                    initialObjetivo = sp?.objetivo ?: "hipertrofia",
                                    bodyOnly = user.rol == UserRole.ALUMNO || user.perfilCompletado,
                                    initialEspecialidades = sp?.especialidadesInteres ?: cp?.especialidades ?: listOf("hipertrofia"),
                                    initialModalidad = sp?.modalidadPreferida ?: cp?.modalidades?.firstOrNull() ?: TrainingModality.PRESENCIAL,
                                    initialPresupuestoOTarifa = sp?.presupuestoMaxCop ?: cp?.mainRateCop ?: 60000,
                                    initialHorarios = initHorarios,
                                    onProgress = { step, answers -> viewModel.saveSetupProgress(step, answers) },
                                    onSaveAndContinue = { viewModel.saveProfileSetup(user.id, it) },
                                    onCancel = if (user.perfilCompletado) viewModel::closeBodyProfileEditor else null,
                                    offering = viewModel.offeringAvatar,
                                    coaches = shown.coachProfiles.values.filter { it.userId != user.id }
                                )
                            } else if (user.rol == UserRole.ALUMNO && suggesting) {
                                SuggestionsScreen(
                                    state = shown,
                                    studentUser = user,
                                    onPublish = viewModel.publishOpenRequest,
                                    onExplore = viewModel::closeSuggestions
                                )
                            } else {
                                panelState.SaveableStateProvider("panel:${user.id}") {
                                    when (user.rol) {
                                        UserRole.ALUMNO -> StudentPanelScreen(
                                            state = shown,
                                            studentUser = user,
                                            onSignOut = viewModel::signOut,
                                            onOpenAvatarSetup = viewModel::openBodyProfileEditor,
                                            onOpenStep = viewModel::openStep
                                        )

                                        UserRole.COACH -> CoachPanelScreen(
                                            state = shown,
                                            coachUser = user,
                                            onSignOut = viewModel::signOut,
                                            onOpenAvatarSetup = viewModel::openBodyProfileEditor
                                        )

                                        UserRole.ADMIN -> AdminPanelScreen(
                                            state = shown,
                                            adminUser = user,
                                            onSignOut = viewModel::signOut
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // La carga sale hacia la derecha, como las flechas del logo, y deja ver el inicio.
                    AnimatedVisibility(
                        visible = loading,
                        enter = EnterTransition.None,
                        exit = if (reduceMotion) fadeOut(tween(150)) else slideOutHorizontally(tween(520, easing = EmilInOut)) { (it * 1.35f).toInt() }
                    ) {
                        SplashScreen(partsDone = partsDone, leaving = !reduceMotion && transition.targetState == EnterExitState.PostExit)
                    }

                    // Los avisos quedan sobre la barra, esté o no a la vista.
                    val toastBottom by animateDpAsState(maxOf(20.dp, panelClearance + 8.dp), label = "toast")
                    MiProfeToastHost(
                        hostState = snackbarHostState,
                        isError = snackbarIsError,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                bottom = toastBottom,
                                start = 16.dp,
                                end = 16.dp
                            )
                    )
                }
            }
        }
    }
}
