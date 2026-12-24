package com.miprofe.app.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.miprofe.app.data.remote.FirestoreMappers
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.model.GeoLocation
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import java.util.Locale

/**
 * Pide la ubicación: la primera vez explica para qué antes del diálogo del sistema.
 * Con el permiso ya dado va directo.
 */
@Composable
internal fun rememberLocationRequest(
    chooseLabel: String,
    onGranted: () -> Unit,
    onDenied: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    var explaining by rememberSaveable { mutableStateOf(false) }
    val wanted = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) onGranted() else onDenied()
    }
    if (explaining) {
        MiProfeSheet(onDismissRequest = { explaining = false }) { close ->
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Antes de usar tu ubicación", style = MaterialTheme.typography.titleLarge, color = MiProfeInk)
                Text(
                    "La usamos para proponerte tu zona. Es opcional y la ubicación aproximada basta. " +
                        "Los demás, incluidos los entrenadores, solo ven tu zona.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiProfeInk
                )
                MiProfePrimaryButton(
                    text = "Continuar",
                    height = 50.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { close { explaining = false; launcher.launch(wanted) } }
                )
                TextButton(onClick = { close { explaining = false } }, modifier = Modifier.fillMaxWidth()) {
                    Text(chooseLabel, color = MiProfeInk)
                }
            }
        }
    }
    return {
        if (wanted.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) onGranted()
        else explaining = true
    }
}

/** La zona y si ya hay un punto guardado; las coordenadas no se muestran. */
@Composable
fun LocationPickerField(
    location: GeoLocation,
    avatar: AvatarStyle,
    label: String,
    onLocationSelected: (GeoLocation) -> Unit
) {
    var showMap by rememberSaveable { mutableStateOf(false) }
    val hasZone = location.barrio.isNotBlank()

    OutlinedCard(
        onClick = { showMap = true },
        // Sin zona el punto no se guarda: primero se elige la zona.
        enabled = hasZone,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MiProfeInk)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MiProfeTextMuted)
                Text(
                    text = when {
                        !hasZone -> "Elige primero tu zona"
                        FirestoreMappers.isZoneCenter(location) -> "${location.barrio} · sin punto en el mapa"
                        else -> "${location.barrio} · punto guardado"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MiProfeInk
                )
            }
            Text("Mapa", style = MaterialTheme.typography.labelLarge, color = if (hasZone) MiProfeInk else MiProfeTextMuted)
        }
    }

    if (showMap) {
        MapLocationPickerScreen(
            initialLocation = location,
            avatar = avatar,
            onDismiss = { showMap = false },
            onConfirm = { picked ->
                showMap = false
                onLocationSelected(picked)
            }
        )
    }
}

private enum class MapStatus { LOADING, READY, FAILED }

private const val FAIL_AFTER_MS = 10_000
private const val CHECK_EVERY_MS = 700L

