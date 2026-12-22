package com.miprofe.app.ui.navigation

import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeOnInk
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeTextMuted

/** Pestaña de un panel. [highlight] pinta el contador en lima para lo que espera respuesta. */
class PanelTab<T : Enum<T>>(
    val key: T,
    val label: String,
    val icon: ImageVector,
    val badge: Int = 0,
    val highlight: Boolean = false
)

/** Cambia de pestaña sin apilar destinos y conservando el scroll de cada una. */
fun NavHostController.openTab(tab: Enum<*>) {
    navigate(tab.name) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Barra superior, barra inferior y un destino de navegación por pestaña. */
@Composable
fun <T : Enum<T>> PanelScaffold(
    navController: NavHostController,
    tabs: List<PanelTab<T>>,
    topBar: @Composable () -> Unit,
    content: LazyListScope.(T) -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: tabs.first().key.name
    val currentContent by rememberUpdatedState(content)
    val keys = remember { tabs.map { it.key } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = topBar,
        bottomBar = {
            NavigationBar(containerColor = MiProfeCard, contentColor = MiProfeInk, tonalElevation = 0.dp) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MiProfeOnLime,
                    selectedTextColor = MiProfeInk,
                    indicatorColor = MiProfeLime,
                    unselectedIconColor = MiProfeTextMuted,
                    unselectedTextColor = MiProfeTextMuted
                )
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.key.name,
                        onClick = { navController.openTab(tab.key) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (tab.badge > 0) {
                                        Badge(
                                            containerColor = if (tab.highlight) MiProfeLime else MiProfeInk,
                                            contentColor = if (tab.highlight) MiProfeOnLime else MiProfeOnInk
                                        ) {
                                            Text(
                                                text = tab.badge.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                                                fontWeight = if (tab.highlight) FontWeight.ExtraBold else null
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(tab.icon, null)
                            }
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = navColors
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = keys.first().name,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            enterTransition = { fadeIn(tween(durationMillis = 180, easing = EmilEaseOut)) },
            exitTransition = { fadeOut(tween(durationMillis = 130, easing = EmilEaseOut)) }
        ) {
            keys.forEach { key ->
                composable(key.name) {
                    val tabContent = currentContent
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        tabContent(key)
                    }
                }
            }
        }
    }
}
