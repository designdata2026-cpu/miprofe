package com.miprofe.app.ui.screens.onboarding

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.rememberTextMeasurer
import com.miprofe.app.ui.components.slotsSentence
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.AlertSeverity
import com.miprofe.app.ui.components.MiProfeAlertBanner
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.MiProfeSecondaryButton
import com.miprofe.app.ui.components.ScheduleMatrixPicker
import com.miprofe.app.ui.components.ZonePicker
import com.miprofe.app.ui.components.fetchBestGpsLocation
import com.miprofe.app.ui.components.rememberLocationRequest
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted

private const val MAX_KM_FROM_ZONE = 20.0

private val skippable = setOf(
    StudentQuestions.ANTIGUEDAD,
    StudentQuestions.LUGAR,
    StudentQuestions.PROFE,
    StudentQuestions.MOLESTIAS,
    StudentQuestions.HORARIOS
)

/**
 * Cuestionario del alumno: una pregunta por pantalla. Cada "Seguir" guarda la respuesta.
 * Con [singleStep] se abre una sola pregunta desde Perfil.
 */
@Composable
fun StudentQuestionnaireScreen(
    user: User,
    profile: StudentProfile,
    health: HealthData?,
    progress: SetupProgress?,
    singleStep: String?,
    onSave: (User, StudentProfile, Set<String>, SetupProgress, finished: Boolean) -> Unit,
    onSaveHealth: (HealthData) -> Unit,
    onClose: () -> Unit
) {
    var current by rememberSaveable(singleStep) {
        mutableStateOf(singleStep ?: progress?.pasoId?.ifBlank { null } ?: StudentQuestions.NOMBRE)
    }
    val saved = progress ?: SetupProgress()
    val steps = StudentQuestions.steps(profile.objetivo)
    // Lo que venga de antes sin haberlo respondido aquí no se muestra como respuesta.
    val answered = singleStep != null || current in saved.completados

    fun advance(newUser: User, newProfile: StudentProfile, fields: Set<String>, skipped: Boolean) {
        val done = saved.copy(
            completados = if (skipped) saved.completados - current else saved.completados + current,
            omitidos = if (skipped) saved.omitidos + current else saved.omitidos - current
        )
        if (singleStep != null) {
            onSave(newUser, newProfile, fields, done, true)
            onClose()
            return
        }
        val order = StudentQuestions.steps(newProfile.objetivo)
        val next = order.getOrNull(order.indexOf(current) + 1)
        if (next == null) {
            onSave(newUser.copy(perfilCompletado = true), newProfile, fields, done, true)
        } else {
            onSave(newUser, newProfile, fields, done.copy(pasoId = next), false)
            current = next
        }
    }

    val previous = steps.getOrNull(steps.indexOf(current) - 1).takeIf { singleStep == null }
    fun goBack() {
        if (previous != null) current = previous else onClose()
    }
    BackHandler(enabled = previous != null || singleStep != null) { goBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiProfeSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            // Cada pregunta empieza arriba.
            .verticalScroll(key(current) { rememberScrollState() })
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (singleStep == null) Progress(steps, current, profile.objetivo)
        if (previous != null || singleStep != null) {
            TextButton(onClick = { goBack() }) {
                Text(if (singleStep == null) "Atrás" else "Cancelar", color = MiProfeInk)
            }
        }
        key(current) {
            val skip: () -> Unit = { advance(user, profile.cleared(current), fieldsOf(current), true) }
            when (current) {
                StudentQuestions.NOMBRE -> NameStep(user) { name, photo ->
                    advance(user.copy(nombre = name, fotoPerfilUri = photo), profile, emptySet(), false)
                }

                StudentQuestions.ANTIGUEDAD -> SingleChoiceStep(
                    title = "¿Hace cuánto entrenas?",
                    options = StudentQuestions.antiguedad,
                    initial = profile.antiguedad.takeIf { answered }.orEmpty(),
                    optional = true,
                    onSkip = skip
                ) {
                    advance(
                        user,
                        profile.copy(antiguedad = it, nivelExperiencia = StudentQuestions.levelFor(it)),
                        fieldsOf(current),
                        false
                    )
                }

                StudentQuestions.LUGAR -> SingleChoiceStep(
                    title = "¿Dónde entrenas o te gustaría?",
                    options = StudentQuestions.lugares,
                    initial = profile.lugar.takeIf { answered }.orEmpty(),
                    optional = true,
                    onSkip = skip
                ) {
                    advance(
                        user,
                        profile.copy(lugar = it, modalidadPreferida = StudentQuestions.modalityFor(it)),
                        fieldsOf(current),
                        false
                    )
                }

                StudentQuestions.META -> SingleChoiceStep(
                    title = "Tu meta principal",
                    options = GymCatalogs.objetivosGimnasio,
                    initial = profile.objetivo.takeIf { answered }.orEmpty(),
                    optional = false,
                    onSkip = skip
                ) { advance(user, profile.copy(objetivo = it), fieldsOf(current), false) }

                StudentQuestions.DISCIPLINA -> DisciplineStep(profile, answered) { now, wanted ->
                    advance(
                        user,
                        profile.copy(
                            disciplinaActual = now,
                            disciplinaDeseada = wanted,
                            especialidadesInteres = listOf(wanted).filter { it != StudentQuestions.NO_SE }
                        ),
                        fieldsOf(current),
                        false
                    )
                }

                StudentQuestions.PROFE -> CoachStyleStep(profile, answered, skip) { styles, budget ->
                    advance(user, profile.copy(estiloProfe = styles, presupuestoMaxCop = budget), fieldsOf(current), false)
                }

                StudentQuestions.MOLESTIAS -> HealthStep(
                    pause = profile.antiguedad == "pausa",
                    health = health,
                    onSkip = { advance(user, profile, emptySet(), health == null) }
                ) {
                    onSaveHealth(it)
                    advance(user, profile, emptySet(), false)
                }

                StudentQuestions.HORARIOS -> ScheduleStep(profile, answered, skip) {
                    advance(user, profile.copy(horariosDisponibles = it), fieldsOf(current), false)
                }

                else -> ZoneStep(user, profile, answered) { location, city ->
                    advance(
                        user.copy(ubicacionBase = location),
                        profile.copy(zonasPreferidas = listOf(location.barrio).filter { it.isNotBlank() }, ciudad = city),
                        fieldsOf(current),
                        false
                    )
                }
            }
        }
    }
}

