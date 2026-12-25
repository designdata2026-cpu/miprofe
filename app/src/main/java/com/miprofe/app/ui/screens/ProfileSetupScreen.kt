package com.miprofe.app.ui.screens

import com.miprofe.app.ui.components.FieldTitle
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.miprofe.app.ui.components.slotsSentence
import com.miprofe.app.ui.components.formatCopShort
import com.miprofe.app.ui.components.UserInitialsAvatar
import com.miprofe.app.ui.components.StepScreen
import com.miprofe.app.ui.components.StepFigure
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.SlotsEditor
import com.miprofe.app.ui.components.PriceStepper
import com.miprofe.app.ui.components.LimeStatusBar
import com.miprofe.app.ui.components.ChipFlow
import com.miprofe.app.ui.components.DiagnosticEditor
import com.miprofe.app.ui.components.label
import com.miprofe.app.domain.model.DiagnosticClass
import com.miprofe.app.domain.model.CoachProfile
import com.miprofe.app.domain.matching.MatchingEngine
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.AvatarStyle
import com.miprofe.app.domain.model.SetupAnswers
import com.miprofe.app.domain.model.SetupProgress
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.User
import com.miprofe.app.ui.components.AvatarEditor
import com.miprofe.app.ui.components.BmiCard
import com.miprofe.app.ui.components.DynamicGymAvatar
import com.miprofe.app.ui.components.DiscardDialog
import com.miprofe.app.ui.components.LocationPickerField
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.MiProfeSecondaryButton
import com.miprofe.app.ui.components.MiProfeSlider
import com.miprofe.app.ui.components.ZonePicker
import com.miprofe.app.ui.components.formatBodyStyle
import com.miprofe.app.ui.components.shownAvatar
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeTextMuted
import com.miprofe.app.domain.matching.Publication
import com.miprofe.app.domain.model.CoachSearchResult
import com.miprofe.app.domain.model.VerificationStatus
import com.miprofe.app.ui.components.AvatarFigure
import com.miprofe.app.ui.components.publicAvatar
import com.miprofe.app.ui.screens.student.CoachDetails
import com.miprofe.app.ui.screens.student.CoachName
import com.miprofe.app.ui.screens.student.CoachSummary
import com.miprofe.app.ui.theme.MiProfeLime
import kotlin.math.roundToInt

private val CoachTitles = listOf(
    "¿Cómo te presentas?",
    "¿Cuáles son tus fuertes?",
    "¿Dónde das clase?",
    "¿Cuándo das clase?",
    "¿Cuánto cobras?",
    "¿Ofreces una clase diagnóstica?",
    "Así queda tu tarjeta"
)

/**
 * El alumno edita aquí foto, medidas y personaje ([bodyOnly]). El coach se registra en siete pasos:
 * cuerpo, especialidades, modalidad y zona, horario, tarifa, clase diagnóstica y vista previa de su tarjeta.
 */
