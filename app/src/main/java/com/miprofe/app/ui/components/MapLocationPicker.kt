package com.miprofe.app.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.miprofe.app.domain.model.GeoLocation
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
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

@Composable
fun LocationPickerField(
    location: GeoLocation,
    label: String = "Ubicación en el mapa",
    onLocationSelected: (GeoLocation) -> Unit
) {
    var showMap by remember { mutableStateOf(false) }

    OutlinedCard(
        onClick = { showMap = true },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MiProfeInk
                )
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MiProfeTextMuted
                    )
                    Text(
                        text = if (location.barrio.isBlank()) "Sin zona" else "${location.barrio}, ${location.ciudad}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MiProfeInk
                    )
                    Text(
                        text = "GPS: ${"%.5f".format(location.latitud)}, ${"%.5f".format(location.longitud)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                        color = MiProfeTextMuted
                    )
                }
            }
            MiProfeSecondaryButton(
                text = "Mapa",
                icon = Icons.Default.Map,
                height = 40.dp,
                onClick = { showMap = true }
            )
        }
    }

    if (showMap) {
        MapLocationPickerDialog(
            initialLocation = location,
            onDismiss = { showMap = false },
            onConfirm = { picked ->
                onLocationSelected(picked)
                showMap = false
            }
        )
    }
}

@Composable
fun MapLocationPickerDialog(
    initialLocation: GeoLocation,
    onDismiss: () -> Unit,
    onConfirm: (GeoLocation) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedLat by remember { mutableDoubleStateOf(initialLocation.latitud) }
    var pickedLon by remember { mutableDoubleStateOf(initialLocation.longitud) }
    var barrioText by remember { mutableStateOf(initialLocation.barrio) }
    var ciudadText by remember { mutableStateOf(initialLocation.ciudad) }
    var resolving by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var markerRef by remember { mutableStateOf<Marker?>(null) }

    fun movePinTo(lat: Double, lon: Double, zoom: Double = 17.0) {
        pickedLat = lat
        pickedLon = lon
        val pt = GeoPoint(lat, lon)
        markerRef?.position = pt
        mapViewRef?.controller?.animateTo(pt)
        mapViewRef?.controller?.setZoom(zoom)
        mapViewRef?.invalidate()

        resolving = true
        scope.launch {
            val resolved = reverseGeocode(context, lat, lon)
            if (resolved.first.isNotBlank()) barrioText = resolved.first
            if (resolved.second.isNotBlank()) ciudadText = resolved.second
            resolving = false
        }
    }

    fun requestCurrentGps() {
        gpsError = null
        resolving = true
        fetchBestGpsLocation(
            context = context,
            onResult = { loc ->
                resolving = false
                if (loc != null) {
                    movePinTo(loc.latitude, loc.longitude, 17.8)
                } else {
                    gpsError = "Activa el GPS del teléfono o toca directamente en el mapa."
                }
            }
        )
    }

    val askLocation = rememberLocationRequest(
        chooseLabel = "Elegir en el mapa",
        onGranted = { requestCurrentGps() },
        onDenied = { gpsError = "Permiso de ubicación denegado. Puedes tocar el mapa manualmente." }
    )

    MiProfeDialog(onDismissRequest = onDismiss, fullHeight = true) { close ->
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ubicación exacta",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MiProfeInk
                        )
                        Text(
                            text = "Usa tu GPS o toca tu calle en el mapa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiProfeTextMuted
                        )
                    }
                    MiProfeSecondaryButton(
                        text = "Mi GPS",
                        icon = Icons.Default.MyLocation,
                        height = 40.dp,
                        onClick = askLocation
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(16.0)
                                val startPoint = GeoPoint(pickedLat, pickedLon)
                                controller.setCenter(startPoint)

                                val marker = Marker(this).apply {
                                    position = startPoint
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    title = "Tu punto exacto"
                                }
                                overlays.add(marker)
                                markerRef = marker
                                mapViewRef = this

                                val receiver = object : MapEventsReceiver {
                                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                        if (p == null) return false
                                        movePinTo(p.latitude, p.longitude, zoomLevelDouble.coerceAtLeast(16.0))
                                        return true
                                    }

                                    override fun longPressHelper(p: GeoPoint?): Boolean = false
                                }
                                overlays.add(0, MapEventsOverlay(receiver))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (resolving) {
                    LinearProgressIndicator(
                        color = MiProfeInk,
                        trackColor = MiProfeBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                }
                if (!gpsError.isNullOrBlank()) {
                    Text(
                        text = gpsError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = barrioText,
                        onValueChange = { barrioText = it },
                        label = { Text("Barrio / Dirección") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = ciudadText,
                        onValueChange = { ciudadText = it },
                        label = { Text("Ciudad") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { close(onDismiss) }) {
                        Text("Cancelar", color = MiProfeTextMuted, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    MiProfePrimaryButton(
                        text = "Confirmar ubicación",
                        height = 42.dp,
                        onClick = {
                            close {
                                onConfirm(
                                    GeoLocation(
                                        latitud = pickedLat,
                                        longitud = pickedLon,
                                        barrio = barrioText.trim().ifBlank { "Punto en mapa" },
                                        ciudad = ciudadText.trim().ifBlank { "Valle de Aburrá" }
                                    )
                                )
                            }
                        }
                    )
                }
            }
    }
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

@Suppress("DEPRECATION")
private suspend fun reverseGeocode(
    context: Context,
    lat: Double,
    lon: Double
): Pair<String, String> = withContext(Dispatchers.IO) {
    runCatching {
        val geocoder = Geocoder(context, Locale("es", "CO"))
        val list = geocoder.getFromLocation(lat, lon, 1)
        val addr = list?.firstOrNull()
        val street = listOfNotNull(addr?.thoroughfare, addr?.subThoroughfare).joinToString(" ").trim()
        val barrio = listOfNotNull(addr?.subLocality, street.ifBlank { null }).joinToString(" · ")
        val ciudad = addr?.locality ?: addr?.subAdminArea ?: ""
        barrio to ciudad
    }.getOrDefault("" to "")
}