/** Campos de student_profiles que escribe cada paso. */
private fun fieldsOf(step: String): Set<String> = when (step) {
    StudentQuestions.ANTIGUEDAD -> setOf("antiguedad", "nivel_experiencia")
    StudentQuestions.LUGAR -> setOf("lugar", "modalidad_preferida")
    StudentQuestions.META -> setOf("objetivo")
    StudentQuestions.DISCIPLINA -> setOf("disciplina_actual", "disciplina_deseada", "especialidades_interes")
    StudentQuestions.PROFE -> setOf("estilo_profe", "presupuesto_max_cop")
    StudentQuestions.HORARIOS -> setOf("horarios_disponibles")
    StudentQuestions.ZONA -> setOf("zonas_preferidas", "ciudad")
    else -> emptySet()
}

/** Lo saltado queda vacío. */
private fun StudentProfile.cleared(step: String): StudentProfile = when (step) {
    StudentQuestions.ANTIGUEDAD -> copy(antiguedad = "", nivelExperiencia = null)
    StudentQuestions.LUGAR -> copy(lugar = "", modalidadPreferida = null)
    StudentQuestions.PROFE -> copy(estiloProfe = emptyList(), presupuestoMaxCop = null)
    StudentQuestions.HORARIOS -> copy(horariosDisponibles = emptyList())
    else -> this
}

@Composable
private fun Progress(steps: List<String>, current: String, meta: String) {
    val tramo = StudentQuestions.tramoOf(current, meta)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(StudentQuestions.tramos[tramo], style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(StudentQuestions.tramos.size) { i ->
                val inside = steps.filter { StudentQuestions.tramoOf(it, meta) == i }
                val filled = when {
                    i < tramo -> 1f
                    i > tramo -> 0f
                    else -> (inside.indexOf(current) + 1f) / inside.size
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MiProfeBorder)
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(filled).background(MiProfeInk))
                }
            }
        }
    }
}

@Composable
private fun Question(title: String, optional: Boolean = false, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (optional) Text("Opcional", style = MaterialTheme.typography.labelMedium, color = MiProfeTextMuted)
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MiProfeInk)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted) }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<CatalogItem>, selected: Collection<String>, onClick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            FilterChip(selected = it.key in selected, onClick = { onClick(it.key) }, label = { Text(it.label) })
        }
    }
}

