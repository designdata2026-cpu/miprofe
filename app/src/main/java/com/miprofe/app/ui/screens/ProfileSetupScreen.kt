package com.miprofe.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.GeoLocation
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.DynamicGymAvatar
import com.miprofe.app.ui.components.LocationPickerField
import com.miprofe.app.ui.components.ScheduleMatrixPicker
import com.miprofe.app.ui.components.SectionCard
import com.miprofe.app.ui.theme.MiProfeBlue
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeNavy
import com.miprofe.app.ui.theme.MiProfeSurface

/**
 * Cuestionario inicial completo al iniciar sesión / registrarse:
 * Foto de perfil, medidas, personaje dinámico al lado, objetivo/especialidades,
 * modalidad, presupuesto/tarifa, disponibilidad de horarios y ubicación exacta en mapa.
 */
@Composable
fun ProfileSetupScreen(
    user: User,
    initialObjetivo: String,
    initialEspecialidades: List<String>,
    initialModalidad: TrainingModality,
    initialPresupuestoOTarifa: Int,
    initialHorarios: Set<Pair<String, String>>,
    onSaveAndContinue: (
        fotoPerfilUri: String,
        pesoKg: Float,
        estaturaCm: Int,
        edad: Int,
        generoCuerpo: String,
        ubicacion: GeoLocation,
        objetivo: String,
        especialidades: List<String>,
        modalidad: TrainingModality,
        presupuestoOTarifaCop: Int,
        horarios: Set<Pair<String, String>>
    ) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var fotoUri by remember(user) { mutableStateOf(user.fotoPerfilUri) }
    var pesoKg by remember(user) { mutableFloatStateOf(user.pesoKg) }
    var estaturaCm by remember(user) { mutableIntStateOf(user.estaturaCm) }
    var edad by remember(user) { mutableIntStateOf(user.edad) }
    var generoCuerpo by remember(user) { mutableStateOf(user.generoCuerpo) }
    var ubicacion by remember(user) { mutableStateOf(user.ubicacionBase) }
    var objetivo by remember(initialObjetivo) { mutableStateOf(initialObjetivo) }
    var especialidades by remember(initialEspecialidades) {
        mutableStateOf(initialEspecialidades.toSet().ifEmpty { setOf("hipertrofia") })
    }
    var modalidad by remember(initialModalidad) { mutableStateOf(initialModalidad) }
    var moneyText by remember(initialPresupuestoOTarifa) { mutableStateOf(initialPresupuestoOTarifa.toString()) }
    var horarios by remember(initialHorarios) {
        mutableStateOf(initialHorarios.ifEmpty { setOf("LUN" to "17:00-21:00", "MIE" to "17:00-21:00") })
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            fotoUri = uri.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = MiProfeNavy,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "CUESTIONARIO INICIAL · ${user.rol.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MiProfeLime
                )
                Text(
                    text = "Hola, ${user.nombre}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "Completa tu perfil físico, horarios de entrenamiento y ubicación en mapa para conectarte mejor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        // Side-by-side: Dynamic Character + Sliders
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            DynamicGymAvatar(
                pesoKg = pesoKg,
                estaturaCm = estaturaCm,
                generoCuerpo = generoCuerpo,
                objetivo = objetivo,
                fotoPerfilUri = fotoUri,
                modifier = Modifier.weight(0.46f)
            )

            Card(
                modifier = Modifier.weight(0.54f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (fotoUri.isBlank()) "Foto perfil" else "Cambiar foto")
                    }

                    Text("Peso: ${pesoKg.toInt()} kg", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Slider(value = pesoKg, onValueChange = { pesoKg = it }, valueRange = 42f..135f)

                    Text("Estatura: $estaturaCm cm", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Slider(value = estaturaCm.toFloat(), onValueChange = { estaturaCm = it.toInt() }, valueRange = 145f..205f)

                    Text("Edad: $edad años", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Slider(value = edad.toFloat(), onValueChange = { edad = it.toInt() }, valueRange = 15f..70f)
                }
            }
        }

        SectionCard(
            title = "Complexión, objetivo y preferencias",
            subtitle = "Personaliza tu meta y modalidad en gimnasio"
        ) {
            Text("Estilo de personaje:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("masculino" to "Masculino", "femenino" to "Femenino", "neutro" to "Atlético").forEach { (key, label) ->
                    FilterChip(
                        selected = generoCuerpo == key,
                        onClick = { generoCuerpo = key },
                        label = { Text(label) }
                    )
                }
            }

            Text("Objetivo principal:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(GymCatalogs.objetivosGimnasio) { obj ->
                    FilterChip(
                        selected = objetivo == obj.key,
                        onClick = { objetivo = obj.key },
                        label = { Text(obj.label) }
                    )
                }
            }

            Text("Especialidades:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(GymCatalogs.especialidadesGimnasio) { esp ->
                    val sel = especialidades.contains(esp.key)
                    FilterChip(
                        selected = sel,
                        onClick = {
                            especialidades = if (sel) especialidades - esp.key else especialidades + esp.key
                        },
                        label = { Text(esp.label) }
                    )
                }
            }

            Text("Modalidad:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TrainingModality.entries) { m ->
                    FilterChip(
                        selected = modalidad == m,
                        onClick = { modalidad = m },
                        label = { Text(m.label) }
                    )
                }
            }

            OutlinedTextField(
                value = moneyText,
                onValueChange = { moneyText = it.filter(Char::isDigit) },
                label = {
                    Text(
                        if (user.rol == UserRole.COACH) "Tarifa por sesión presencial (COP)"
                        else "Presupuesto máximo por sesión (COP)"
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        SectionCard(
            title = "Disponibilidad de horarios",
            subtitle = "Selecciona los días y franjas en los que puedes entrenar"
        ) {
            ScheduleMatrixPicker(
                selectedSlots = horarios,
                onToggleSlot = { day, slot ->
                    val pair = day to slot
                    horarios = if (horarios.contains(pair)) horarios - pair else horarios + pair
                }
            )
        }

        SectionCard(
            title = "Ubicación exacta en mapa",
            subtitle = "Usa tu GPS o toca tu sector en el mapa"
        ) {
            LocationPickerField(
                location = ubicacion,
                label = "Punto donde vives o entrenas",
                onLocationSelected = { ubicacion = it }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onCancel != null) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text("Cancelar")
                }
            }
            Button(
                onClick = {
                    onSaveAndContinue(
                        fotoUri,
                        pesoKg,
                        estaturaCm,
                        edad,
                        generoCuerpo,
                        ubicacion,
                        objetivo,
                        especialidades.toList(),
                        modalidad,
                        moneyText.toIntOrNull() ?: initialPresupuestoOTarifa,
                        horarios
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MiProfeBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.4f).height(50.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar y entrar", fontWeight = FontWeight.Bold)
            }
        }
    }
}
