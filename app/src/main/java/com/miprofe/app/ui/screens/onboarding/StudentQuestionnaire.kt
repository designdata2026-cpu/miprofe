package com.miprofe.app.ui.screens.onboarding

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.navigation.PanelIcons
import com.miprofe.app.ui.screens.student.GoalCards
import com.miprofe.app.ui.screens.student.Goals
import com.miprofe.app.ui.screens.student.ModalityPaths
import com.miprofe.app.ui.screens.usualRate
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted

private const val MAX_KM_FROM_ZONE = 20.0

private val skippable = setOf(
    StudentQuestions.ANTIGUEDAD,
    StudentQuestions.LUGAR,
    StudentQuestions.PROFE,
    StudentQuestions.MOLESTIAS,
    StudentQuestions.HORARIOS
)

private val placePaths = mapOf(
    "gimnasio" to ModalityPaths.getValue(TrainingModality.PRESENCIAL),
    "casa" to ModalityPaths.getValue(TrainingModality.DOMICILIO),
    "aire_libre" to "M12 3l5 7h-3l4 6H6l4-6H7zM12 16v5",
    "virtual" to ModalityPaths.getValue(TrainingModality.VIRTUAL),
    "no_se" to "M9 9a3 3 0 1 1 4 2.8c-.8.4-1 1-1 1.7M12 17h.01"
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
    // La meta cambia el orden: va con `current`, sin esperar a que vuelva el perfil, para que no haya salto.
    var meta by rememberSaveable(profile.objetivo) { mutableStateOf(profile.objetivo) }
    val steps = if (singleStep != null) listOf(current) else StudentQuestions.steps(meta)
    val index = steps.indexOf(current).coerceAtLeast(0)
    // Lo que venga de antes sin haberlo respondido aquí no se muestra como respuesta.
    fun answered(step: String) = singleStep != null || step in saved.completados

    // ---- Lo elegido en cada pregunta: da el globo, la pose y el botón ----
    var name by rememberSaveable(user.nombre) { mutableStateOf(user.nombre) }
    var photo by rememberSaveable(user.fotoPerfilUri) { mutableStateOf(user.fotoPerfilUri) }
    // null: no ha armado el personaje aquí.
    var drawn by rememberSaveable { mutableStateOf<AvatarStyle?>(null) }
    var fixedFigure by rememberSaveable(user.figuraFija) { mutableStateOf(user.figuraFija) }
    var dressing by rememberSaveable { mutableStateOf(false) }

    val savedSince = profile.antiguedad.takeIf { answered(StudentQuestions.ANTIGUEDAD) }.orEmpty()
    var since by rememberSaveable(savedSince) { mutableStateOf(savedSince) }
    val savedPlace = profile.lugar.takeIf { answered(StudentQuestions.LUGAR) }.orEmpty()
    var place by rememberSaveable(savedPlace) { mutableStateOf(savedPlace) }
    val savedGoal = profile.objetivo.takeIf { answered(StudentQuestions.META) }.orEmpty()
    var goal by rememberSaveable(savedGoal) { mutableStateOf(savedGoal) }
    val savedNow = profile.disciplinaActual.takeIf { answered(StudentQuestions.DISCIPLINA) }.orEmpty()
    var now by rememberSaveable(savedNow) { mutableStateOf(savedNow) }
    val savedWanted = profile.disciplinaDeseada.takeIf { answered(StudentQuestions.DISCIPLINA) }.orEmpty()
    var wanted by rememberSaveable(savedWanted) { mutableStateOf(savedWanted) }

    val savedStyles = ArrayList(
        when {
            answered(StudentQuestions.PROFE) -> profile.estiloProfe
            profile.antiguedad == "nunca" -> listOf("paciencia")
            else -> emptyList()
        }
    )
    var styles by rememberSaveable(savedStyles) { mutableStateOf(savedStyles) }
    val savedBudget = profile.presupuestoMaxCop?.takeIf { answered(StudentQuestions.PROFE) }?.toString().orEmpty()
    var budget by rememberSaveable(savedBudget) { mutableStateOf(savedBudget) }
    val price = budget.toIntOrNull()?.takeIf { it > 0 }

    var accepted by rememberSaveable { mutableStateOf(health != null) }
    // "zona" = pasada; "zona!" = actual.
    var sore by rememberSaveable(health) {
        mutableStateOf(ArrayList(health?.molestias.orEmpty().map { if (it.actual) "${it.zona}!" else it.zona }))
    }
    var note by rememberSaveable(health) { mutableStateOf(health?.nota.orEmpty()) }

    val savedSlots = ArrayList(
        if (answered(StudentQuestions.HORARIOS)) profile.horariosDisponibles.map { "${it.dia}|${it.franja}" } else emptyList()
    )
    var slots by rememberSaveable(savedSlots) { mutableStateOf(savedSlots) }
    val pairs = slots.map { it.substringBefore('|') to it.substringAfter('|') }.toSet()

    val hasZone = answered(StudentQuestions.ZONA)
    var city by rememberSaveable { mutableStateOf(profile.ciudad.takeIf { hasZone }.orEmpty()) }
    var zone by rememberSaveable { mutableStateOf(user.ubicacionBase.barrio.takeIf { hasZone }.orEmpty()) }
    var latitude by rememberSaveable { mutableStateOf(user.ubicacionBase.latitud.takeIf { hasZone }) }
    var longitude by rememberSaveable { mutableStateOf(user.ubicacionBase.longitud.takeIf { hasZone }) }
    val virtual = profile.lugar == "virtual"

    // Con una sola pregunta abierta, salir con cambios avisa.
    var leaving by rememberSaveable { mutableStateOf(false) }
    fun changed() = when (current) {
        StudentQuestions.NOMBRE -> name != user.nombre || photo != user.fotoPerfilUri ||
            (drawn != null && drawn != user.avatar) || fixedFigure != user.figuraFija
        StudentQuestions.ANTIGUEDAD -> since != savedSince
        StudentQuestions.LUGAR -> place != savedPlace
        StudentQuestions.META -> goal != savedGoal
        StudentQuestions.DISCIPLINA -> now != savedNow || wanted != savedWanted
        StudentQuestions.PROFE -> styles.toSet() != savedStyles.toSet() || budget != savedBudget
        StudentQuestions.MOLESTIAS -> note != health?.nota.orEmpty() ||
            sore.toSet() != health?.molestias.orEmpty().map { if (it.actual) "${it.zona}!" else it.zona }.toSet()
        StudentQuestions.HORARIOS -> slots.toSet() != savedSlots.toSet()
        else -> city != profile.ciudad.takeIf { hasZone }.orEmpty() ||
            zone != user.ubicacionBase.barrio.takeIf { hasZone }.orEmpty() ||
            latitude != user.ubicacionBase.latitud.takeIf { hasZone }
    }
    fun leave() {
        if (changed()) leaving = true else onClose()
    }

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
            meta = newProfile.objetivo
            current = next
        }
    }

    val previous = steps.getOrNull(index - 1)
    BackHandler(enabled = singleStep != null) { leave() }

    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            photo = uri.toString()
        }
    }

    fun title(step: String) = when (step) {
        StudentQuestions.NOMBRE -> "¿Cómo te llamamos?"
        StudentQuestions.ANTIGUEDAD -> "¿Hace cuánto entrenas?"
        StudentQuestions.LUGAR -> "¿Dónde entrenas o te gustaría?"
        StudentQuestions.META -> "Tu meta principal"
        StudentQuestions.DISCIPLINA -> "Tu disciplina"
        StudentQuestions.PROFE -> "¿Qué profe buscas?"
        StudentQuestions.MOLESTIAS ->
            if (profile.antiguedad == "pausa") "¿Paraste por alguna molestia?" else "¿Algo que debamos cuidar?"
        StudentQuestions.HORARIOS -> "¿Cuándo puedes?"
        else -> if (virtual) "¿En qué ciudad estás?" else "¿Por dónde te buscamos?"
    }

    val speech = when (current) {
        StudentQuestions.NOMBRE -> if (name.isBlank()) "Dime cómo te llamas" else "Soy ${name.trim()}"
        StudentQuestions.ANTIGUEDAD -> StudentQuestions.sinceSpeech(since)
        StudentQuestions.LUGAR -> StudentQuestions.placeSpeech(profile.antiguedad, place)
        StudentQuestions.META -> Goals[goal]?.let { "Busco ${it.phrase}" } ?: "Cuéntame qué quieres lograr"
        StudentQuestions.DISCIPLINA -> when (wanted) {
            "" -> "¿Qué te gustaría practicar?"
            StudentQuestions.NO_SE -> "Quiero que me sugieran qué practicar"
            else -> "Quiero practicar ${GymCatalogs.especialidadLabel(wanted).lowercase()}"
        }
        StudentQuestions.PROFE -> StudentQuestions.coachSpeech(styles, price?.let { formatCopShort(it) })
        StudentQuestions.MOLESTIAS -> "Esto solo lo ves tú"
        StudentQuestions.HORARIOS -> if (pairs.isEmpty()) "¿Cuándo puedes entrenar?" else slotsSentence(pairs)
        else -> when {
            virtual && city.isNotBlank() -> "Estoy en $city"
            !virtual && zone.isNotBlank() -> "Búscame en $zone"
            else -> "Dime por dónde buscarte"
        }
    }

    // Sin responder espera quieto; con respuesta, posa.
    fun pose(answer: Boolean, stance: Stance) = if (answer) stance else Stance.LIBRE
    val stance = when (current) {
        StudentQuestions.NOMBRE -> if (name.isBlank()) Stance.LIBRE else Stance.SALUDA
        StudentQuestions.ANTIGUEDAD -> when (since) {
            "nunca" -> Stance.SALUDA
            "menos_6m" -> Stance.CADERA
            "6m_2a" -> Stance.MANCUERNA
            "mas_2a" -> Stance.CRUZADO
            "pausa" -> Stance.FESTEJA
            else -> Stance.LIBRE
        }
        StudentQuestions.LUGAR -> when (place) {
            "gimnasio" -> Stance.MANCUERNA
            "casa" -> Stance.CADERA
            "aire_libre" -> Stance.FESTEJA
            "virtual" -> Stance.SALUDA
            else -> Stance.LIBRE
        }
        StudentQuestions.META -> Goals[goal]?.stance ?: Stance.LIBRE
        StudentQuestions.DISCIPLINA -> pose(wanted.isNotBlank(), Stance.MANCUERNA)
        StudentQuestions.PROFE -> pose(styles.isNotEmpty() || price != null, Stance.CRUZADO)
        StudentQuestions.MOLESTIAS -> Stance.LIBRE
        StudentQuestions.HORARIOS -> pose(pairs.isNotEmpty(), Stance.SALUDA)
        else -> pose(if (virtual) city.isNotBlank() else zone.isNotBlank(), Stance.FESTEJA)
    }

    val asking = current == StudentQuestions.MOLESTIAS && !accepted
    val ready = when (current) {
        StudentQuestions.NOMBRE -> name.isNotBlank()
        StudentQuestions.ANTIGUEDAD -> since.isNotBlank()
        StudentQuestions.LUGAR -> place.isNotBlank()
        StudentQuestions.META -> goal.isNotBlank()
        StudentQuestions.DISCIPLINA -> wanted.isNotBlank()
        StudentQuestions.PROFE -> styles.isNotEmpty() || price != null
        StudentQuestions.MOLESTIAS -> asking || sore.isNotEmpty() || note.isNotBlank()
        StudentQuestions.HORARIOS -> pairs.isNotEmpty()
        else -> if (virtual) city.isNotBlank() else zone.isNotBlank()
    }

    fun next() {
        focus.clearFocus()
        val fields = fieldsOf(current)
        when (current) {
            StudentQuestions.NOMBRE -> {
                var me = user.copy(nombre = name.trim(), fotoPerfilUri = photo, figuraFija = fixedFigure)
                drawn?.let { me = me.copy(avatar = it, generoCuerpo = formatBodyStyle(it.figura, it.atletico)) }
                advance(me, profile, emptySet(), false)
            }
            StudentQuestions.ANTIGUEDAD ->
                advance(user, profile.copy(antiguedad = since, nivelExperiencia = StudentQuestions.levelFor(since)), fields, false)
            StudentQuestions.LUGAR ->
                advance(user, profile.copy(lugar = place, modalidadPreferida = StudentQuestions.modalityFor(place)), fields, false)
            StudentQuestions.META -> advance(user, profile.copy(objetivo = goal), fields, false)
            StudentQuestions.DISCIPLINA -> advance(
                user,
                profile.copy(
                    disciplinaActual = if (profile.antiguedad == "nunca") "" else now,
                    disciplinaDeseada = wanted,
                    especialidadesInteres = listOf(wanted).filter { it != StudentQuestions.NO_SE }
                ),
                fields,
                false
            )
            StudentQuestions.PROFE -> advance(user, profile.copy(estiloProfe = styles, presupuestoMaxCop = price), fields, false)
            StudentQuestions.MOLESTIAS ->
                if (asking) accepted = true
                else {
                    onSaveHealth(HealthData(sore.map { Molestia(it.removeSuffix("!"), it.endsWith("!")) }, note.trim()))
                    advance(user, profile, emptySet(), false)
                }
            StudentQuestions.HORARIOS -> advance(
                user,
                profile.copy(horariosDisponibles = slots.map { StudentSchedule(it.substringBefore('|'), it.substringAfter('|')) }),
                fields,
                false
            )
            else -> {
                val location = if (virtual) GeoLocation(barrio = "", ciudad = city) else {
                    val chosen = GymCatalogs.zoneById(GymCatalogs.zoneIdOf(zone)) ?: return
                    GeoLocation(latitude ?: chosen.latitud, longitude ?: chosen.longitud, chosen.nombre, chosen.ciudad)
                }
                val where = if (virtual) city else ""
                advance(
                    user.copy(ubicacionBase = location),
                    profile.copy(zonasPreferidas = listOf(location.barrio).filter { it.isNotBlank() }, ciudad = where),
                    fields,
                    false
                )
            }
        }
    }

    fun skip() {
        focus.clearFocus()
        // Lo saltado no deja nada elegido si se vuelve.
        when (current) {
            StudentQuestions.ANTIGUEDAD -> since = ""
            StudentQuestions.LUGAR -> place = ""
            StudentQuestions.PROFE -> { styles = savedStyles; budget = "" }
            StudentQuestions.HORARIOS -> slots = ArrayList()
        }
        if (current == StudentQuestions.MOLESTIAS) advance(user, profile, emptySet(), health == null)
        else advance(user, profile.cleared(current), fieldsOf(current), true)
    }

    val style = drawn ?: ownAvatar(user)
    LimeStatusBar()
    StepScreen(
        step = index,
        titles = steps.map(::title),
        speech = speech,
        button = when {
            asking -> "Sí, quiero contarlo"
            singleStep != null -> "Guardar"
            else -> "Seguir"
        },
        ready = ready,
        onNext = ::next,
        onBack = when {
            singleStep != null -> ::leave
            previous != null -> ({ focus.clearFocus(); current = previous })
            else -> null
        },
        closes = singleStep != null,
        fills = if (singleStep != null) emptyList() else fills(steps, current, meta),
        fillsLabel = "Pregunta ${index + 1} de ${steps.size}",
        above = { i ->
            val step = steps.getOrNull(i) ?: current
            listOfNotNull(
                StudentQuestions.tramos[StudentQuestions.tramoOf(step, meta)].takeIf { singleStep == null },
                "Opcional".takeIf { step in skippable }
            ).joinToString(" · ").ifEmpty { null }
        },
        // Suelta, "Completar después" borraría lo ya respondido: solo queda en el permiso, que no tiene respuesta.
        onLater = if (current in skippable && (singleStep == null || asking)) ::skip else null,
        evenLater = current == StudentQuestions.MOLESTIAS,
        figure = { StepFigure(style, stance, it) }
    ) { i ->
        when (steps.getOrNull(i) ?: current) {
            StudentQuestions.NOMBRE -> {
                Note("Tu nombre o apodo. Es el que ven los coaches.")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre o apodo") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                MiProfeSecondaryButton(
                    text = "Armar mi personaje",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { focus.clearFocus(); dressing = true }
                )
                TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (photo.isBlank()) "Agregar foto (opcional)" else "Foto elegida. Cambiar", color = MiProfeInk)
                }
            }

            StudentQuestions.ANTIGUEDAD -> StudentQuestions.antiguedad.forEach {
                OptionCard(it.label, null, since == it.key, Modifier.fillMaxWidth()) { since = it.key }
            }

            StudentQuestions.LUGAR -> StudentQuestions.lugares.forEach {
                val icon = remember(it.key) { PanelIcons.stroke(placePaths.getValue(it.key)) }
                OptionCard(it.label, icon, place == it.key, Modifier.fillMaxWidth()) { place = it.key }
            }

            StudentQuestions.META -> GoalCards(GymCatalogs.objetivosGimnasio, goal) { goal = it }

            StudentQuestions.DISCIPLINA -> DisciplineStep(
                trained = profile.antiguedad != "nunca",
                now = now,
                wanted = wanted,
                onNow = { now = it },
                onWanted = { wanted = it }
            )

            StudentQuestions.PROFE -> {
                Note("Elige hasta ${StudentQuestions.MAX_ESTILOS}")
                Chips(StudentQuestions.estilosFor(profile.antiguedad), styles) {
                    if (it in styles) styles = ArrayList(styles - it)
                    else if (styles.size < StudentQuestions.MAX_ESTILOS) styles = ArrayList(styles + it)
                }
                Label("Presupuesto por sesión")
                PriceStepper(
                    value = budget,
                    onChange = { budget = it.take(7) },
                    error = null,
                    attempt = 0,
                    label = "COP",
                    start = usualRate(profile.modalidadPreferida ?: TrainingModality.PRESENCIAL).toInt()
                )
            }

            StudentQuestions.MOLESTIAS -> HealthStep(
                accepted = accepted,
                sore = sore,
                note = note,
                onSore = { sore = it },
                onNote = { note = it }
            )

            StudentQuestions.HORARIOS -> {
                Note("Días y franjas")
                // El editor recuerda lo marcado: si el perfil llega después, se arma de nuevo.
                key(savedSlots) {
                    SlotsEditor(pairs) { chosen -> slots = ArrayList(chosen.map { "${it.first}|${it.second}" }) }
                }
                if (pairs.isNotEmpty()) {
                    Text(slotsSentence(pairs), style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
                }
            }

            else -> if (virtual) {
                Note("Entrenas virtual: la distancia no cuenta.")
                Chips(GymCatalogs.zonasValleAburra.map { it.ciudad }.distinct().map { CatalogItem(it, it) }, listOf(city)) { city = it }
            } else {
                ZoneStep(
                    atHome = profile.lugar == "casa",
                    zone = zone,
                    onZone = { barrio, lat, lon -> zone = barrio; latitude = lat; longitude = lon }
                )
            }
        }
    }

    if (leaving) DiscardDialog(onStay = { leaving = false }, onLeave = { leaving = false; onClose() })

    if (dressing) {
        AvatarEditorDialog(style, fixedFigure, { drawn = it }, { fixedFigure = it }, { dressing = false }) { modifier ->
            DynamicGymAvatar(
                pesoKg = user.pesoKg,
                estaturaCm = user.estaturaCm,
                edad = user.edad,
                generoCuerpo = formatBodyStyle(style.figura, style.atletico),
                avatar = style,
                figuraFija = fixedFigure,
                objetivo = profile.objetivo,
                fotoPerfilUri = "",
                modifier = modifier,
                bare = true
            )
        }
    }
}

