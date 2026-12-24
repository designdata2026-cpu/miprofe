package com.miprofe.app.ui.screens

import com.miprofe.app.domain.model.CoachRates
import com.miprofe.app.ui.components.slotsSentence
import com.miprofe.app.ui.components.formatCopShort
import com.miprofe.app.ui.components.UserInitialsAvatar
import com.miprofe.app.ui.components.StepScreen
import com.miprofe.app.ui.components.StepFigure
import com.miprofe.app.ui.components.Stance
import com.miprofe.app.ui.components.SlotsEditor
import com.miprofe.app.ui.components.PriceStepper
import com.miprofe.app.ui.components.LimeStatusBar
import com.miprofe.app.ui.components.HeadCircle
import com.miprofe.app.ui.components.ChipFlow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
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
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlin.math.roundToInt

private val CoachTitles = listOf(
    "¿Cómo te presentas?",
    "¿Cuáles son tus fuertes?",
    "¿Dónde das clase?",
    "¿Cuándo das clase?",
    "¿Cuánto cobras?",
    "Así queda tu tarjeta"
)

/**
 * El alumno edita aquí foto, medidas y personaje ([bodyOnly]). El coach se registra en seis pasos:
 * cuerpo, especialidades, modalidad y zona, horario, tarifa y vista previa de su tarjeta.
 */
@Composable
fun ProfileSetupScreen(
    user: User,
    progress: SetupProgress?,
    initialObjetivo: String,
    initialEspecialidades: List<String>,
    initialModalidad: TrainingModality,
    initialPresupuestoOTarifa: Int,
    initialHorarios: Set<Pair<String, String>>,
    onProgress: (step: Int, answers: SetupAnswers) -> Unit,
    onSaveAndContinue: (SetupAnswers) -> Unit,
    // El alumno edita aquí solo foto, medidas y personaje.
    bodyOnly: Boolean = false,
    onCancel: (() -> Unit)? = null,
    cancelLabel: String = "Cancelar",
    /** Los demás coaches, para decir lo que se cobra en la zona. */
    coaches: Collection<CoachProfile> = emptyList()
) {
    val context = LocalContext.current
    // Si se cerró a medias, se retoma lo guardado; al editar un perfil ya completo, lo actual.
    val saved = progress?.takeIf { !user.perfilCompletado }
    val answers = saved?.respuestas
    var fotoUri by rememberSaveable(user.id) { mutableStateOf(answers?.fotoPerfilUri ?: user.fotoPerfilUri) }
    var pesoKg by rememberSaveable(user.id) { mutableStateOf(if (answers != null) answers.pesoKg else user.pesoKg) }
    var estaturaCm by rememberSaveable(user.id) { mutableStateOf(if (answers != null) answers.estaturaCm else user.estaturaCm) }
    var generoCuerpo by rememberSaveable(user.id) { mutableStateOf(answers?.generoCuerpo ?: user.generoCuerpo) }
    var avatar by rememberSaveable(user.id) { mutableStateOf(if (answers != null) answers.avatar else user.avatar) }
    var figuraFija by rememberSaveable(user.id) { mutableStateOf(answers?.figuraFija ?: user.figuraFija) }
    var ubicacion by rememberSaveable(user.id) { mutableStateOf(answers?.ubicacion ?: user.ubicacionBase) }
    var objetivo by rememberSaveable(user.id) { mutableStateOf(answers?.objetivo ?: initialObjetivo) }
    var especialidades by rememberSaveable(user.id) {
        mutableStateOf((answers?.especialidades ?: initialEspecialidades).toSet().ifEmpty { setOf("hipertrofia") })
    }
    var modalidad by rememberSaveable(user.id) { mutableStateOf(answers?.modalidad ?: initialModalidad) }
    var moneyText by rememberSaveable(user.id) { mutableStateOf((answers?.presupuestoCop ?: initialPresupuestoOTarifa).toString()) }
    var horarios by rememberSaveable(user.id) {
        mutableStateOf(
            answers?.horarios ?: initialHorarios.ifEmpty { setOf("LUN" to "17:00-21:00", "MIE" to "17:00-21:00") }
        )
    }
    var step by rememberSaveable { mutableIntStateOf(saved?.paso?.coerceIn(0, CoachTitles.lastIndex) ?: 0) }
    val scroll = rememberScrollState()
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
        especialidades = especialidades.toList().ifEmpty { listOf("hipertrofia") },
        modalidad = modalidad,
        presupuestoCop = moneyText.toIntOrNull() ?: initialPresupuestoOTarifa,
        horarios = horarios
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
    val body: @Composable (Boolean) -> Unit = { stage ->
        BodyStep(
            stage = stage,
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

    if (bodyOnly) {
        BackHandler(enabled = onCancel != null) { cancel() }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MiProfeSurface)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Tu perfil",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MiProfeInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Cuerpo: mueve los controles y mira cómo cambia tu personaje",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
            body(true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onCancel != null) {
                    MiProfeSecondaryButton(text = cancelLabel, onClick = cancel, height = 50.dp, modifier = Modifier.weight(1f))
                }
                MiProfePrimaryButton(
                    text = "Guardar",
                    icon = Icons.Default.Check,
                    height = 50.dp,
                    modifier = Modifier.weight(1.4f),
                    onClick = {
                        focusManager.clearFocus()
                        onSaveAndContinue(currentAnswers())
                    }
                )
            }
        }
        return
    }

    val zone = ubicacion.barrio
    val price = moneyText.toIntOrNull() ?: 0
    val specialties = GymCatalogs.especialidadesGimnasio.filter { it.key in especialidades }.map { it.label }
    val place = when (modalidad) {
        TrainingModality.PRESENCIAL -> "en el gimnasio"
        TrainingModality.DOMICILIO -> "a domicilio"
        TrainingModality.VIRTUAL -> "por videollamada"
    }
    val speech = when (step) {
        0 -> "Así me van a conocer los alumnos"
        1 -> if (specialties.isEmpty()) "Escoge tus especialidades" else "Mi fuerte: ${specialties.joinToString().lowercase()}"
        2 -> "Doy clase $place" + if (zone.isBlank()) "" else " en $zone"
        3 -> if (horarios.isEmpty()) "¿Cuándo das clase?" else slotsSentence(horarios)
        4 -> if (price > 0) "Cobro ${formatCopShort(price)} por sesión" else "¿Cuánto cobro?"
        else -> "Así te ve un alumno"
    }
    val specialtiesReady = especialidades.isNotEmpty()
    val zoneReady = zone.isNotBlank()
    val hoursReady = horarios.isNotEmpty()

    LimeStatusBar()
    StepScreen(
        step = step,
        titles = CoachTitles,
        speech = speech,
        button = if (step == CoachTitles.lastIndex) "Guardar y entrar" else "Seguir",
        ready = when (step) {
            1 -> specialtiesReady
            2 -> zoneReady
            3 -> hoursReady
            4 -> price > 0
            5 -> specialtiesReady && zoneReady && hoursReady && price > 0
            else -> true
        },
        onNext = {
            focusManager.clearFocus()
            if (step < CoachTitles.lastIndex) goTo(step + 1) else onSaveAndContinue(currentAnswers())
        },
        onBack = if (step > 0) ({ goTo(step - 1) }) else null,
        figure = { modifier ->
            if (step == 0) {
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
            } else {
                val stance = when (step) {
                    1 -> Stance.MANCUERNA
                    2 -> Stance.CADERA
                    3 -> Stance.SALUDA
                    4 -> Stance.CRUZADO
                    else -> Stance.FESTEJA
                }
                StepFigure(shown, stance, modifier)
            }
        }
    ) { current ->
        when (current) {
            0 -> body(false)
            1 -> ChipFlow(GymCatalogs.especialidadesGimnasio, { it.label }, { it.key in especialidades }) {
                especialidades = if (it.key in especialidades) especialidades - it.key else especialidades + it.key
            }
            2 -> {
                ChipFlow(TrainingModality.entries, { it.label }, { it == modalidad }) {
                    // Quien no ha tocado el precio ve el usual de la modalidad que escoge.
                    if (moneyText == usualRate(modalidad)) moneyText = usualRate(it)
                    modalidad = it
                }
                ZonePicker(selected = zone, onSelected = { ubicacion = it })
                LocationPickerField(
                    location = ubicacion,
                    avatar = shown,
                    label = "Punto donde vives o entrenas",
                    // El mapa solo afina el punto; la zona pública sale de la lista.
                    onLocationSelected = { ubicacion = ubicacion.copy(latitud = it.latitud, longitud = it.longitud) }
                )
            }
            3 -> SlotsEditor(horarios) { horarios = it }
            4 -> {
                PriceStepper(
                    value = moneyText,
                    onChange = { moneyText = it },
                    error = null,
                    attempt = 0,
                    label = "Tarifa por sesión ${rateKind(modalidad)} (COP)"
                )
                val rates = remember(coaches, zone, modalidad) { MatchingEngine.zoneRates(coaches, zone, modalidad) }
                rates?.let { (low, high) ->
                    Text(
                        "Otros profes de tu zona cobran entre ${formatCopShort(low)} y ${formatCopShort(high)}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiProfeTextMuted
                    )
                }
            }
            else -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MiProfeCard,
                    border = BorderStroke(1.dp, MiProfeBorder)
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HeadCircle(shown, 64.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(user.nombre, style = MaterialTheme.typography.titleMedium, color = MiProfeInk)
                            listOf(
                                specialties.joinToString(),
                                "${formatCopShort(price)} por sesión",
                                "Doy clase $place en $zone",
                                slotsSentence(horarios)
                            ).forEach {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                            }
                        }
                    }
                }
                Text(
                    "Tu celular y tu correo solo se ven cuando los dos aceptan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
        }
    }
}