/** Pantalla completa con el pin fijo al centro: se mueve o se toca el mapa y el punto cambia. */
@Composable
private fun MapLocationPickerScreen(
    initialLocation: GeoLocation,
    avatar: AvatarStyle,
    onDismiss: () -> Unit,
    onConfirm: (GeoLocation) -> Unit
) {
    var latitude by rememberSaveable { mutableDoubleStateOf(initialLocation.latitud) }
    var longitude by rememberSaveable { mutableDoubleStateOf(initialLocation.longitud) }
    var asking by remember { mutableStateOf(false) }
    val moved = latitude != initialLocation.latitud || longitude != initialLocation.longitud
    val leave = { if (moved) asking = true else onDismiss() }

    Dialog(
        onDismissRequest = leave,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        FullScreenDialogWindow()
        val context = LocalContext.current
        var map by remember { mutableStateOf<MapView?>(null) }
        var status by remember { mutableStateOf(MapStatus.LOADING) }
        var attempt by remember { mutableIntStateOf(0) }
        var address by remember { mutableStateOf("") }
        var message by remember { mutableStateOf<String?>(null) }

        fun moveTo(lat: Double, lon: Double) {
            latitude = lat
            longitude = lon
            map?.controller?.setZoom(17.5)
            map?.controller?.animateTo(GeoPoint(lat, lon))
        }

        fun picked(lat: Double, lon: Double) = initialLocation.copy(latitud = lat, longitud = lon)

        fun locate() {
            message = "Buscando tu ubicación…"
            fetchBestGpsLocation(context) { found ->
                message = if (found == null) "No pudimos leer tu ubicación. Activa el GPS del teléfono." else null
                if (found != null) {
                    // Sin mapa no hay pin que revisar: se guarda lo que entregó el teléfono.
                    if (status == MapStatus.FAILED) onConfirm(picked(found.latitude, found.longitude))
                    else moveTo(found.latitude, found.longitude)
                }
            }
        }

        val askLocation = rememberLocationRequest(
            chooseLabel = "Elegir en el mapa",
            onGranted = { locate() },
            onDenied = { message = "Sin permiso de ubicación." }
        )

        LaunchedEffect(latitude, longitude) {
            delay(600)
            address = reverseGeocode(context, latitude, longitude)
        }

        // osmdroid no redibuja cuando falla una descarga: el cuadro quedaba gris hasta tocar el mapa.
        // Redibujar mientras falte alguno lo vuelve a pedir.
        LaunchedEffect(map, attempt) {
            val view = map ?: return@LaunchedEffect
            status = MapStatus.LOADING
            var waited = 0
            while (true) {
                view.invalidate()
                delay(CHECK_EVERY_MS)
                val tiles = view.overlayManager.tilesOverlay.tileStates
                if (tiles.total > 0 && tiles.notFound == 0) {
                    status = MapStatus.READY
                } else if (status == MapStatus.LOADING) {
                    waited += CHECK_EVERY_MS.toInt()
                    if (waited >= FAIL_AFTER_MS) {
                        status = if (tiles.total > tiles.notFound) MapStatus.READY else MapStatus.FAILED
                        if (status == MapStatus.FAILED) break
                    }
                }
            }
        }

        val dark = MiProfeSurface.luminance() < .5f
        val tileBack = MiProfeRaised.toArgb()
        val tileLine = MiProfeBorder.toArgb()

        // La ventana del diálogo no hereda el color de los iconos de la barra.
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                val bars = WindowCompat.getInsetsController(it, view)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
        }

        Column(Modifier.fillMaxSize().background(MiProfeSurface).statusBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                IconButton(onClick = leave) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = MiProfeInk)
                }
                Text("Tu punto en el mapa", style = MaterialTheme.typography.titleMedium, color = MiProfeInk)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx -> pickerMap(ctx, latitude, longitude, { lat, lon -> latitude = lat; longitude = lon }).also { map = it } },
                            update = { view ->
                                val tiles = view.overlayManager.tilesOverlay
                                tiles.loadingBackgroundColor = tileBack
                                tiles.loadingLineColor = tileLine
                                tiles.setColorFilter(if (dark) nightFilter else null)
                                view.invalidate()
                            },
                            onRelease = { it.onDetach() }
                        )
                        CenterPin(avatar, Modifier.align(Alignment.Center))
                        if (status == MapStatus.LOADING) {
                            Surface(
                                color = MiProfeCard,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(Modifier.size(14.dp), color = MiProfeInk, strokeWidth = 2.dp)
                                    Text("Cargando el mapa", style = MaterialTheme.typography.labelLarge, color = MiProfeInk)
                                }
                            }
                        }
                        Text(
                            "© colaboradores de OpenStreetMap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiProfeInk,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .background(MiProfeCard.copy(alpha = 0.85f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        SmallFloatingActionButton(
                            onClick = askLocation,
                            containerColor = MiProfeCard,
                            contentColor = MiProfeInk,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).padding(bottom = 16.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Usar mi ubicación")
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().background(MiProfeCard).padding(16.dp).navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            address.ifBlank { "Punto elegido en el mapa" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MiProfeInk
                        )
                        Text("Solo lo ves tú", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeInk) }
                        Spacer(Modifier.height(6.dp))
                        MiProfePrimaryButton(
                            text = "Guardar este punto",
                            enabled = status == MapStatus.READY,
                            height = 50.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onConfirm(picked(latitude, longitude)) }
                        )
                    }
                }
                if (status == MapStatus.FAILED) {
                    // Cubre el mapa sin quitarlo, para reintentar sin perder el punto.
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(MiProfeSurface)
                            .pointerBlock()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarFigure(avatar, Stance.LIBRE, Modifier.fillMaxWidth().height(220.dp))
                        Text(
                            "No pudimos cargar el mapa",
                            style = MaterialTheme.typography.titleLarge,
                            color = MiProfeInk,
                            textAlign = TextAlign.Center
                        )
                        message?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk, textAlign = TextAlign.Center)
                        }
                        MiProfePrimaryButton(
                            text = "Intentar de nuevo",
                            height = 50.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { message = null; status = MapStatus.LOADING; attempt++ }
                        )
                        MiProfeSecondaryButton(
                            text = "Usar mi ubicación",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = askLocation
                        )
                        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                            Text("Seguir solo con la zona", color = MiProfeInk)
                        }
                    }
                }
            }
        }
        if (asking) DiscardDialog(onStay = { asking = false }, onLeave = onDismiss)
    }
}