@Composable
fun ProfileSetupScreen(
    user: User,
    progress: SetupProgress?,
    initialObjetivo: String,
    onProgress: (step: Int, answers: SetupAnswers) -> Unit,
    onSaveAndContinue: (SetupAnswers) -> Unit,
    // El alumno edita aquí solo foto, medidas y personaje.
    bodyOnly: Boolean = false,
    onCancel: (() -> Unit)? = null,
    /** Recién terminado el cuestionario: se puede dejar para después y la foto ya se pidió. */
    offering: Boolean = false,
    /** Los demás coaches, para decir lo que se cobra en la zona. */
    coaches: Collection<CoachProfile> = emptyList(),
    /** El perfil guardado del coach: la vista previa lo completa con lo respondido. */
    profile: CoachProfile? = null,
    /** Abierta desde el panel: arranca en la vista previa con lo ya guardado. */
    publishing: Boolean = false,
    saving: Boolean = false,
    onFinish: (SetupAnswers, CoachProfile, publish: Boolean) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    // Si se cerró a medias, se retoma lo guardado; al editar un perfil ya completo, lo actual.
    val saved = progress?.takeIf { !user.perfilCompletado }
    val answers = saved?.respuestas ?: profile?.takeIf { publishing }?.let { Publication.answers(user, it) }
    var fotoUri by rememberSaveable(user.id) { mutableStateOf(answers?.fotoPerfilUri ?: user.fotoPerfilUri) }
    var pesoKg by rememberSaveable(user.id) { mutableStateOf(if (answers != null) answers.pesoKg else user.pesoKg) }
    var estaturaCm by rememberSaveable(user.id) { mutableStateOf(if (answers != null) answers.estaturaCm else user.estaturaCm) }
    var generoCuerpo by rememberSaveable(user.id) { mutableStateOf(answers?.generoCuerpo ?: user.generoCuerpo) }
    var avatar by rememberSaveable(user.id) { mutableStateOf(if (answers != null) answers.avatar else user.avatar) }
    var figuraFija by rememberSaveable(user.id) { mutableStateOf(answers?.figuraFija ?: user.figuraFija) }
    var ubicacion by rememberSaveable(user.id) { mutableStateOf(answers?.ubicacion ?: user.ubicacionBase) }
    var objetivo by rememberSaveable(user.id) { mutableStateOf(answers?.objetivo ?: initialObjetivo) }
    // El registro del coach arranca de lo que respondió: nada viene puesto.
    var especialidades by rememberSaveable(user.id) { mutableStateOf(answers?.especialidades.orEmpty().toSet()) }
    var fuertes by rememberSaveable(user.id) { mutableStateOf(answers?.fuertes.orEmpty().toSet()) }
    var frase by rememberSaveable(user.id) { mutableStateOf(answers?.frase.orEmpty()) }
    var modalidades by rememberSaveable(user.id) { mutableStateOf(answers?.modalidades.orEmpty().toSet()) }
    var zonas by rememberSaveable(user.id) { mutableStateOf(answers?.zonasCobertura.orEmpty().toSet()) }
    var moneyText by rememberSaveable(user.id) { mutableStateOf(answers?.presupuestoCop?.takeIf { it > 0 }?.toString().orEmpty()) }
    var virtualText by rememberSaveable(user.id) { mutableStateOf(answers?.virtualCop?.toString().orEmpty()) }
    var packText by rememberSaveable(user.id) { mutableStateOf(answers?.paqueteCop?.toString().orEmpty()) }
    var extraPrices by rememberSaveable(user.id) { mutableStateOf(answers?.virtualCop != null || answers?.paqueteCop != null) }
    var horarios by rememberSaveable(user.id) { mutableStateOf(answers?.horarios.orEmpty()) }
    val offered = answers?.ofertaInicial
    var diagPaid by rememberSaveable(user.id) { mutableStateOf(offered?.let { it.precioCop > 0 }) }
    var diagMinutes by rememberSaveable(user.id) { mutableStateOf(offered?.duracionMin) }
    var diagPrice by rememberSaveable(user.id) { mutableStateOf(offered?.precioCop?.takeIf { it > 0 }?.toString().orEmpty()) }
    var step by rememberSaveable {
        mutableIntStateOf(if (publishing) CoachTitles.lastIndex else saved?.paso?.coerceIn(0, CoachTitles.lastIndex) ?: 0)
    }
    val focusManager = LocalFocusManager.current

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

    fun currentAnswers() = SetupAnswers(
        fotoPerfilUri = fotoUri,
        pesoKg = pesoKg,
        estaturaCm = estaturaCm,
        generoCuerpo = generoCuerpo,
        avatar = avatar,
        figuraFija = figuraFija,
        ubicacion = ubicacion,
        objetivo = objetivo,
        especialidades = especialidades.toList(),
        presupuestoCop = moneyText.toIntOrNull() ?: 0,
        horarios = horarios,
        frase = frase,
        fuertes = fuertes.filter { it in especialidades },
        modalidades = TrainingModality.entries.filter { it in modalidades },
        zonasCobertura = zonas.toList(),
        virtualCop = virtualText.toIntOrNull()?.takeIf { it > 0 },
        paqueteCop = packText.toIntOrNull()?.takeIf { it > 0 },
        ofertaInicial = DiagnosticClass.of(diagPaid, diagMinutes, diagPrice)
    )

    fun goTo(next: Int) {
        step = next
        if (!user.perfilCompletado) onProgress(next, currentAnswers())
    }

    // Al editar un perfil ya completo, salir con cambios avisa. Lo original también sobrevive al giro.
    val before = rememberSaveable(user.id) { currentAnswers() }
    var asking by rememberSaveable { mutableStateOf(false) }
    val cancel = { if (currentAnswers() != before) asking = true else onCancel?.invoke() ?: Unit }
    if (asking) DiscardDialog(onStay = { asking = false }, onLeave = { asking = false; onCancel?.invoke() })

    val shown = shownAvatar(avatar, generoCuerpo, user.id)
    val body: @Composable (Boolean) -> Unit = { withPhoto ->
        BodyStep(
            withPhoto = withPhoto,
            nombre = user.nombre,
            pesoKg = pesoKg,
            estaturaCm = estaturaCm,
            edad = user.edad,
            anioNacimiento = user.anioNacimiento,
            userId = user.id,
            generoCuerpo = generoCuerpo,
            avatar = avatar,
            figuraFija = figuraFija,
            objetivo = objetivo,
            fotoUri = fotoUri,
            onPesoChange = { pesoKg = it },
            onEstaturaChange = { estaturaCm = it },
            onStyleChange = {
                avatar = it
                // Copia para versiones de la app que solo leen genero_cuerpo.
                generoCuerpo = formatBodyStyle(it.figura, it.atletico)
            },
            onFiguraFijaChange = { figuraFija = it },
            onPickPhoto = {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    /** El personaje que responde a los controles. */
    val live: @Composable (Modifier) -> Unit = { modifier ->
        DynamicGymAvatar(
            pesoKg = pesoKg,
            estaturaCm = estaturaCm,
            edad = user.edad,
            generoCuerpo = generoCuerpo,
            avatar = shown,
            figuraFija = figuraFija,
            objetivo = objetivo,
            fotoPerfilUri = "",
            modifier = modifier,
            bare = true
        )
    }

    if (bodyOnly) {
        BackHandler(enabled = onCancel != null) { cancel() }
        LimeStatusBar()
        StepScreen(
            step = 0,
            titles = listOf("Tu peso y estatura"),
            speech = if (figuraFija) "Así me veo" else "Muévelos y mira cómo cambio",
            button = "Guardar",
            ready = true,
            onNext = {
                focusManager.clearFocus()
                onSaveAndContinue(currentAnswers())
            },
            onBack = cancel.takeUnless { offering || onCancel == null },
            closes = true,
            fills = emptyList(),
            onLater = cancel.takeIf { offering },
            evenLater = true,
            figure = live
        ) { body(!offering) }
        return
    }

    val modes = TrainingModality.entries.filter { it in modalidades }
    val virtualOnly = modes == listOf(TrainingModality.VIRTUAL)
    val zone = if (virtualOnly) "" else ubicacion.barrio
    val price = moneyText.toIntOrNull() ?: 0
    fun labels(keys: Set<String>) = GymCatalogs.especialidadesGimnasio.filter { it.key in keys }.map { it.label }
    val specialties = labels(especialidades)
    val strong = labels(fuertes.intersect(especialidades))
    val places = modes.map {
        when (it) {
            TrainingModality.PRESENCIAL -> "en el gimnasio"
            TrainingModality.DOMICILIO -> "a domicilio"
            TrainingModality.VIRTUAL -> "por videollamada"
        }
    }
    val place = if (places.size < 2) places.joinToString() else places.dropLast(1).joinToString() + " y " + places.last()
    val where = "Doy clase $place" + if (zone.isBlank()) "" else " en $zone"
    val hours = if (horarios.isEmpty()) "Horario por definir" else slotsSentence(horarios)
    val speech = when (step) {
        0 -> frase.trim().ifEmpty { "Así me van a conocer los alumnos" }
        1 -> if (specialties.isEmpty()) "Escoge tus especialidades" else "Mi fuerte: ${strong.ifEmpty { specialties }.joinToString().lowercase()}"
        2 -> if (modes.isEmpty()) "¿Dónde doy clase?" else where
        3 -> if (horarios.isEmpty()) "¿Cuándo das clase?" else hours
        4 -> if (price > 0) "Cobro ${formatCopShort(price)} por sesión" else "¿Cuánto cobro?"
        5 -> DiagnosticClass.of(diagPaid, diagMinutes, diagPrice)?.label ?: "¿Una clase para conocernos?"
        else -> "Así te ve un alumno"
    }
    val specialtiesReady = especialidades.isNotEmpty()
    val zoneReady = modes.isNotEmpty() && (virtualOnly || zone.isNotBlank())

    val verified = user.estadoVerificacion == VerificationStatus.VERIFICADO
    val stored = profile ?: CoachProfile(userId = user.id, modalidades = emptyList())
    val previewUser = Publication.user(user, currentAnswers())
    // Publicar sin tocar nada no reescribe lo guardado.
    val draft = if (publishing && currentAnswers() == before) stored else Publication.coach(stored, currentAnswers())
    val missing = Publication.missing(draft, previewUser.ubicacionBase.barrio, verified)
    fun finish(publish: Boolean) {
        focusManager.clearFocus()
        if (!saving) onFinish(currentAnswers(), draft, publish)
    }
    val last = step == CoachTitles.lastIndex

    LimeStatusBar()
    StepScreen(
        step = step,
        titles = CoachTitles,
        speech = speech,
        button = when {
            !last -> "Seguir"
            saving -> "Guardando…"
            else -> "Publicar"
        },
        ready = when (step) {
            1 -> specialtiesReady
            2 -> zoneReady
            3 -> horarios.isNotEmpty()
            4 -> price > 0
            5 -> DiagnosticClass.of(diagPaid, diagMinutes, diagPrice) != null
            6 -> missing.isEmpty() && !saving
            else -> true
        },
        onNext = {
            focusManager.clearFocus()
            if (!last) goTo(step + 1) else finish(publish = true)
        },
        onBack = when {
            publishing && (last || step == 0) -> cancel
            step > 0 -> ({ goTo(step - 1) })
            else -> null
        },
        onLater = when {
            last -> ({ finish(publish = false) })
            step == 3 -> ({ focusManager.clearFocus(); horarios = emptySet(); goTo(4) })
            step == 5 -> ({ focusManager.clearFocus(); diagPaid = null; diagMinutes = null; diagPrice = ""; goTo(6) })
            else -> null
        },
        laterLabel = if (last) "Guardar sin publicar" else "Ahora no",
        figure = { modifier ->
            if (step == 0) {
                live(modifier)
            } else {
                val stance = when (step) {
                    1 -> Stance.MANCUERNA
                    2 -> Stance.CADERA
                    3 -> Stance.SALUDA
                    4 -> Stance.CRUZADO
                    5 -> Stance.SALUDA
                    else -> Stance.FESTEJA
                }
                StepFigure(shown, stance, modifier)
            }
        }
    ) { current ->
        when (current) {
            0 -> {
                if (fotoUri.isNotBlank()) UserInitialsAvatar(nombre = user.nombre, fotoUri = fotoUri, size = 72.dp)
                MiProfeSecondaryButton(
                    text = if (fotoUri.isBlank()) "Subir foto" else "Cambiar foto",
                    icon = Icons.Default.AddAPhoto,
                    selected = fotoUri.isNotBlank(),
                    height = 42.dp,
                    onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                )
                PhraseField(frase) { frase = it }
                AvatarEditor(shown, figuraFija, {
                    avatar = it
                    generoCuerpo = formatBodyStyle(it.figura, it.atletico)
                }, { figuraFija = it }) { modifier -> live(modifier) }
            }
            1 -> {
                ChipFlow(GymCatalogs.especialidadesGimnasio, { it.label }, { it.key in especialidades }) {
                    especialidades = if (it.key in especialidades) especialidades - it.key else especialidades + it.key
                    fuertes = fuertes.intersect(especialidades)
                }
                if (especialidades.size > 1) {
                    FieldTitle("¿En cuáles eres más fuerte?")
                    Text("Opcional, hasta 3.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                    ChipFlow(GymCatalogs.especialidadesGimnasio.filter { it.key in especialidades }, { it.label }, { it.key in fuertes }) {
                        fuertes = if (it.key in fuertes) fuertes - it.key else if (fuertes.size < 3) fuertes + it.key else fuertes
                    }
                }
            }
            2 -> {
                Text("Puedes elegir varias.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                ChipFlow(TrainingModality.entries, { it.label }, { it in modalidades }) {
                    modalidades = if (it in modalidades) modalidades - it else modalidades + it
                }
                if (modes.isNotEmpty() && !virtualOnly) {
                    FieldTitle("Tu zona base")
                    ZonePicker(selected = ubicacion.barrio, onSelected = { ubicacion = it })
                    LocationPickerField(
                        location = ubicacion,
                        avatar = shown,
                        label = "Punto donde vives o entrenas",
                        // El mapa solo afina el punto; la zona pública sale de la lista.
                        onLocationSelected = { ubicacion = ubicacion.copy(latitud = it.latitud, longitud = it.longitud) }
                    )
                }
                if (TrainingModality.DOMICILIO in modalidades) {
                    FieldTitle("¿A qué zonas vas a domicilio?")
                    ChipFlow(GymCatalogs.zonasValleAburra, { it.nombre }, { it.nombre in zonas || it.nombre == ubicacion.barrio }) {
                        zonas = if (it.nombre in zonas) zonas - it.nombre else zonas + it.nombre
                    }
                    Text(
                        "Los domicilios se abren cuando verifiquemos tu perfil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                }
            }
            3 -> {
                Text("Es opcional.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                SlotsEditor(horarios) { horarios = it }
            }
            4 -> {
                val rateMode = modes.firstOrNull() ?: TrainingModality.PRESENCIAL
                PriceStepper(
                    value = moneyText,
                    onChange = { moneyText = it },
                    error = null,
                    attempt = 0,
                    label = "Tarifa por sesión ${rateKind(rateMode)} (COP)",
                    start = usualRate(rateMode)
                )
                val rates = remember(coaches, zone, rateMode) { MatchingEngine.zoneRates(coaches, zone, rateMode) }
                rates?.let { (low, high) ->
                    Text(
                        "Otros profes de tu zona cobran entre ${formatCopShort(low)} y ${formatCopShort(high)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                }
                // Quien solo da virtual ya puso ese precio arriba.
                val alsoVirtual = !virtualOnly && TrainingModality.VIRTUAL in modalidades
                if (!extraPrices) {
                    TextButton(onClick = { extraPrices = true }) {
                        Text(if (alsoVirtual) "Agregar precio virtual o paquete mensual" else "Agregar paquete mensual", color = MiProfeInk)
                    }
                } else {
                    if (alsoVirtual) PriceField("Sesión virtual (opcional)", virtualText) { virtualText = it }
                    PriceField("Paquete mensual (opcional)", packText) { packText = it }
                }
            }
            5 -> {
                Text("Es opcional.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                DiagnosticEditor(diagPaid, { diagPaid = it }, diagMinutes, { diagMinutes = it }, diagPrice) { diagPrice = it }
            }
            else -> {
                if (missing.isNotEmpty()) {
                    Column {
                        FieldTitle("Para publicar falta")
                        missing.forEach {
                            TextButton(onClick = { goTo(it.step) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text("${it.text} ›", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                StudentCard(previewUser, draft, verified)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FieldTitle("Lo que se ve")
                    Text(
                        "Nombre, personaje, frase, especialidades, zona, modalidades, tarifa y horario.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FieldTitle("Lo que no")
                    Text(
                        "Tu teléfono y tu correo se ven solo cuando los dos aceptan. Tu punto exacto en el mapa solo lo ves tú.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                }
            }
        }
    }
}

/** La tarjeta de Explorar, sin motivo de coincidencia ni botones. */
@Composable
private fun StudentCard(user: User, coach: CoachProfile, verified: Boolean) {
    // Sin verificar, el alumno no ve el domicilio.
    val seen = if (verified) coach
    else coach.copy(modalidades = (coach.modalidades - TrainingModality.DOMICILIO).ifEmpty { coach.modalidades })
    val rate = MatchingEngine.effectiveRateCop(seen, seen.modalidades.firstOrNull() ?: TrainingModality.PRESENCIAL)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MiProfeBorder)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().background(MiProfeLime).padding(top = 8.dp)) {
                AvatarFigure(publicAvatar(user), Stance.CADERA, Modifier.fillMaxWidth().height(170.dp))
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CoachName(user, MaterialTheme.typography.titleLarge, seen.frase)
                CoachSummary(CoachSearchResult(user, seen, 0.0, true, false, rate), match = null, showDistance = false)
                CoachDetails(seen)
            }
        }
    }
}

@Composable
private fun BodyStep(
    withPhoto: Boolean,
    nombre: String,
    pesoKg: Float?,
    estaturaCm: Int?,
    edad: Int?,
    anioNacimiento: Int?,
    userId: String,
    generoCuerpo: String,
    avatar: AvatarStyle?,
    figuraFija: Boolean,
    objetivo: String,
    fotoUri: String,
    onPesoChange: (Float) -> Unit,
    onEstaturaChange: (Int) -> Unit,
    onStyleChange: (AvatarStyle) -> Unit,
    onFiguraFijaChange: (Boolean) -> Unit,
    onPickPhoto: () -> Unit
) {
    val shown = shownAvatar(avatar, generoCuerpo, userId)
    if (withPhoto && fotoUri.isNotBlank()) {
        UserInitialsAvatar(nombre = nombre, fotoUri = fotoUri, size = 72.dp)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MiProfeCard,
            border = BorderStroke(1.dp, MiProfeBorder)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (withPhoto) {
                    MiProfeSecondaryButton(
                        text = if (fotoUri.isBlank()) "Subir foto" else "Cambiar foto",
                        icon = Icons.Default.AddAPhoto,
                        selected = fotoUri.isNotBlank(),
                        height = 42.dp,
                        onClick = onPickPhoto,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))
                }


                AvatarSliderRow(
                    label = "Peso",
                    unit = "kg",
                    value = pesoKg,
                    start = 70f,
                    // Kilos enteros: es lo que se ve en el campo y con lo que se calcula el IMC.
                    onValueChange = { onPesoChange(it.roundToInt().toFloat()) },
                    valueRange = 42f..135f
                )
                AvatarSliderRow(
                    label = "Estatura",
                    unit = "cm",
                    value = estaturaCm?.toFloat(),
                    start = 170f,
                    onValueChange = { onEstaturaChange(it.toInt()) },
                    valueRange = 145f..205f
                )
                Text(
                    text = "Con tu peso y estatura armamos tu personaje y te explicamos tu IMC. Es opcional y solo lo ves tú. " +
                        "Si los pones, das permiso para guardarlos y los puedes quitar en Mis datos.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MiProfeTextMuted
                )
            }
        }

    BmiCard(pesoKg, estaturaCm, anioNacimiento, objetivo)

    AvatarEditor(shown, figuraFija, onStyleChange, onFiguraFijaChange) { modifier ->
        DynamicGymAvatar(
            pesoKg = pesoKg,
            estaturaCm = estaturaCm,
            edad = edad,
            generoCuerpo = generoCuerpo,
            avatar = shown,
            figuraFija = figuraFija,
            objetivo = objetivo,
            fotoPerfilUri = "",
            modifier = modifier,
            bare = true
        )
    }
}

/** Slider delgado con valor escribible: tocar toda la cápsula enfoca el campo y arrastrar sincroniza el texto. */
@Composable
internal fun AvatarSliderRow(
    label: String,
    unit: String,
    value: Float?,
    /** Dónde queda el control mientras no hay dato; no se guarda. */
    start: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val shown = value?.toInt()?.toString() ?: "—"
    var text by remember { mutableStateOf(shown) }
    LaunchedEffect(value, focused) { if (!focused) text = shown }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MiProfeInk
            )
            Surface(
                color = MiProfeRaised,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (focused) MiProfeInk else MiProfeBorder),
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { focusRequester.requestFocus() }
                    .semantics { contentDescription = "$label en $unit" }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(3)
                            text = digits
                            digits.toIntOrNull()
                                ?.takeIf { it.toFloat() in valueRange }
                                ?.let { onValueChange(it.toFloat()) }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MiProfeMono,
                            fontWeight = FontWeight.Medium,
                            color = MiProfeInk,
                            textAlign = TextAlign.End
                        ),
                        cursorBrush = SolidColor(MiProfeInk),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .widthIn(min = 34.dp, max = 44.dp)
                            .focusRequester(focusRequester)
                            .onFocusChanged { focused = it.isFocused }
                    )
                    Text(
                        text = " $unit",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MiProfeMono),
                        color = MiProfeTextMuted,
                        maxLines = 1
                    )
                }
            }
        }
        MiProfeSlider(
            value = value ?: start,
            onValueChange = {
                if (focused) focusManager.clearFocus()
                onValueChange(it)
            },
            valueRange = valueRange,
            modifier = Modifier.height(28.dp)
        )
    }
}

internal fun usualRate(modality: TrainingModality) = if (modality == TrainingModality.VIRTUAL) 40_000 else 60_000

/** La presentación del coach, con lo que lleva escrito. */
@Composable
internal fun PhraseField(value: String, onChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.replace("\n", " ").take(90)) },
        label = { Text("Tu frase (opcional)") },
        supportingText = { Text("${value.length}/90", Modifier.fillMaxWidth(), textAlign = TextAlign.End) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PriceField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(8)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
}

private fun rateKind(modality: TrainingModality) = when (modality) {
    TrainingModality.PRESENCIAL -> "presencial"
    TrainingModality.DOMICILIO -> "a domicilio"
    TrainingModality.VIRTUAL -> "virtual"
}
