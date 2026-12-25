package com.miprofe.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.data.local.DevicePrefs
import com.miprofe.app.data.local.Greeting
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.SampleCoach
import com.miprofe.app.ui.components.SampleStudent
import com.miprofe.app.ui.screens.onboarding.AgeScreen
import com.miprofe.app.ui.screens.onboarding.TourScreen
import com.miprofe.app.ui.screens.onboarding.UnderageScreen
import com.miprofe.app.ui.screens.onboarding.WelcomeScreen

private const val WELCOME = "welcome"
private const val RETURNING = "regreso"
private const val UNDERAGE = "underage"

/**
 * Sin sesión: recorrido (una vez) -> bienvenida -> edad -> registro. Solo se llega a `auth` con rol
 * después de la edad. El rol va en la ruta, así sobrevive a rotar y a que Android cierre la app.
 * Si ya se había entrado en este celular, arranca en "Hola otra vez".
 */
@Composable
fun OnboardingNavHost(
    auth: @Composable (role: UserRole?, birthYear: Int?, greeting: Greeting?, onForget: () -> Unit, onChooseRole: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { DevicePrefs(context) }
    val greeting = remember { prefs.greeting() }
    var tour by remember { mutableStateOf(!prefs.tourSeen && greeting == null) }
    if (tour) {
        TourScreen(onDone = {
            prefs.tourSeen = true
            tour = false
        })
        return
    }

    val navController = rememberNavController()
    val chooseRole: () -> Unit = {
        if (!navController.popBackStack(WELCOME, inclusive = false)) {
            navController.navigate(WELCOME) { popUpTo(RETURNING) { inclusive = true } }
        }
    }

    NavHost(
        navController = navController,
        startDestination = "onboarding",
        enterTransition = { fadeIn(tween(durationMillis = 200, easing = EmilEaseOut)) },
        exitTransition = { fadeOut(tween(durationMillis = 150, easing = EmilEaseOut)) }
    ) {
        navigation(startDestination = if (greeting != null) RETURNING else WELCOME, route = "onboarding") {
            composable(RETURNING) {
                auth(null, null, greeting, {
                    prefs.forget()
                    navController.navigate(WELCOME) { popUpTo(RETURNING) { inclusive = true } }
                    navController.navigate("auth")
                }, chooseRole)
            }
            composable(WELCOME) {
                WelcomeScreen(
                    onPickRole = { navController.navigate("age/${it.name}") { launchSingleTop = true } },
                    onLogin = { navController.navigate("auth") { launchSingleTop = true } }
                )
            }
            composable("age/{role}") { entry ->
                val role = entry.arguments?.getString("role")
                AgeScreen(
                    intro = "Solo usamos el año. MiProfe es para mayores de 18.",
                    figure = if (role == UserRole.COACH.name) SampleCoach else SampleStudent,
                    onBack = { navController.popBackStack() },
                    onAdult = { year -> navController.navigate("auth?role=$role&year=$year") { launchSingleTop = true } },
                    // Se vacía la pila: atrás no vuelve a la pregunta.
                    onUnderage = { navController.navigate(UNDERAGE) { popUpTo(WELCOME) { inclusive = true } } }
                )
            }
            composable(UNDERAGE) { UnderageScreen() }
            composable("auth?role={role}&year={year}") { entry ->
                val role = entry.arguments?.getString("role")?.let { name -> UserRole.entries.find { it.name == name } }
                val year = entry.arguments?.getString("year")?.toIntOrNull()
                auth(role, year, null, {}, chooseRole)
            }
        }
    }
}