@Composable
private fun BodyStep(
    /** false: el personaje ya está arriba, en el campo lima. */
    stage: Boolean,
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
    if (stage) {
        DynamicGymAvatar(
            pesoKg = pesoKg,
            estaturaCm = estaturaCm,
            edad = edad,
            generoCuerpo = generoCuerpo,
            avatar = shown,
            figuraFija = figuraFija,
            objetivo = objetivo,
            fotoPerfilUri = fotoUri,
            stageHeight = 340.dp,
            modifier = Modifier.fillMaxWidth()
        )
    } else if (fotoUri.isNotBlank()) {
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
                MiProfeSecondaryButton(
                    text = if (fotoUri.isBlank()) "Subir foto" else "Cambiar foto",
                    icon = Icons.Default.AddAPhoto,
                    selected = fotoUri.isNotBlank(),
                    height = 42.dp,
                    onClick = onPickPhoto,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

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

internal fun usualRate(modality: TrainingModality) = CoachRates().let {
    (if (modality == TrainingModality.VIRTUAL) it.asesoriaVirtualCop else it.sesionPresencialCop).toString()
}

private fun rateKind(modality: TrainingModality) = when (modality) {
    TrainingModality.PRESENCIAL -> "presencial"
    TrainingModality.DOMICILIO -> "a domicilio"
    TrainingModality.VIRTUAL -> "virtual"
}
