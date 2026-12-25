package com.miprofe.app.ui.navigation

import kotlinx.coroutines.delay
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.ui.components.AvatarStill
import com.miprofe.app.ui.components.HeadCrop
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeRaised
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

/** Íconos de trazo de la barra, sobre una rejilla de 24. El color lo pone [Icon]. */
object PanelIcons {
    val Explorar = stroke("M10.5 4a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13M15.5 15.5 20 20")
    val Comparar = stroke("M4 8h13M14 5l3 3-3 3M20 16H7M10 13l-3 3 3 3")
    val Megafono = stroke("M4 10v4h3l8 4V6l-8 4zM18 9.5a4 4 0 0 1 0 5M8 14v5")
    val Bandeja = stroke("M4 5h16v14H4zM4 14h4l1.5 2.5h5L16 14h4")
    val Perfil = stroke("M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8M4.5 20c.8-3.6 3.8-5.5 7.5-5.5s6.7 1.9 7.5 5.5")
    val Resumen = stroke("M4 4h7v9H4zM13 4h7v5h-7zM13 11h7v9h-7zM4 15h7v5H4z")
    val Metricas = stroke("M5 20V11M12 20V4M19 20v-6")
    val Verificar = stroke("M12 3l7.5 3v5.5c0 4.6-3 8-7.5 9.5-4.5-1.5-7.5-4.9-7.5-9.5V6zM8.5 12l2.5 2.5 4.5-5")
    val Reportes = stroke("M6 21V4M6 5c4-2.5 7 2 12-.5v9c-5 2.5-8-2-12 .5")
    val Catalogos = stroke("M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01")

    val Campana = stroke("M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20.5h4")

    internal fun stroke(path: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
            .build()
}

/** Pestaña de un panel. */
class PanelTab<T : Enum<T>>(
    val key: T,
    val label: String,
    val icon: ImageVector,
    val badge: Int = 0,
    /** La cara propia, en lugar del ícono. */
    val face: AvatarStyle? = null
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

/** Lo que los avisos deben dejar libre abajo: la barra visible y la franja. */
var panelClearance by mutableStateOf(0.dp)
    private set

/** La barra se va al bajar y vuelve al subir un poco. Cuenta lo que la lista se movió, no el dedo. */
internal class BarScroll(private val step: Float) {
    var hidden by mutableStateOf(false)
        private set
    private var run = 0f

    fun onScroll(moved: Float) {
        if (moved * run < 0) run = 0f
        run += moved
        if (run < -step) hidden = true else if (run > step / 2) hidden = false
    }

    fun show() {
        hidden = false
        run = 0f
    }

    companion object {
        fun selfCheck() {
            val bar = BarScroll(10f)
            bar.onScroll(0f)
            bar.onScroll(-8f)
            check(!bar.hidden)
            bar.onScroll(-4f)
            check(bar.hidden)
            bar.onScroll(3f)
            check(bar.hidden)
            bar.onScroll(3f)
            check(!bar.hidden)
            bar.onScroll(-20f)
            bar.show()
            check(!bar.hidden)
        }
    }
}

/** Con TalkBack o teclado físico la barra no se mueve: hay que poder llegar a ella. */
@Composable
private fun rememberAssisted(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var touchExploring by remember { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { touchExploring = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    val config = LocalConfiguration.current
    return touchExploring || (config.keyboard != Configuration.KEYBOARD_NOKEYS &&
        config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO)
}

/** Barra superior, barra flotante y un destino de navegación por pestaña. */
@Composable
fun <T : Enum<T>> PanelScaffold(
    navController: NavHostController,
    tabs: List<PanelTab<T>>,
    topBar: @Composable () -> Unit = {},
    bottomStrip: @Composable () -> Unit = {},
    content: LazyListScope.(T) -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: tabs.first().key.name
    val currentContent by rememberUpdatedState(content)
    val keys = remember { tabs.map { it.key } }
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current
    // Hacia dónde queda la pestaña de destino: 1 a la derecha, -1 a la izquierda.
    fun side(from: String?, to: String?) =
        if (keys.indexOfFirst { it.name == to } >= keys.indexOfFirst { it.name == from }) 1 else -1

    val barScroll = remember(density.density) { BarScroll(with(density) { 16.dp.toPx() }) }
    val scrollWatcher = remember(barScroll) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                barScroll.onScroll(consumed.y)
                return Offset.Zero
            }
        }
    }
    var barHeight by remember { mutableIntStateOf(0) }
    var stripHeight by remember { mutableIntStateOf(0) }
    val pinned = rememberAssisted() || stripHeight > 0
    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val hidden = keyboardOpen || (!pinned && barScroll.hidden)
    val navigationInset = WindowInsets.navigationBars.getBottom(density)

    LaunchedEffect(currentRoute, pinned) { barScroll.show() }
    val clearance = with(density) {
        (stripHeight + if (hidden) 0 else (barHeight - navigationInset).coerceAtLeast(0)).toDp()
    }
    SideEffect { panelClearance = clearance }
    DisposableEffect(Unit) { onDispose { panelClearance = 0.dp } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = topBar,
        snackbarHost = { Box(Modifier.onSizeChanged { stripHeight = it.height }) { bottomStrip() } },
        bottomBar = {
            Box(contentAlignment = Alignment.BottomCenter) {
            // Con tres botones la lista no se lee detrás de ellos; con gestos no hay nada que tapar.
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.tappableElement)
                    .background(MaterialTheme.colorScheme.background)
            )
            FloatingBar(
                tabs = tabs,
                currentRoute = currentRoute,
                hidden = hidden,
                reduceMotion = reduceMotion,
                onSelect = { navController.openTab(it) },
                modifier = Modifier.onSizeChanged { barHeight = it.height }
            )
            }
        }
    ) { padding ->
        val direction = LocalLayoutDirection.current
        // La lista pasa por debajo de la barra: el hueco va al final de ella, no afuera.
        val listPadding = PaddingValues(
            start = 16.dp, top = 16.dp, end = 16.dp,
            bottom = 16.dp + if (keyboardOpen) 0.dp else padding.calculateBottomPadding()
        )
        NavHost(
            navController = navController,
            startDestination = keys.first().name,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = padding.calculateStartPadding(direction),
                    top = padding.calculateTopPadding(),
                    end = padding.calculateEndPadding(direction)
                )
                // Con el teclado, la lista termina encima de él y el campo queda a la vista.
                .imePadding()
                .nestedScroll(scrollWatcher),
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
                    val listState = rememberLazyListState()
                    // Arriba del todo, o sin nada que mover, la barra está.
                    LaunchedEffect(listState, barScroll) {
                        snapshotFlow { listState.canScrollBackward }.collect { if (!it) barScroll.show() }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        tabContent(key)
                    }
                }
            }
        }
    }
}