/** Lo que hay debajo no recibe los toques. */
@Composable
private fun Modifier.pointerBlock() = quietClickable(remember { MutableInteractionSource() }) { }

/** La cara de quien elige, con la punta justo en el centro del mapa. */
@Composable
private fun CenterPin(avatar: AvatarStyle, modifier: Modifier = Modifier) {
    val head = 52.dp
    val stem = 14.dp
    Column(
        modifier = modifier.offset(y = -(head + stem) / 2).semantics { contentDescription = "Tu punto" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(head).clip(CircleShape).background(MiProfeCard).border(3.dp, MiProfeInk, CircleShape)) {
            HeadCircle(avatar, head)
        }
        Box(Modifier.size(width = 3.dp, height = stem).background(MiProfeInk))
    }
}

// Invierte y vuelve a girar el tono: el fondo queda oscuro y el agua sigue azul.
private val nightFilter = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            0.574f, -1.430f, -0.144f, 0f, 255f,
            -0.426f, -0.430f, -0.144f, 0f, 255f,
            -0.426f, -1.430f, 0.856f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@SuppressLint("ClickableViewAccessibility")
private fun pickerMap(context: Context, lat: Double, lon: Double, onPoint: (Double, Double) -> Unit): MapView =
    MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        // Menos cuadros que descargar y nombres legibles en pantallas densas.
        isTilesScaledToDpi = true
        controller.setZoom(16.0)
        controller.setCenter(GeoPoint(lat, lon))
        // Solo lo que mueve un dedo cambia el punto: al abrir, el centro redondeado no cuenta.
        var touched = false
        setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_MOVE) touched = true
            if (event.actionMasked == MotionEvent.ACTION_DOWN) touched = false
            false
        }
        addMapListener(object : MapListener {
            fun report(): Boolean {
                if (touched) onPoint(mapCenter.latitude, mapCenter.longitude)
                return false
            }

            override fun onScroll(event: ScrollEvent?) = report()
            override fun onZoom(event: ZoomEvent?) = report()
        })
        overlays.add(
            MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                    if (p == null) return false
                    touched = false
                    onPoint(p.latitude, p.longitude)
                    controller.animateTo(p)
                    return true
                }

                override fun longPressHelper(p: GeoPoint?): Boolean = false
            })
        )
    }

@SuppressLint("MissingPermission")
internal fun fetchBestGpsLocation(
    context: Context,
    onResult: (Location?) -> Unit
) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (lm == null) {
        onResult(null)
        return
    }
    val lastGps = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
    val lastNet = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
    val bestLast = listOfNotNull(lastGps, lastNet).minByOrNull { it.accuracy }

    // Solo con permiso aproximado el proveedor es el de red; antes de Android 12 el GPS ni se puede pedir.
    val precise = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val providers = when {
        precise -> listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        else -> listOf(LocationManager.NETWORK_PROVIDER)
    }
    val provider = providers.firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    if (provider == null) {
        onResult(bestLast)
        return
    }

    var delivered = false
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!delivered) {
                delivered = true
                lm.removeUpdates(this)
                onResult(location)
            }
        }
    }
    runCatching {
        lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            if (!delivered) {
                delivered = true
                lm.removeUpdates(listener)
                onResult(bestLast)
            }
        }, 3500L)
    }.onFailure {
        onResult(bestLast)
    }
}

/** Calle y barrio, o la ciudad; vacío sin red. */
@Suppress("DEPRECATION")
private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
    runCatching {
        val addr = Geocoder(context, Locale("es", "CO")).getFromLocation(lat, lon, 1)?.firstOrNull()
        val street = listOfNotNull(addr?.thoroughfare, addr?.subThoroughfare).joinToString(" ").trim()
        listOfNotNull(street.ifBlank { null }, addr?.subLocality, addr?.locality ?: addr?.subAdminArea).joinToString(" · ")
    }.getOrDefault("")
}
