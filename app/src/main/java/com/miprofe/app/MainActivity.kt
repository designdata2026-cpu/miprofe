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
import com.miprofe.app.data.repository.MiProfeRepository
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.MiProfeToastHost
import com.miprofe.app.ui.components.coachSchedulesToPairs
import com.miprofe.app.ui.components.studentSchedulesToPairs
import com.miprofe.app.ui.screens.AdminPanelScreen
import com.miprofe.app.ui.screens.AuthOnboardingScreen
import com.miprofe.app.ui.screens.CoachPanelScreen
import com.miprofe.app.ui.screens.ProfileSetupScreen
import com.miprofe.app.ui.screens.SplashScreen
import com.miprofe.app.ui.screens.StudentPanelScreen
import com.miprofe.app.ui.theme.MiProfeTheme

class MainActivity : ComponentActivity() {
    private val repository by lazy { MiProfeRepository() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )

        setContent {
            MiProfeTheme {
                val state by repository.uiState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                var showSplash by remember { mutableStateOf(true) }
                var editingBodyProfile by remember { mutableStateOf(false) }

                var snackbarIsError by remember { mutableStateOf(false) }
                LaunchedEffect(state.statusMessage) {
                    val msg = state.statusMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarIsError = state.statusIsError
                        snackbarHostState.showSnackbar(
                            message = msg,
                            duration = if (snackbarIsError) SnackbarDuration.Long else SnackbarDuration.Short
                        )
                        repository.clearMessage()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (showSplash) {
                        SplashScreen(onFinished = { showSplash = false })
                    } else {
                        AnimatedContent(
                            targetState = Triple(state.currentUser?.id, state.currentUser?.perfilCompletado, editingBodyProfile),
                            transitionSpec = {
                                fadeIn(tween(durationMillis = 200, easing = EmilEaseOut)) togetherWith
                                    fadeOut(tween(durationMillis = 150, easing = EmilEaseOut))
                            },
                            label = "root_screen_transition"
                        ) { _ ->
                            val user = state.currentUser
                            if (user == null) {
                                AuthOnboardingScreen(
                                    state = state,
                                    onDemoSignIn = repository::signInWithDemoUser,
                                    onLogin = repository::loginWithEmail,
                                    onRegister = repository::registerWithEmail
                                )
                            } else if (!user.perfilCompletado || editingBodyProfile) {
                                val sp = state.studentProfiles[user.id]
                                val cp = state.coachProfiles[user.id]
                                val initHorarios = when {
                                    sp != null -> studentSchedulesToPairs(sp.horariosDisponibles)
                                    cp != null -> coachSchedulesToPairs(cp.disponibilidadHoraria)
                                    else -> emptySet()
                                }
                                ProfileSetupScreen(
                                    user = user,
                                    initialObjetivo = sp?.objetivo ?: "hipertrofia",
                                    initialEspecialidades = sp?.especialidadesInteres ?: cp?.especialidades ?: listOf("hipertrofia"),
                                    initialModalidad = sp?.modalidadPreferida ?: cp?.modalidades?.firstOrNull() ?: TrainingModality.PRESENCIAL,
                                    initialPresupuestoOTarifa = sp?.presupuestoMaxCop ?: cp?.tarifas?.sesionPresencialCop ?: 60000,
                                    initialHorarios = initHorarios,
                                    onSaveAndContinue = { foto, peso, estatura, edad, genero, ubicacion, objetivo, specs, mod, money, horarios ->
                                        repository.updateUserProfileSetup(
                                            userId = user.id,
                                            fotoPerfilUri = foto,
                                            pesoKg = peso,
                                            estaturaCm = estatura,
                                            edad = edad,
                                            generoCuerpo = genero,
                                            ubicacion = ubicacion,
                                            objetivoPrincipal = objetivo,
                                            especialidades = specs,
                                            modalidad = mod,
                                            presupuestoOTarifaCop = money,
                                            horarios = horarios
                                        )
                                        editingBodyProfile = false
                                    },
                                    onCancel = if (user.perfilCompletado) { { editingBodyProfile = false } } else null
                                )
                            } else {
                                when (user.rol) {
                                    UserRole.ALUMNO -> StudentPanelScreen(
                                        state = state,
                                        studentUser = user,
                                        onSignOut = {
                                            editingBodyProfile = false
                                            repository.signOut()
                                        },
                                        onOpenAvatarSetup = { editingBodyProfile = true },
                                        onSaveProfile = repository::updateStudentProfile,
                                        onPublishRequest = repository::publishOpenRequest,
                                        onSendProposal = repository::sendConnectionProposal,
                                        onRespondProposal = repository::respondToProposal
                                    )

                                    UserRole.COACH -> CoachPanelScreen(
                                        state = state,
                                        coachUser = user,
                                        onSignOut = {
                                            editingBodyProfile = false
                                            repository.signOut()
                                        },
                                        onOpenAvatarSetup = { editingBodyProfile = true },
                                        onSaveProfile = repository::updateCoachProfile,
                                        onSendProposal = repository::sendConnectionProposal,
                                        onRespondProposal = repository::respondToProposal
                                    )

                                    UserRole.ADMIN -> AdminPanelScreen(
                                        state = state,
                                        adminUser = user,
                                        onSignOut = {
                                            editingBodyProfile = false
                                            repository.signOut()
                                        },
                                        onVerifyCoach = repository::verifyCoach,
                                        onToggleUserActive = repository::toggleUserActive,
                                        onResolveReport = repository::resolveReport,
                                        onAddSpecialty = repository::addCatalogSpecialty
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