/** La barra que flota: margen, borde fino y sombra; una marca lima corre hasta la pestaña abierta. */
@Composable
private fun <T : Enum<T>> FloatingBar(
    tabs: List<PanelTab<T>>,
    currentRoute: String,
    hidden: Boolean,
    reduceMotion: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier
) {
    // Todas las etiquetas encogen juntas hasta que la más larga cabe entera.
    val density = LocalDensity.current
    var labelScale by remember(density.fontScale, density.density) { mutableFloatStateOf(1f) }
    val away by animateFloatAsState(
        if (hidden) 1f else 0f,
        tween(if (reduceMotion) 150 else 220, easing = EmilEaseOut),
        label = "bar"
    )
    Box(
        modifier
            .graphicsLayer {
                if (reduceMotion) {
                    alpha = 1f - away
                    // Ya invisible, se aparta para no recibir toques.
                    translationY = if (away == 1f) size.height * 1.2f else 0f
                } else {
                    translationY = away * size.height * 1.2f
                }
            }
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MiProfeCard,
            border = BorderStroke(1.dp, MiProfeBorder),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 8.dp)) {
                TabIndicator(
                    selected = tabs.indexOfFirst { it.key.name == currentRoute }.coerceAtLeast(0),
                    count = tabs.size,
                    animate = !reduceMotion,
                    modifier = Modifier.matchParentSize()
                )
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.key.name
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .selectable(selected = selected, role = Role.Tab) { onSelect(tab.key) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Brinco corto al escogerla; no al abrir el panel.
                            val hop = remember { Animatable(0f) }
                            var was by remember { mutableStateOf(selected) }
                            LaunchedEffect(selected) {
                                val chosen = selected && !was
                                was = selected
                                if (chosen && !reduceMotion) {
                                    delay(60)
                                    hop.animateTo(-7f, tween(130, easing = EmilEaseOut))
                                    hop.animateTo(0f, tween(130))
                                } else hop.snapTo(0f)
                            }
                            Box(Modifier.height(30.dp).graphicsLayer { translationY = hop.value.dp.toPx() }, contentAlignment = Alignment.Center) {
                                BadgedBox(
                                    badge = {
                                        if (tab.badge > 0) {
                                            // El aro del color de la barra separa el contador de la marca.
                                            Box(Modifier.background(MiProfeCard, CircleShape).padding(2.dp)) {
                                                Badge(containerColor = MiProfeInk, contentColor = MiProfeOnInk) {
                                                    Text(
                                                        text = tab.badge.toString(),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    if (tab.face != null) {
                                        AvatarStill(
                                            tab.face,
                                            HeadCrop,
                                            Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) Color.Transparent else MiProfeRaised)
                                        )
                                    } else {
                                        Icon(tab.icon, null, tint = if (selected) MiProfeOnLime else MiProfeTextMuted)
                                    }
                                }
                            }
                            val style = MaterialTheme.typography.labelMedium
                            Text(
                                text = tab.label,
                                style = style.copy(fontSize = style.fontSize * labelScale),
                                color = if (selected) MiProfeInk else MiProfeTextMuted,
                                fontWeight = if (selected) FontWeight.SemiBold else null,
                                maxLines = 1,
                                softWrap = false,
                                // El aire entre etiquetas vecinas.
                                modifier = Modifier.padding(horizontal = 2.dp),
                                onTextLayout = { if (it.hasVisualOverflow && labelScale > 0.6f) labelScale -= 0.05f }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Marca lima tras el ícono activo: al cambiar, se estira por el camino y recupera su forma. */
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
        val item = size.width / count
        val p = progress.value
        val center = (from + (to - from) * p + 0.5f) * item
        val stretch = (if (p < 0.45f) p / 0.45f else (1f - p) / 0.55f).coerceIn(0f, 1f)
        val width = (56 * (1f + 0.35f * stretch)).dp.toPx()
        val height = (32 * (1f - 0.2f * stretch)).dp.toPx()
        // Centrada en el ícono, que ocupa los primeros 30 dp.
        drawRoundRect(
            color = lime,
            topLeft = Offset(center - width / 2f, 15.dp.toPx() - height / 2f),
            size = Size(width, height),
            cornerRadius = CornerRadius(height / 2f)
        )
    }
}