/** Lo lleno de cada uno de los cuatro tramos. */
private fun fills(steps: List<String>, current: String, meta: String): List<Float> {
    val tramo = StudentQuestions.tramoOf(current, meta)
    return List(StudentQuestions.tramos.size) { i ->
        val inside = steps.filter { StudentQuestions.tramoOf(it, meta) == i }
        when {
            i < tramo -> 1f
            i > tramo -> 0f
            else -> (inside.indexOf(current) + 1f) / inside.size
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
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MiProfeTextMuted)

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)

@Composable
private fun Chips(options: List<CatalogItem>, selected: Collection<String>, onClick: (String) -> Unit) {
    ChipFlow(options, { it.label }, { it.key in selected }, filled = true) { onClick(it.key) }
}

@Composable
private fun DisciplineStep(
    trained: Boolean,
    now: String,
    wanted: String,
    onNow: (String) -> Unit,
    onWanted: (String) -> Unit
) {
    Label("¿Qué quieres practicar?")
    Chips(GymCatalogs.especialidadesGimnasio + CatalogItem(StudentQuestions.NO_SE, "No sé, sugiéreme"), listOf(wanted), onWanted)
    if (!trained) return
    var open by rememberSaveable { mutableStateOf(false) }
    val options = GymCatalogs.especialidadesGimnasio + CatalogItem("ninguna", "Nada por ahora")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MiProfeRaised).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
            Text("Hoy practicas (opcional)", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
            Text(
                options.firstOrNull { it.key == now }?.label ?: "Sin decir",
                style = MaterialTheme.typography.titleSmall,
                color = MiProfeInk
            )
        }
        TextButton(onClick = { open = !open }) { Text("Cambiar", color = MiProfeInk) }
    }
    if (open) Chips(options, listOf(now)) { onNow(if (now == it) "" else it) }
}