/** En lo opcional, "Completar después" pesa igual que "Seguir". */
@Composable
private fun Buttons(enabled: Boolean, onSkip: (() -> Unit)?, onNext: () -> Unit) {
    val focus = LocalFocusManager.current
    val next = { focus.clearFocus(); onNext() }
    if (onSkip == null) {
        MiProfePrimaryButton(text = "Seguir", enabled = enabled, height = 50.dp, modifier = Modifier.fillMaxWidth(), onClick = next)
    } else {
        SkipOr("Seguir", enabled, onSkip, next)
    }
}

/** "Completar después" y la otra salida, del mismo peso: lado a lado, o apiladas si el texto se cortaría. */
@Composable
private fun SkipOr(text: String, enabled: Boolean, onSkip: () -> Unit, onNext: () -> Unit) {
    val skip = "Completar después"
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Lo que queda para el texto en cada mitad, sin el margen del botón.
        val room = with(density) { ((maxWidth - 10.dp) / 2 - 28.dp).roundToPx() }
        val fits = listOf(skip, text).all { label ->
            // Ninguna palabra partida y, como mucho, las dos líneas que admite el botón.
            label.split(' ').all { measurer.measure(it, style).size.width <= room } &&
                !measurer.measure(label, style, maxLines = 2, constraints = Constraints(maxWidth = room)).hasVisualOverflow
        }
        val button: @Composable (String, Boolean, () -> Unit, Modifier) -> Unit = { label, on, click, modifier ->
            MiProfeSecondaryButton(text = label, enabled = on, height = 50.dp, modifier = modifier, onClick = click)
        }
        if (fits) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                button(skip, true, onSkip, Modifier.weight(1f))
                button(text, enabled, onNext, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                button(text, enabled, onNext, Modifier.fillMaxWidth())
                button(skip, true, onSkip, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun NameStep(user: User, onNext: (name: String, photo: String) -> Unit) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(user.nombre) }
    var photo by rememberSaveable { mutableStateOf(user.fotoPerfilUri) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            photo = uri.toString()
        }
    }
    Question("¿Cómo te llamamos?", subtitle = "Tu nombre o apodo. Es el que ven los coaches.")
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Nombre o apodo") },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
        Text(if (photo.isBlank()) "Agregar foto (opcional)" else "Foto elegida. Cambiar", color = MiProfeInk)
    }
    Buttons(enabled = name.isNotBlank(), onSkip = null) { onNext(name.trim(), photo) }
}

@Composable
private fun SingleChoiceStep(
    title: String,
    options: List<CatalogItem>,
    initial: String,
    optional: Boolean,
    onSkip: () -> Unit,
    onNext: (String) -> Unit
) {
    var selected by rememberSaveable(initial) { mutableStateOf(initial) }
    Question(title, optional)
    Chips(options, listOf(selected)) { selected = it }
    Buttons(enabled = selected.isNotBlank(), onSkip = onSkip.takeIf { optional }) { onNext(selected) }
}

@Composable
private fun DisciplineStep(profile: StudentProfile, answered: Boolean, onNext: (now: String, wanted: String) -> Unit) {
    val neverTrained = profile.antiguedad == "nunca"
    var now by rememberSaveable { mutableStateOf(profile.disciplinaActual.takeIf { answered }.orEmpty()) }
    var wanted by rememberSaveable { mutableStateOf(profile.disciplinaDeseada.takeIf { answered }.orEmpty()) }
    Question("Tu disciplina")
    if (!neverTrained) {
        Label("¿Qué practicas hoy? (opcional)")
        Chips(GymCatalogs.especialidadesGimnasio + CatalogItem("ninguna", "Nada por ahora"), listOf(now)) {
            now = if (now == it) "" else it
        }
    }
    Label("¿Qué quieres practicar?")
    Chips(GymCatalogs.especialidadesGimnasio + CatalogItem(StudentQuestions.NO_SE, "No sé, sugiéreme"), listOf(wanted)) {
        wanted = it
    }
    Buttons(enabled = wanted.isNotBlank(), onSkip = null) { onNext(if (neverTrained) "" else now, wanted) }
}

