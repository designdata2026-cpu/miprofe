package com.miprofe.app.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.SetupAnswers
import com.miprofe.app.domain.model.SetupProgress
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.User
import com.miprofe.app.domain.model.UserRole
import com.miprofe.app.ui.components.AlertSeverity
import com.miprofe.app.ui.components.BmiCard
import com.miprofe.app.ui.components.DynamicGymAvatar
import com.miprofe.app.ui.components.EmilEaseOut
import com.miprofe.app.ui.components.LocationPickerField
import com.miprofe.app.ui.components.MiProfeAlertBanner
import com.miprofe.app.ui.components.MiProfePrimaryButton
import com.miprofe.app.ui.components.MiProfeSecondaryButton
import com.miprofe.app.ui.components.MiProfeSlider
import com.miprofe.app.ui.components.ScheduleMatrixPicker
import com.miprofe.app.ui.components.SectionCard
import com.miprofe.app.ui.components.ZonePicker
import com.miprofe.app.ui.components.formatBodyStyle
import com.miprofe.app.ui.components.parseBodyStyle
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeMono
import com.miprofe.app.ui.theme.MiProfeRaised
import com.miprofe.app.ui.theme.MiProfeSurface
import com.miprofe.app.ui.theme.MiProfeTextMuted
import kotlin.math.roundToInt

private const val LAST_STEP = 2

private val stepHints = listOf(
    "Cuerpo: mueve los controles y mira cómo cambia tu personaje",
    "Entrenamiento: qué buscas y cuánto puedes invertir",
    "Horarios y zona: cuándo y dónde entrenas"
)