@Composable
private fun HealthStep(
    accepted: Boolean,
    sore: List<String>,
    note: String,
    onSore: (ArrayList<String>) -> Unit,
    onNote: (String) -> Unit
) {
    if (!accepted) {
        Note(
            "Cuéntanos si hay algo que cuidar. Es un dato de salud y no tienes que darlo. " +
                "Se guarda en tu cuenta y solo tú puedes verlo. Ningún entrenador lo ve en la app."
        )
        return
    }
    val zones = sore.map { it.removeSuffix("!") }
    Note("Marca dónde")
    Chips(StudentQuestions.zonasCuerpo, zones) { zone ->
        onSore(ArrayList(if (zone in zones) sore.filterNot { it.removeSuffix("!") == zone } else sore + zone))
    }
    StudentQuestions.zonasCuerpo.filter { it.key in zones }.forEach { item ->
        val now = "${item.key}!" in sore
        Label("${item.label}: ¿es actual o pasada?")
        Chips(listOf(CatalogItem("actual", "Actual"), CatalogItem("pasada", "Pasada")), listOf(if (now) "actual" else "pasada")) {
            onSore(ArrayList(sore.map { entry ->
                if (entry.removeSuffix("!") != item.key) entry else if (it == "actual") "${item.key}!" else item.key
            }))
        }
    }
    OutlinedTextField(
        value = note,
        onValueChange = { onNote(it.take(300)) },
        label = { Text("Nota (opcional)") },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        minLines = 2
    )
    if (sore.any { it.endsWith("!") }) {
        MiProfeAlertBanner(
            severity = AlertSeverity.WARNING,
            message = "Si el dolor es fuerte, reciente o un médico te dio restricciones, consúltalo antes de empezar. " +
                "MiProfe no da diagnósticos."
        )
    }
}

@Composable
private fun ZoneStep(atHome: Boolean, zone: String, onZone: (String, Double?, Double?) -> Unit) {
    val context = LocalContext.current
    var gpsMessage by remember { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }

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
                onZone(nearest.first.nombre, found.latitude, found.longitude)
                picking = false
                gpsMessage = "Zona más cercana: ${nearest.first.nombre}. Puedes cambiarla."
            }
        }
    }

    val askLocation = rememberLocationRequest(
        chooseLabel = "Elegir de la lista",
        onGranted = { locate() },
        onDenied = { gpsMessage = "Sin permiso de ubicación. Elige la zona de la lista." }
    )

    Note(
        if (atHome) "Los coaches solo ven tu zona: tu dirección no se muestra."
        else "Los coaches solo ven tu zona."
    )
    if (picking || zone.isBlank()) {
        ZonePicker(selected = zone, onSelected = {
            onZone(it.barrio, null, null)
            picking = false
            gpsMessage = null
        })
    } else {
        ChosenZone(zone, null) { picking = true }
    }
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
}
