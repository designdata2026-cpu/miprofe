package com.miprofe.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.screens.onboarding.AgeScreen
import com.miprofe.app.ui.screens.onboarding.UnderageScreen
import com.miprofe.app.ui.screens.onboarding.WelcomeScreen

private const val WELCOME = "welcome"
private const val UNDERAGE = "underage"

/**
 * Sin sesión: bienvenida -> edad -> registro. Solo se llega a `auth` con rol después de la edad.
 * El rol va en la ruta, así sobrevive a rotar y a que Android cierre la app.
 */
@Composable
fun OnboardingNavHost(auth: @Composable (role: UserRole?, birthYear: Int?, onChooseRole: () -> Unit) -> Unit) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "onboarding",
        enterTransition = { fadeIn(tween(durationMillis = 200, easing = EmilEaseOut)) },
        exitTransition = { fadeOut(tween(durationMillis = 150, easing = EmilEaseOut)) }
    ) {
        navigation(startDestination = WELCOME, route = "onboarding") {
            composable(WELCOME) {
                WelcomeScreen(
                    onPickRole = { navController.navigate("age/${it.name}") { launchSingleTop = true } },
                    onLogin = { navController.navigate("auth") { launchSingleTop = true } }
                )
            }
            composable("age/{role}") { entry ->
                val role = entry.arguments?.getString("role")
                AgeScreen(
                    onAdult = { year -> navController.navigate("auth?role=$role&year=$year") { launchSingleTop = true } },
                    // Se vacía la pila: atrás no vuelve a la pregunta.
                    onUnderage = { navController.navigate(UNDERAGE) { popUpTo(WELCOME) { inclusive = true } } }
                )
            }
            composable(UNDERAGE) { UnderageScreen() }
            composable("auth?role={role}&year={year}") { entry ->
                val role = entry.arguments?.getString("role")?.let { name -> UserRole.entries.find { it.name == name } }
                val year = entry.arguments?.getString("year")?.toIntOrNull()
                auth(role, year) { navController.popBackStack(WELCOME, inclusive = false) }
            }
        }
    }
}
