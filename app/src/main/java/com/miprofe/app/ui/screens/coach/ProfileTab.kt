package com.miprofe.app.ui.screens.coach

import com.miprofe.app.ui.screens.PhraseField
import com.miprofe.app.ui.components.ReportSheet
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeCard
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.CoachViewModel
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

private enum class Row { ESPECIALIDADES, TARIFAS, ZONAS, HORARIO, EXPERIENCIA, APARIENCIA, CUENTA, PROMOCION, DIAGNOSTICA }

@Composable
internal fun CoachProfileTab(
    state: MiProfeUiState,
    coachUser: User,
    profile: CoachProfile,
    viewModel: CoachViewModel,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    openSchedule: Boolean,
    onScheduleOpened: () -> Unit
) {
    var open by rememberSaveable { mutableStateOf<Row?>(null) }
    LaunchedEffect(openSchedule) {
        if (openSchedule) { open = Row.HORARIO; onScheduleOpened() }
    }
    val close = { open = null }
    // Se llegó encendiendo una promoción vacía: la hoja abre encendida.
    var turningOn by rememberSaveable { mutableStateOf(false) }
    val zone = coachUser.ubicacionBase.barrio
    val promo = profile.descuentoActivo
    fun save(changed: CoachProfile, location: GeoLocation? = null) = viewModel.updateProfile(changed, location)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // El entrenador no tiene meta propia: la figura sigue su primera especialidad.
    ProfileHeader(coachUser, profile.especialidades.firstOrNull() ?: "hipertrofia", zone, onOpenAvatarSetup)

    val pending = listOfNotNull(
        ("Cuéntanos tu metodología" to Row.EXPERIENCIA).takeIf { profile.metodologia.isBlank() },
        ("¿En qué zonas entrenas?" to Row.ZONAS).takeIf {
            profile.modalidades != listOf(TrainingModality.VIRTUAL) && profile.zonasCobertura.all { it.isBlank() }
        },
        ("¿Cuándo puedes entrenar?" to Row.HORARIO).takeIf { profile.disponibilidadHoraria.all { it.franjas.isEmpty() } }
    )
    pending.firstOrNull()?.let { (question, row) -> PendingQuestion(question, 3 - pending.size, 3) { open = row } }

    Surface(
        color = MiProfeCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .clickable(role = Role.Button) { turningOn = false; open = Row.PROMOCION }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(promo.condiciones.ifBlank { "Promoción" }, style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
                Text(
                    if (promo.habilitado) "Los alumnos lo ven en tu tarjeta" else "Promoción apagada",
                    style = MaterialTheme.typography.bodySmall,
                    color = MiProfeTextMuted
                )
            }
            Switch(
                checked = promo.habilitado,
                onCheckedChange = { on ->
                    // Sin valor ni condiciones no hay qué anunciar: primero se llena.
                    if (on && promo.valor == 0.0 && promo.condiciones.isBlank()) { turningOn = true; open = Row.PROMOCION }
                    else save(profile.copy(descuentoActivo = promo.copy(habilitado = on)))
                },
                modifier = Modifier.semantics { contentDescription = "Promoción activa" }
            )
        }
    }

    Surface(
        color = MiProfeCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MiProfeBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier
                .clickable(role = Role.Button) { open = Row.DIAGNOSTICA }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Clase diagnóstica", style = MaterialTheme.typography.titleSmall, color = MiProfeInk)
            Text(
                profile.ofertaInicial?.label ?: "No la ofreces",
                style = MaterialTheme.typography.bodySmall,
                color = MiProfeTextMuted
            )
        }
    }

    val specialties = profile.especialidades.map { key -> state.especialidadesCatalog.firstOrNull { it.key == key }?.label ?: key }
    val days = profile.disponibilidadHoraria.filter { it.franjas.isNotEmpty() }.map { it.dia }
    ProfileRows(
        listOf(
            Triple("Especialidades", specialties.joinToString(", ").ifBlank { "Sin definir" }) { open = Row.ESPECIALIDADES },
            Triple("Tarifas", ratesSummary(profile)) { open = Row.TARIFAS },
            Triple("Zonas", profile.zonasCobertura.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Sin definir" }) { open = Row.ZONAS },
            Triple("Horario", if (days.isEmpty()) "Sin definir" else GymCatalogs.diasSemana.filter { it in days }.joinToString(", ")) { open = Row.HORARIO },
            Triple("Experiencia y metodología", profile.experienceLabel ?: "Sin definir") { open = Row.EXPERIENCIA },
            Triple("Apariencia", themeLabel()) { open = Row.APARIENCIA },
            Triple("Cuenta y sesión", coachUser.email.ifBlank { "Tus datos" }) { open = Row.CUENTA }
        )
    )

    }

    ReportSheet(viewModel.report, state, coachUser, listOf("Resumen", "Solicitudes", "Propuestas", "Perfil"))

    when (open) {
        Row.ESPECIALIDADES -> {
            val before = profile.especialidades.toSet()
            var specs by rememberSaveable { mutableStateOf(before) }
            var strong by rememberSaveable { mutableStateOf(profile.fuertes.toSet()) }
            val kept = strong.filter { it in specs }.toSet()
            EditSheet("Especialidades", specs != before || kept != profile.fuertes.toSet(), close, {
                save(profile.copy(especialidades = specs.toList(), fuertes = kept.toList()))
            }, ready = specs.isNotEmpty()) {
                ChipFlow(state.especialidadesCatalog, { it.label }, { it.key in specs }) {
                    specs = if (it.key in specs) specs - it.key else specs + it.key
                }
                if (specs.size > 1) {
                    FieldTitle("¿En cuáles eres más fuerte?")
                    Text("Opcional, hasta 3.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                    ChipFlow(state.especialidadesCatalog.filter { it.key in specs }, { it.label }, { it.key in kept }) {
                        strong = if (it.key in kept) kept - it.key else if (kept.size < 3) kept + it.key else kept
                    }
                }
            }
        }

        Row.TARIFAS -> {
            val rates = profile.tarifas
            var usual by rememberSaveable { mutableStateOf(rates.sesionPresencialCop.takeIf { it > 0 }?.toString().orEmpty()) }
            var virtual by rememberSaveable { mutableStateOf(rates.asesoriaVirtualCop?.toString().orEmpty()) }
            var monthly by rememberSaveable { mutableStateOf(rates.paqueteMensualCop?.toString().orEmpty()) }
            var modes by rememberSaveable { mutableStateOf(profile.modalidades.toSet()) }
            // Las que siguen conservan su orden: la primera manda el precio que se propone.
            val modalities = profile.modalidades.filter { it in modes } + modes.filter { it !in profile.modalidades }
            val changed = CoachRates(
                sesionPresencialCop = usual.toIntOrNull()?.takeIf { it > 0 } ?: rates.sesionPresencialCop,
                paqueteMensualCop = monthly.toIntOrNull()?.takeIf { it > 0 },
                asesoriaVirtualCop = virtual.toIntOrNull()?.takeIf { it > 0 }
            )
            EditSheet("Tarifas (COP)", changed != rates || modes != profile.modalidades.toSet(), close, {
                save(profile.copy(tarifas = changed, modalidades = modalities))
            }, ready = modes.isNotEmpty()) {
                FieldTitle("Modalidades (al menos una)")
                ChipFlow(TrainingModality.entries, { it.label }, { it in modes }) {
                    modes = if (it !in modes) modes + it else if (modes.size > 1) modes - it else modes
                }
                NumberField("Tarifa habitual por sesión", usual) { usual = it }
                NumberField("Sesión virtual (opcional)", virtual) { virtual = it }
                NumberField("Paquete mensual (opcional)", monthly) { monthly = it }
            }
        }

        Row.PROMOCION -> {
            var on by rememberSaveable { mutableStateOf(turningOn || promo.habilitado) }
            var type by rememberSaveable { mutableStateOf(promo.tipo) }
            var value by rememberSaveable { mutableStateOf(promo.valor.toInt().toString()) }
            var terms by rememberSaveable { mutableStateOf(promo.condiciones) }
            val changed = promo.copy(
                habilitado = on,
                tipo = type,
                valor = if (value == promo.valor.toInt().toString()) promo.valor else value.toDoubleOrNull() ?: 0.0,
                condiciones = terms
            )
            EditSheet("Promoción", changed != promo, close, { save(profile.copy(descuentoActivo = changed)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Promoción activa", color = MiProfeInk, modifier = Modifier.weight(1f))
                    Switch(checked = on, onCheckedChange = { on = it })
                }
                Text("Vale en todas las sesiones.", style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                ChipFlow(DiscountType.entries, { it.label }, { it == type }) { type = it }
                NumberField(if (type == DiscountType.PORCENTAJE) "Porcentaje (%)" else "Valor descuento (COP)", value) { value = it }
                OutlinedTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = { Text("Condiciones de la promoción") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row.DIAGNOSTICA -> {
            val current = profile.ofertaInicial
            var paid by rememberSaveable { mutableStateOf(current?.let { it.precioCop > 0 }) }
            var minutes by rememberSaveable { mutableStateOf(current?.duracionMin) }
            var price by rememberSaveable { mutableStateOf(current?.precioCop?.takeIf { it > 0 }?.toString().orEmpty()) }
            val changed = DiagnosticClass.of(paid, minutes, price)
            val dirty = paid != current?.let { it.precioCop > 0 } || minutes != current?.duracionMin ||
                (paid == true && price != current?.precioCop?.takeIf { it > 0 }?.toString().orEmpty())
            EditSheet("Clase diagnóstica", dirty, close, { save(profile.copy(ofertaInicial = changed)) }, ready = changed != null) { leave ->
                DiagnosticEditor(paid, { paid = it }, minutes, { minutes = it }, price) { price = it }
                if (current != null) {
                    TextButton(
                        onClick = { leave { save(profile.copy(ofertaInicial = null)); close() } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Quitar clase diagnóstica", color = MaterialTheme.colorScheme.error) }
                }
            }
        }

        Row.ZONAS -> {
            var location by rememberSaveable { mutableStateOf(coachUser.ubicacionBase) }
            val before = profile.zonasCobertura.toSet()
            var zones by rememberSaveable { mutableStateOf(before) }
            fun saveZones(base: GeoLocation) =
                save(profile.copy(zonasCobertura = zones.toList().ifEmpty { listOf(base.barrio) }), base)
            val moved = location.barrio != coachUser.ubicacionBase.barrio ||
                location.latitud != coachUser.ubicacionBase.latitud || location.longitud != coachUser.ubicacionBase.longitud
            EditSheet("Zonas", moved || zones != before, close, { saveZones(location) }) {
                ZonePicker(selected = location.barrio, onSelected = { location = it })
                LocationPickerField(
                    location = location,
                    avatar = publicAvatar(coachUser),
                    label = "Punto base exacto (opcional, solo lo ves tú)",
                    onLocationSelected = { location = it; saveZones(it) }
                )
                FieldTitle("Zonas de cobertura (Valle de Aburrá)")
                ChipFlow(GymCatalogs.zonasValleAburra, { it.nombre }, { it.nombre in zones }) {
                    zones = if (it.nombre in zones) zones - it.nombre else zones + it.nombre
                }
            }
        }

        Row.HORARIO -> {
            val before = coachSchedulesToPairs(profile.disponibilidadHoraria)
            var slots by rememberSaveable { mutableStateOf(before) }
            EditSheet("Horario", slots != before, close, { save(profile.copy(disponibilidadHoraria = pairsToCoachSchedules(slots))) }) {
                SlotsSpeaker(ownAvatar(coachUser), slots)
                SlotsEditor(slots) { slots = it }
            }
        }

        Row.EXPERIENCIA -> {
            var years by rememberSaveable { mutableStateOf(profile.anosExperiencia?.toString().orEmpty()) }
            var method by rememberSaveable { mutableStateOf(profile.metodologia) }
            var phrase by rememberSaveable { mutableStateOf(profile.frase) }
            val count = years.toIntOrNull()
            EditSheet("Experiencia y metodología", count != profile.anosExperiencia || method != profile.metodologia || phrase != profile.frase, close, {
                save(
                    profile.copy(
                        anosExperiencia = count,
                        nivelTrayectoria = if ((count ?: 0) >= 4) CoachTrajectory.EXPERIMENTADO else CoachTrajectory.EMERGENTE,
                        metodologia = method,
                        frase = phrase.trim()
                    )
                )
            }) {
                PhraseField(phrase) { phrase = it }
                NumberField("Años de experiencia", years) { years = it }
                OutlinedTextField(
                    value = method,
                    onValueChange = { method = it },
                    label = { Text("Metodología de entrenamiento") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        }

        Row.APARIENCIA -> AppearanceSheet(close)

        Row.CUENTA -> {
            var dirty by rememberSaveable { mutableStateOf(false) }
            AccountSheet(coachUser, dirty, close, onSignOut, viewModel.report::start) {
                BmiCard(coachUser.pesoKg, coachUser.estaturaCm, coachUser.anioNacimiento, "")
                if (coachUser.pesoKg == null || coachUser.estaturaCm == null) {
                    Text(
                        "Tu peso y estatura se editan con \"Cambiar\", junto a tu personaje.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MiProfeTextMuted
                    )
                }
                MyDataCard(
                    user = coachUser,
                    onCorrect = viewModel.correctMyData,
                    onRemoveMeasures = viewModel.removeMeasures,
                    onRemoveLocation = viewModel.removeExactLocation,
                    onDelete = viewModel::deleteAccount,
                    onDirty = { dirty = it }
                )
            }
        }

        null -> Unit
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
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

/** Solo las tarifas de las modalidades que da. */
private fun ratesSummary(profile: CoachProfile): String {
    val usual = profile.tarifas.sesionPresencialCop
    val virtual = profile.tarifas.asesoriaVirtualCop ?: usual
    return listOfNotNull(
        "${formatCopShort(usual)} presencial".takeIf { usual > 0 && TrainingModality.PRESENCIAL in profile.modalidades },
        "${formatCopShort(usual)} a domicilio".takeIf {
            usual > 0 && TrainingModality.DOMICILIO in profile.modalidades && TrainingModality.PRESENCIAL !in profile.modalidades
        },
        "${formatCopShort(virtual)} virtual".takeIf { virtual > 0 && TrainingModality.VIRTUAL in profile.modalidades }
    ).joinToString(" · ").ifEmpty { "Sin definir" }
}