/**
 * Perfil inicial en tres pasos: cuerpo (foto, medidas, avatar), entrenamiento
 * (objetivo, especialidades, modalidad, tarifa) y horarios con ubicación.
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
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    // Si se cerró a medias, se retoma lo guardado; al editar un perfil ya completo, lo actual.
    val saved = progress?.takeIf { !user.perfilCompletado }
    val answers = saved?.respuestas
    var fotoUri by remember(user.id) { mutableStateOf(answers?.fotoPerfilUri ?: user.fotoPerfilUri) }
    var pesoKg by remember(user.id) { mutableStateOf(if (answers != null) answers.pesoKg else user.pesoKg) }
    var estaturaCm by remember(user.id) { mutableStateOf(if (answers != null) answers.estaturaCm else user.estaturaCm) }
    var generoCuerpo by remember(user.id) { mutableStateOf(answers?.generoCuerpo ?: user.generoCuerpo) }
    var ubicacion by remember(user.id) { mutableStateOf(answers?.ubicacion ?: user.ubicacionBase) }
    var objetivo by remember(user.id) { mutableStateOf(answers?.objetivo ?: initialObjetivo) }
    var especialidades by remember(user.id) {
        mutableStateOf((answers?.especialidades ?: initialEspecialidades).toSet().ifEmpty { setOf("hipertrofia") })
    }
    var modalidad by remember(user.id) { mutableStateOf(answers?.modalidad ?: initialModalidad) }
    var moneyText by remember(user.id) { mutableStateOf((answers?.presupuestoCop ?: initialPresupuestoOTarifa).toString()) }
    var horarios by remember(user.id) {
        mutableStateOf(
            answers?.horarios ?: initialHorarios.ifEmpty { setOf("LUN" to "17:00-21:00", "MIE" to "17:00-21:00") }
        )
    }
    var step by rememberSaveable { mutableIntStateOf(saved?.paso?.coerceIn(0, LAST_STEP) ?: 0) }
    val lastStep = if (bodyOnly) 0 else LAST_STEP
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

    val canSave = especialidades.isNotEmpty() && horarios.isNotEmpty() && ubicacion.barrio.isNotBlank()
    val stepValid = when (step) {
        1 -> especialidades.isNotEmpty()
        LAST_STEP -> canSave
        else -> true
    }

    fun currentAnswers() = SetupAnswers(
        fotoPerfilUri = fotoUri,
        pesoKg = pesoKg,
        estaturaCm = estaturaCm,
        generoCuerpo = generoCuerpo,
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

    BackHandler(enabled = step > 0) { goTo(step - 1) }
    LaunchedEffect(step) { scroll.scrollTo(0) }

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
                text = stepHints[step],
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(lastStep + 1) { i ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (i <= step) MiProfeInk else MiProfeBorder)
                )
            }
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (fadeIn(tween(160, delayMillis = 60, easing = EmilEaseOut)) togetherWith
                    fadeOut(tween(90, easing = EmilEaseOut)))
                    .using(SizeTransform(clip = false) { _, _ -> tween(200, easing = EmilEaseOut) })
            },
            label = "profile_step"
        ) { current ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (current) {
                    0 -> BodyStep(
                        pesoKg = pesoKg,
                        estaturaCm = estaturaCm,
                        edad = user.edad,
                        anioNacimiento = user.anioNacimiento,
                        generoCuerpo = generoCuerpo,
                        objetivo = objetivo,
                        fotoUri = fotoUri,
                        onPesoChange = { pesoKg = it },
                        onEstaturaChange = { estaturaCm = it },
                        onGeneroChange = { generoCuerpo = it },
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )

                    1 -> SectionCard(
                        title = "Entrenamiento",
                        subtitle = "Objetivo, especialidades y presupuesto",
                        showHeaderDivider = true
                    ) {
                        FieldLabel("Objetivo principal")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GymCatalogs.objetivosGimnasio) { obj ->
                                FilterChip(
                                    selected = objetivo == obj.key,
                                    onClick = { objetivo = obj.key },
                                    label = { Text(obj.label) }
                                )
                            }
                        }

                        FieldLabel("Especialidades")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GymCatalogs.especialidadesGimnasio) { esp ->
                                val sel = especialidades.contains(esp.key)
                                FilterChip(
                                    selected = sel,
                                    onClick = {
                                        especialidades = if (sel) especialidades - esp.key else especialidades + esp.key
                                    },
                                    label = { Text(esp.label) },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Especialidad ${esp.label}"
                                        stateDescription = if (sel) "Seleccionado" else "No seleccionado"
                                    }
                                )
                            }
                        }

                        if (especialidades.isEmpty()) {
                            MiProfeAlertBanner(
                                severity = AlertSeverity.WARNING,
                                message = "Elige al menos una especialidad para mejorar tus coincidencias"
                            )
                        }

                        FieldLabel("Modalidad preferida")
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
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    else -> {
                        SectionCard(
                            title = "Disponibilidad de horarios",
                            subtitle = "Selecciona los días y franjas en los que puedes entrenar",
                            showHeaderDivider = true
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
                            title = "Ubicación",
                            subtitle = "Elige tu zona. El punto del mapa es opcional y solo lo ves tú",
                            showHeaderDivider = true
                        ) {
                            ZonePicker(selected = ubicacion.barrio, onSelected = { ubicacion = it })
                            LocationPickerField(
                                location = ubicacion,
                                label = "Punto donde vives o entrenas",
                                // El mapa solo afina el punto; la zona pública sale de la lista.
                                onLocationSelected = { ubicacion = ubicacion.copy(latitud = it.latitud, longitud = it.longitud) }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step > 0) {
                MiProfeSecondaryButton(
                    text = "Atrás",
                    onClick = { goTo(step - 1) },
                    height = 50.dp,
                    modifier = Modifier.weight(1f)
                )
            } else if (onCancel != null) {
                MiProfeSecondaryButton(
                    text = "Cancelar",
                    onClick = onCancel,
                    height = 50.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            MiProfePrimaryButton(
                text = when {
                    bodyOnly -> "Guardar"
                    step == lastStep -> "Guardar y entrar"
                    else -> "Siguiente"
                },
                icon = if (step == lastStep) Icons.Default.Check else null,
                enabled = stepValid,
                height = 50.dp,
                modifier = Modifier.weight(1.4f),
                onClick = {
                    focusManager.clearFocus()
                    if (step < lastStep) {
                        goTo(step + 1)
                    } else {
                        onSaveAndContinue(currentAnswers())
                    }
                }
            )
        }
    }
}

@Composable
private fun BodyStep(
    pesoKg: Float?,
    estaturaCm: Int?,
    edad: Int?,
    anioNacimiento: Int?,
    generoCuerpo: String,
    objetivo: String,
    fotoUri: String,
    onPesoChange: (Float) -> Unit,
    onEstaturaChange: (Int) -> Unit,
    onGeneroChange: (String) -> Unit,
    onPickPhoto: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        DynamicGymAvatar(
            pesoKg = pesoKg,
            estaturaCm = estaturaCm,
            edad = edad,
            generoCuerpo = generoCuerpo,
            objetivo = objetivo,
            fotoPerfilUri = fotoUri,
            compact = true,
            modifier = Modifier.weight(0.47f)
        )

        Surface(
            modifier = Modifier.weight(0.53f),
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
    }

    BmiCard(pesoKg, estaturaCm, anioNacimiento, objetivo)

    val (selectedBase, isAthletic) = remember(generoCuerpo) { parseBodyStyle(generoCuerpo) }

    SectionCard(
        title = "Estilo de personaje",
        subtitle = "Combina figura y complexión"
    ) {
        FieldLabel("Figura")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "masculino" to "Hombre",
                "femenino" to "Mujer"
            ).forEach { (key, label) ->
                val selected = selectedBase == key
                FilterChip(
                    selected = selected,
                    onClick = { onGeneroChange(formatBodyStyle(key, isAthletic)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(label) },
                    modifier = Modifier.semantics {
                        contentDescription = "Figura $label"
                        stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                    }
                )
            }
        }

        FieldLabel("Complexión")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                false to "Estándar",
                true to "Atlético"
            ).forEach { (athleticFlag, label) ->
                val selected = isAthletic == athleticFlag
                FilterChip(
                    selected = selected,
                    onClick = {
                        val nextBase = if (selectedBase == "neutro" && !athleticFlag) "masculino" else selectedBase
                        onGeneroChange(formatBodyStyle(nextBase, athleticFlag))
                    },
                    leadingIcon = if (athleticFlag) {
                        {
                            Icon(
                                imageVector = Icons.Default.FitnessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    label = { Text(label) },
                    modifier = Modifier.semantics {
                        contentDescription = "Complexión $label"
                        stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                    }
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MiProfeInk
    )
}

/** Slider delgado con valor escribible: tocar toda la cápsula enfoca el campo y arrastrar sincroniza el texto. */
@Composable
private fun AvatarSliderRow(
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
