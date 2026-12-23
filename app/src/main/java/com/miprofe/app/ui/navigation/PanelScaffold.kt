package com.miprofe.app.ui.navigation

import com.miprofe.app.ui.theme.MiProfeOnLime
import com.miprofe.app.ui.theme.MiProfeOnInk
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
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
import com.miprofe.app.ui.components.rememberReduceMotion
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

/** Si la pestaña visible es [tab]. */
@Composable
fun NavHostController.isOn(tab: Enum<*>): Boolean =
    currentBackStackEntryAsState().value?.destination?.route == tab.name

/** Barra superior, barra inferior y un destino de navegación por pestaña. */
@Composable
fun <T : Enum<T>> PanelScaffold(
    navController: NavHostController,
    tabs: List<PanelTab<T>>,
    topBar: @Composable () -> Unit,
    bottomStrip: @Composable () -> Unit = {},
    content: LazyListScope.(T) -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: tabs.first().key.name
    val currentContent by rememberUpdatedState(content)
    val keys = remember { tabs.map { it.key } }
    val reduceMotion = rememberReduceMotion()
    // Todas las etiquetas encogen juntas hasta que la más larga cabe entera.
    val density = LocalDensity.current
    var labelScale by remember(density.fontScale, density.density) { mutableFloatStateOf(1f) }
    // Hacia dónde queda la pestaña de destino: 1 a la derecha, -1 a la izquierda.
    fun side(from: String?, to: String?) =
        if (keys.indexOfFirst { it.name == to } >= keys.indexOfFirst { it.name == from }) 1 else -1

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = topBar,
        snackbarHost = bottomStrip,
        bottomBar = {
            Box {
            NavigationBar(containerColor = MiProfeCard, contentColor = MiProfeInk, tonalElevation = 0.dp) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MiProfeInk,
                    selectedTextColor = MiProfeInk,
                    indicatorColor = Color.Transparent,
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
                        label = {
                            val style = MaterialTheme.typography.labelMedium
                            Text(
                                text = tab.label,
                                style = style.copy(fontSize = style.fontSize * labelScale),
                                maxLines = 1,
                                softWrap = false,
                                onTextLayout = { if (it.hasVisualOverflow && labelScale > 0.6f) labelScale -= 0.05f }
                            )
                        },
                        colors = navColors
                    )
                }
            }
            TabIndicator(
                selected = tabs.indexOfFirst { it.key.name == currentRoute }.coerceAtLeast(0),
                count = tabs.size,
                animate = !reduceMotion,
                modifier = Modifier.matchParentSize()
            )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = keys.first().name,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            enterTransition = {
                if (reduceMotion) fadeIn(tween(150)) else {
                    val d = side(initialState.destination.route, targetState.destination.route)
                    slideInHorizontally(tween(300, easing = EmilEaseOut)) { d * it } +
                        fadeIn(tween(300, easing = EmilEaseOut))
                }
            },
            exitTransition = {
                if (reduceMotion) fadeOut(tween(150)) else {
                    val d = side(initialState.destination.route, targetState.destination.route)
                    slideOutHorizontally(tween(300, easing = EmilEaseOut)) { -d * it * 34 / 100 } +
                        fadeOut(tween(300, easing = EmilEaseOut))
                }
            }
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

/** Raya lima sobre la pestaña activa: al cambiar, se estira por el camino y vuelve a su ancho. */
@Composable
private fun TabIndicator(selected: Int, count: Int, animate: Boolean, modifier: Modifier) {
    var from by remember { mutableFloatStateOf(selected.toFloat()) }
    var to by remember { mutableFloatStateOf(selected.toFloat()) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(selected) {
        if (to == selected.toFloat()) return@LaunchedEffect
        // Si se toca otra a mitad de camino, sale desde donde va.
        from = from + (to - from) * progress.value
        to = selected.toFloat()
        progress.snapTo(if (animate) 0f else 1f)
        progress.animateTo(1f, tween(320, easing = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)))
    }

    val lime = MiProfeLime
    Canvas(modifier) {
        // Los ítems de NavigationBar van repartidos con 8 dp entre ellos.
        val gap = 8.dp.toPx()
        val item = (size.width - gap * (count - 1)) / count
        val p = progress.value
        val center = (from + (to - from) * p) * (item + gap) + item / 2f
        val stretch = if (p < 0.45f) p / 0.45f else (1f - p) / 0.55f
        val width = (34 + 28 * stretch.coerceIn(0f, 1f)).dp.toPx()
        val radius = CornerRadius(4.dp.toPx())
        drawPath(
            Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(center - width / 2f, 0f, center + width / 2f, 4.dp.toPx()),
                        bottomLeft = radius,
                        bottomRight = radius
                    )
                )
            },
            lime
        )
    }
}
