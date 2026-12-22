package com.miprofe.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.miprofe.app.ui.MainViewModel
import com.miprofe.app.domain.model.AgeStatus
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.MiProfeToastHost
import com.miprofe.app.ui.components.coachSchedulesToPairs
import com.miprofe.app.ui.components.studentSchedulesToPairs
import com.miprofe.app.ui.navigation.OnboardingNavHost
import com.miprofe.app.ui.screens.onboarding.AgeScreen
import com.miprofe.app.ui.screens.onboarding.UnderageScreen
import com.miprofe.app.ui.screens.admin.AdminPanelScreen
import com.miprofe.app.ui.screens.AuthOnboardingScreen
import com.miprofe.app.ui.screens.coach.CoachPanelScreen
import com.miprofe.app.ui.screens.ProfileSetupScreen
import com.miprofe.app.ui.screens.SplashScreen
import com.miprofe.app.ui.screens.student.StudentPanelScreen
import com.miprofe.app.ui.theme.MiProfeTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )

        setContent {
            MiProfeTheme {
                // El ViewModel sobrevive a rotaciones y al cambio de tema; el repositorio
                // vive en la Application, así que la sesión ya no se pierde.
                val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory)
                val state by viewModel.uiState.collectAsState()
                val showSplash by viewModel.showSplash.collectAsState()
                val editingBodyProfile by viewModel.editingBodyProfile.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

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

                Box(modifier = Modifier.fillMaxSize()) {
                    // Mientras se restaura una sesión guardada se mantiene el splash,
                    // así no aparece un instante la pantalla de login.
                    val session = state.currentUser
                    val loading = state.sessionRestoring || (session != null &&
                        (state.ageStatus == AgeStatus.UNKNOWN || (!session.perfilCompletado && !state.setupLoaded)))
                    if (showSplash || loading) {
                        SplashScreen(onFinished = viewModel::onSplashFinished)
                    } else {
                        AnimatedContent(
                            targetState = state to editingBodyProfile,
                            // La pantalla saliente conserva su estado: si no, al cerrar sesión habría dos onboarding.
                            contentKey = { (s, editing) ->
                                listOf(s.currentUser?.id, s.currentUser?.perfilCompletado, s.ageStatus, editing)
                            },
                            transitionSpec = {
                                fadeIn(tween(durationMillis = 200, easing = EmilEaseOut)) togetherWith
                                    fadeOut(tween(durationMillis = 150, easing = EmilEaseOut))
                            },
                            label = "root_screen_transition"
                        ) { (shown, editing) ->
                            val user = shown.currentUser
                            if (user == null) {
                                OnboardingNavHost { role, birthYear, onChooseRole ->
                                    AuthOnboardingScreen(
                                        state = shown,
                                        role = role,
                                        birthYear = birthYear,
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
                                    onSignOut = viewModel::signOut
                                )
                            } else if (shown.ageStatus == AgeStatus.UNDERAGE) {
                                UnderageScreen(onDelete = viewModel::deleteAccount)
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
                                    initialEspecialidades = sp?.especialidadesInteres ?: cp?.especialidades ?: listOf("hipertrofia"),
                                    initialModalidad = sp?.modalidadPreferida ?: cp?.modalidades?.firstOrNull() ?: TrainingModality.PRESENCIAL,
                                    initialPresupuestoOTarifa = sp?.presupuestoMaxCop ?: cp?.tarifas?.sesionPresencialCop ?: 60000,
                                    initialHorarios = initHorarios,
                                    onProgress = { step, answers -> viewModel.saveSetupProgress(step, answers) },
                                    onSaveAndContinue = { viewModel.saveProfileSetup(user.id, it) },
                                    onCancel = if (user.perfilCompletado) viewModel::closeBodyProfileEditor else null
                                )
                            } else {
                                when (user.rol) {
                                    UserRole.ALUMNO -> StudentPanelScreen(
                                        state = shown,
                                        studentUser = user,
                                        onSignOut = viewModel::signOut,
                                        onOpenAvatarSetup = viewModel::openBodyProfileEditor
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

                    MiProfeToastHost(
                        hostState = snackbarHostState,
                        isError = snackbarIsError,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                bottom = if (state.currentUser?.perfilCompletado == true && !editingBodyProfile) 88.dp else 20.dp,
                                start = 16.dp,
                                end = 16.dp
                            )
                    )
                }
            }
        }
    }
}