@Composable
private fun CoachStyleStep(
    profile: StudentProfile,
    answered: Boolean,
    onSkip: () -> Unit,
    onNext: (styles: List<String>, budget: Int?) -> Unit
) {
    var styles by rememberSaveable {
        mutableStateOf(
            ArrayList(
                when {
                    answered -> profile.estiloProfe
                    profile.antiguedad == "nunca" -> listOf("paciencia")
                    else -> emptyList()
                }
            )
        )
    }
    var budget by rememberSaveable {
        mutableStateOf(profile.presupuestoMaxCop?.takeIf { answered }?.toString().orEmpty())
    }
    Question("¿Qué profe buscas?", optional = true, subtitle = "Elige hasta ${StudentQuestions.MAX_ESTILOS}")
    Chips(StudentQuestions.estilosFor(profile.antiguedad), styles) {
        if (it in styles) styles = ArrayList(styles - it)
        else if (styles.size < StudentQuestions.MAX_ESTILOS) styles = ArrayList(styles + it)
    }
    OutlinedTextField(
        value = budget,
        onValueChange = { budget = it.filter(Char::isDigit).take(7) },
        label = { Text("Presupuesto por sesión (COP)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    val value = budget.toIntOrNull()?.takeIf { it > 0 }
    Buttons(enabled = styles.isNotEmpty() || value != null, onSkip = onSkip) { onNext(styles, value) }
}

@Composable
private fun HealthStep(pause: Boolean, health: HealthData?, onSkip: () -> Unit, onSave: (HealthData) -> Unit) {
    var accepted by rememberSaveable { mutableStateOf(health != null) }
    val title = if (pause) "¿Paraste por alguna molestia?" else "¿Algo que debamos cuidar?"
    if (!accepted) {
        Question(
            title,
            optional = true,
            subtitle = "Cuéntanos si hay algo que cuidar. Es un dato de salud y no tienes que darlo. " +
                "Se guarda en tu cuenta y solo tú puedes verlo. Ningún entrenador lo ve en la app."
        )
        SkipOr("Sí, quiero contarlo", true, onSkip) { accepted = true }
        return
    }

    // "zona" = pasada; "zona!" = actual.
    var chosen by rememberSaveable(health) {
        mutableStateOf(ArrayList(health?.molestias.orEmpty().map { if (it.actual) "${it.zona}!" else it.zona }))
    }
    var note by rememberSaveable(health) { mutableStateOf(health?.nota.orEmpty()) }
    val zones = chosen.map { it.removeSuffix("!") }
    Question(title, optional = true, subtitle = "Marca dónde")
    Chips(StudentQuestions.zonasCuerpo, zones) { zone ->
        chosen = if (zone in zones) ArrayList(chosen.filterNot { it.removeSuffix("!") == zone })
        else ArrayList(chosen + zone)
    }
    StudentQuestions.zonasCuerpo.filter { it.key in zones }.forEach { item ->
        val now = "${item.key}!" in chosen
        Label("${item.label}: ¿es actual o pasada?")
        Chips(listOf(CatalogItem("actual", "Actual"), CatalogItem("pasada", "Pasada")), listOf(if (now) "actual" else "pasada")) {
            chosen = ArrayList(chosen.map { entry ->
                if (entry.removeSuffix("!") != item.key) entry else if (it == "actual") "${item.key}!" else item.key
            })
        }
    }
    OutlinedTextField(
        value = note,
        onValueChange = { note = it.take(300) },
        label = { Text("Nota (opcional)") },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        minLines = 2
    )
    if (chosen.any { it.endsWith("!") }) {
        MiProfeAlertBanner(
            severity = AlertSeverity.WARNING,
            message = "Si el dolor es fuerte, reciente o un médico te dio restricciones, consúltalo antes de empezar. " +
                "MiProfe no da diagnósticos."
        )
    }
    Buttons(enabled = chosen.isNotEmpty() || note.isNotBlank(), onSkip = onSkip) {
        onSave(HealthData(chosen.map { Molestia(it.removeSuffix("!"), it.endsWith("!")) }, note.trim()))
    }
}

@Composable
private fun ScheduleStep(
    profile: StudentProfile,
    answered: Boolean,
    onSkip: () -> Unit,
    onNext: (List<StudentSchedule>) -> Unit
) {
    var slots by rememberSaveable {
        mutableStateOf(ArrayList(if (answered) profile.horariosDisponibles.map { "${it.dia}|${it.franja}" } else emptyList()))
    }
    val pairs = slots.map { it.substringBefore('|') to it.substringAfter('|') }
    Question("¿Cuándo puedes?", optional = true, subtitle = "Días y franjas")
    var attempted by remember { mutableStateOf(false) }
    ScheduleMatrixPicker(
        selectedSlots = pairs.toSet(),
        onToggleSlot = { day, hours ->
            val entry = "$day|$hours"
            slots = ArrayList(if (entry in slots) slots - entry else slots + entry)
        }
    )
    if (slots.isNotEmpty()) {
        Text(slotsSentence(pairs.toSet()), style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
    } else if (attempted) {
        MiProfeAlertBanner(severity = AlertSeverity.WARNING, message = "Selecciona al menos un día y franja horaria")
    }
    Buttons(enabled = true, onSkip = onSkip) {
        if (slots.isEmpty()) attempted = true else onNext(pairs.map { StudentSchedule(it.first, it.second) })
    }
}

@Composable
private fun ZoneStep(
    user: User,
    profile: StudentProfile,
    answered: Boolean,
    onNext: (GeoLocation, city: String) -> Unit
) {
    if (profile.lugar == "virtual") {
        var city by rememberSaveable { mutableStateOf(profile.ciudad.takeIf { answered }.orEmpty()) }
        Question("¿En qué ciudad estás?", subtitle = "Entrenas virtual: la distancia no cuenta.")
        Chips(GymCatalogs.zonasValleAburra.map { it.ciudad }.distinct().map { CatalogItem(it, it) }, listOf(city)) { city = it }
        Buttons(enabled = city.isNotBlank(), onSkip = null) {
            onNext(GeoLocation(barrio = "", ciudad = city), city)
        }
        return
    }

    val context = LocalContext.current
    var zone by rememberSaveable { mutableStateOf(user.ubicacionBase.barrio.takeIf { answered }.orEmpty()) }
    var latitude by rememberSaveable { mutableStateOf(user.ubicacionBase.latitud.takeIf { answered }) }
    var longitude by rememberSaveable { mutableStateOf(user.ubicacionBase.longitud.takeIf { answered }) }
    var gpsMessage by remember { mutableStateOf<String?>(null) }

    fun locate() {
        gpsMessage = "Buscando tu ubicación…"
        fetchBestGpsLocation(context) { found ->
            if (found == null) {
                gpsMessage = "No pudimos leer tu ubicación. Elige la zona de la lista."
                return@fetchBestGpsLocation
            }
            val here = GeoLocation(found.latitude, found.longitude)
            val nearest = GymCatalogs.zonasValleAburra
                .map { it to MatchingEngine.haversineKm(here, GeoLocation(it.latitud, it.longitud)) }
                .minBy { it.second }
            if (nearest.second > MAX_KM_FROM_ZONE) {
                gpsMessage = "Estás fuera del Valle de Aburrá. Elige la zona de la lista."
            } else {
                zone = nearest.first.nombre
                latitude = found.latitude
                longitude = found.longitude
                gpsMessage = "Zona más cercana: ${nearest.first.nombre}. Puedes cambiarla."
            }
        }
    }

    val askLocation = rememberLocationRequest(
        chooseLabel = "Elegir de la lista",
        onGranted = { locate() },
        onDenied = { gpsMessage = "Sin permiso de ubicación. Elige la zona de la lista." }
    )

    Question(
        "¿Por dónde te buscamos?",
        subtitle = if (profile.lugar == "casa") "Los coaches solo ven tu zona: tu dirección no se muestra."
        else "Los coaches solo ven tu zona."
    )
    ZonePicker(selected = zone, onSelected = {
        zone = it.barrio
        latitude = null
        longitude = null
        gpsMessage = null
    })
    Text(
        "Si eliges de la lista, solo se guarda la zona. Si usas tu ubicación, el punto que entregue tu teléfono " +
            "(exacto o aproximado) se guarda en tu cuenta: los coaches solo ven la zona y puedes borrarlo en " +
            "Mis datos con \"Quitar mi punto exacto\".",
        style = MaterialTheme.typography.bodySmall,
        color = MiProfeTextMuted
    )
    MiProfeSecondaryButton(
        text = "Usar mi ubicación (opcional)",
        height = 48.dp,
        modifier = Modifier.fillMaxWidth(),
        onClick = askLocation
    )
    gpsMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted) }
    Buttons(enabled = zone.isNotBlank(), onSkip = null) {
        val chosen = GymCatalogs.zoneById(GymCatalogs.zoneIdOf(zone)) ?: return@Buttons
        onNext(GeoLocation(latitude ?: chosen.latitud, longitude ?: chosen.longitud, chosen.nombre, chosen.ciudad), "")
    }
}
