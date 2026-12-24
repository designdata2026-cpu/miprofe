package com.miprofe.app.ui.screens.coach

import androidx.compose.foundation.layout.*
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

private enum class Row { ESPECIALIDADES, TARIFAS, ZONAS, HORARIO, EXPERIENCIA, APARIENCIA, CUENTA, PROMOCION }

@Composable
internal fun CoachProfileTab(
    state: MiProfeUiState,
    coachUser: User,
    profile: CoachProfile,
    viewModel: CoachViewModel,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit
) {
    var open by rememberSaveable { mutableStateOf<Row?>(null) }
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
        ("¿En qué zonas entrenas?" to Row.ZONAS).takeIf { profile.zonasCobertura.all { it.isBlank() } },
        ("¿Cuándo puedes entrenar?" to Row.HORARIO).takeIf { profile.disponibilidadHoraria.all { it.franjas.isEmpty() } }
    )
    pending.firstOrNull()?.let { (question, row) -> PendingQuestion(question, 3 - pending.size, 3) { open = row } }

    SectionCard(
        title = "Promoción",
        subtitle = "Se destaca en tus tarjetas de búsqueda",
        headerTrailing = {
            Switch(
                checked = promo.habilitado,
                onCheckedChange = { on ->
                    // Sin valor ni condiciones no hay qué anunciar: primero se llena.
                    if (on && promo.valor == 0.0 && promo.condiciones.isBlank()) { turningOn = true; open = Row.PROMOCION }
                    else save(profile.copy(descuentoActivo = promo.copy(habilitado = on)))
                }
            )
        }
    ) {
        if (promo.condiciones.isNotBlank()) {
            Text(promo.condiciones, style = MaterialTheme.typography.bodyMedium, color = MiProfeInk)
        }
        MiProfeSecondaryButton(text = "Editar promoción", modifier = Modifier.fillMaxWidth(), onClick = { turningOn = false; open = Row.PROMOCION })
    }

    val specialties = profile.especialidades.map { key -> state.especialidadesCatalog.firstOrNull { it.key == key }?.label ?: key }
    val days = profile.disponibilidadHoraria.filter { it.franjas.isNotEmpty() }.map { it.dia }
    ProfileRows(
        listOf(
            Triple("Especialidades", specialties.joinToString(", ").ifBlank { "Sin definir" }) { open = Row.ESPECIALIDADES },
            Triple("Tarifas", "${formatCopShort(profile.tarifas.sesionPresencialCop)} presencial") { open = Row.TARIFAS },
            Triple("Zonas", profile.zonasCobertura.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Sin definir" }) { open = Row.ZONAS },
            Triple("Horario", if (days.isEmpty()) "Sin definir" else GymCatalogs.diasSemana.filter { it in days }.joinToString(", ")) { open = Row.HORARIO },
            Triple("Experiencia y metodología", "${profile.anosExperiencia} años") { open = Row.EXPERIENCIA },
            Triple("Apariencia", themeLabel()) { open = Row.APARIENCIA },
            Triple("Cuenta y sesión", coachUser.email.ifBlank { "Tus datos" }) { open = Row.CUENTA }
        )
    )

    }

    when (open) {
        Row.ESPECIALIDADES -> {
            val before = profile.especialidades.toSet()
            var specs by remember { mutableStateOf(before) }
            EditSheet("Especialidades", specs != before, close, {
                save(profile.copy(especialidades = specs.toList().ifEmpty { listOf("hipertrofia") }))
            }) {
                ChipFlow(state.especialidadesCatalog, { it.label }, { it.key in specs }) {
                    specs = if (it.key in specs) specs - it.key else specs + it.key
                }
            }
        }

        Row.TARIFAS -> {
            val rates = profile.tarifas
            var onsite by remember { mutableStateOf(rates.sesionPresencialCop.toString()) }
            var virtual by remember { mutableStateOf(rates.asesoriaVirtualCop.toString()) }
            var monthly by remember { mutableStateOf(rates.paqueteMensualCop.toString()) }
            var modes by remember { mutableStateOf(profile.modalidades.toSet()) }
            // Las que siguen conservan su orden: la primera manda el precio que se propone.
            val modalities = profile.modalidades.filter { it in modes } + modes.filter { it !in profile.modalidades }
            val changed = CoachRates(
                sesionPresencialCop = onsite.toIntOrNull() ?: rates.sesionPresencialCop,
                paqueteMensualCop = monthly.toIntOrNull() ?: rates.paqueteMensualCop,
                asesoriaVirtualCop = virtual.toIntOrNull() ?: rates.asesoriaVirtualCop
            )
            EditSheet("Tarifas (COP)", changed != rates || modes != profile.modalidades.toSet(), close, {
                save(profile.copy(tarifas = changed, modalidades = modalities))
            }) {
                FieldTitle("Modalidades (al menos una)")
                ChipFlow(TrainingModality.entries, { it.label }, { it in modes }) {
                    modes = if (it !in modes) modes + it else if (modes.size > 1) modes - it else modes
                }
                NumberField("Sesión presencial", onsite) { onsite = it }
                NumberField("Sesión virtual", virtual) { virtual = it }
                NumberField("Paquete mensual", monthly) { monthly = it }
            }
        }

        Row.PROMOCION -> {
            var on by remember { mutableStateOf(turningOn || promo.habilitado) }
            var type by remember { mutableStateOf(promo.tipo) }
            var value by remember { mutableStateOf(promo.valor.toInt().toString()) }
            var terms by remember { mutableStateOf(promo.condiciones) }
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

        Row.ZONAS -> {
            var location by remember { mutableStateOf(coachUser.ubicacionBase) }
            val before = profile.zonasCobertura.toSet()
            var zones by remember { mutableStateOf(before) }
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
            var slots by remember { mutableStateOf(before) }
            EditSheet("Horario", slots != before, close, { save(profile.copy(disponibilidadHoraria = pairsToCoachSchedules(slots))) }) {
                ScheduleMatrixPicker(
                    selectedSlots = slots,
                    onToggleSlot = { day, hours -> slots = if (day to hours in slots) slots - (day to hours) else slots + (day to hours) }
                )
            }
        }

        Row.EXPERIENCIA -> {
            var years by remember { mutableStateOf(profile.anosExperiencia.toString()) }
            var method by remember { mutableStateOf(profile.metodologia) }
            val count = years.toIntOrNull() ?: profile.anosExperiencia
            EditSheet("Experiencia y metodología", count != profile.anosExperiencia || method != profile.metodologia, close, {
                save(
                    profile.copy(
                        anosExperiencia = count,
                        nivelTrayectoria = if (count >= 4) CoachTrajectory.EXPERIMENTADO else CoachTrajectory.EMERGENTE,
                        metodologia = method
                    )
                )
            }) {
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
            var dirty by remember { mutableStateOf(false) }
            AccountSheet(coachUser, dirty, close, onSignOut) {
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
