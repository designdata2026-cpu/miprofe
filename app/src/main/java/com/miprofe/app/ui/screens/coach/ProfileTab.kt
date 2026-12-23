package com.miprofe.app.ui.screens.coach

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.CoachViewModel
import com.miprofe.app.ui.components.AppearanceCard
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeBorder
import com.miprofe.app.ui.theme.MiProfeInk
import com.miprofe.app.ui.theme.MiProfeTextMuted

internal fun LazyListScope.profileTab(
    state: MiProfeUiState,
    coachUser: User,
    profile: CoachProfile,
    viewModel: CoachViewModel,
    onOpenAvatarSetup: () -> Unit
) {
    item {
        DynamicGymAvatar(
            pesoKg = coachUser.pesoKg,
            estaturaCm = coachUser.estaturaCm,
            edad = coachUser.edad,
            generoCuerpo = coachUser.generoCuerpo,
            avatar = coachUser.avatar,
            figuraFija = coachUser.figuraFija,
            objetivo = profile.especialidades.firstOrNull() ?: "hipertrofia",
            fotoPerfilUri = coachUser.fotoPerfilUri,
            title = coachUser.nombre,
            subtitle = "${coachUser.ubicacionBase.barrio} · ${profile.anosExperiencia} años exp.",
            compact = false,
            onEditClick = onOpenAvatarSetup,
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (coachUser.pesoKg != null && coachUser.estaturaCm != null) {
        // El entrenador no tiene meta propia.
        item { BmiCard(coachUser.pesoKg, coachUser.estaturaCm, coachUser.anioNacimiento, "") }
    }
    item {
        CoachProfileEditor(
            coachUser = coachUser,
            profile = profile,
            especialidadesCatalog = state.especialidadesCatalog,
            onSave = viewModel.updateProfile
        )
    }
    item { AppearanceCard() }
    item {
        MyDataCard(
            user = coachUser,
            onCorrect = viewModel.correctMyData,
            onRemoveMeasures = viewModel.removeMeasures,
            onRemoveLocation = viewModel.removeExactLocation,
            onDelete = viewModel::deleteAccount
        )
    }
}


@Composable
private fun CoachProfileEditor(
    coachUser: User,
    profile: CoachProfile,
    especialidadesCatalog: List<CatalogItem>,
    onSave: (CoachProfile, GeoLocation?) -> Unit
) {
    var selectedSpecs by remember(profile) { mutableStateOf(profile.especialidades.toSet()) }
    var selectedZones by remember(profile) { mutableStateOf(profile.zonasCobertura.toSet()) }
    var baseLocation by remember(coachUser) { mutableStateOf(coachUser.ubicacionBase) }
    var yearsText by remember(profile) { mutableStateOf(profile.anosExperiencia.toString()) }
    var presencialRateText by remember(profile) { mutableStateOf(profile.tarifas.sesionPresencialCop.toString()) }
    var monthlyRateText by remember(profile) { mutableStateOf(profile.tarifas.paqueteMensualCop.toString()) }
    var virtualRateText by remember(profile) { mutableStateOf(profile.tarifas.asesoriaVirtualCop.toString()) }
    var discountEnabled by remember(profile) { mutableStateOf(profile.descuentoActivo.habilitado) }
    var discountType by remember(profile) { mutableStateOf(profile.descuentoActivo.tipo) }
    var discountValText by remember(profile) { mutableStateOf(profile.descuentoActivo.valor.toInt().toString()) }
    var discountCond by remember(profile) { mutableStateOf(profile.descuentoActivo.condiciones) }
    var metodologia by remember(profile) { mutableStateOf(profile.metodologia) }
    var horarios by remember(profile) { mutableStateOf(coachSchedulesToPairs(profile.disponibilidadHoraria)) }
    var saveAttempted by remember { mutableStateOf(false) }

    SectionCard(
        title = "Perfil profesional y comercial",
        subtitle = "Especialidades, tarifas COP, promociones y cobertura",
        showHeaderDivider = true
    ) {
        Text(
            "Especialidades de gimnasio",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidadesCatalog) { item ->
                val selected = selectedSpecs.contains(item.key)
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedSpecs = if (selected) selectedSpecs - item.key else selectedSpecs + item.key
                    },
                    label = { Text(item.label) },
                    modifier = Modifier.semantics {
                        contentDescription = "Especialidad ${item.label}"
                        stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                    }
                )
            }
        }

        OutlinedTextField(
            value = yearsText,
            onValueChange = { yearsText = it.filter(Char::isDigit) },
            label = { Text("Años de experiencia") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = metodologia,
            onValueChange = { metodologia = it },
            label = { Text("Metodología de entrenamiento") },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

        ZonePicker(selected = baseLocation.barrio, onSelected = { baseLocation = it })
        LocationPickerField(
            location = baseLocation,
            label = "Punto base exacto (opcional, solo lo ves tú)",
            onLocationSelected = { baseLocation = baseLocation.copy(latitud = it.latitud, longitud = it.longitud) }
        )

        Text(
            "Zonas de cobertura (Valle de Aburrá)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GymCatalogs.zonasValleAburra) { z ->
                val selected = selectedZones.contains(z.nombre)
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedZones = if (selected) selectedZones - z.nombre else selectedZones + z.nombre
                    },
                    label = { Text(z.nombre) }
                )
            }
        }

        Text(
            "Disponibilidad horaria semanal",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        ScheduleMatrixPicker(
            selectedSlots = horarios,
            showWarning = saveAttempted,
            onToggleSlot = { day, slot ->
                val pair = day to slot
                horarios = if (horarios.contains(pair)) horarios - pair else horarios + pair
            }
        )

        HorizontalDivider(color = MiProfeBorder.copy(alpha = 0.6f))

        Text(
            "Tarifas (COP)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MiProfeInk
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = presencialRateText,
                onValueChange = { presencialRateText = it.filter(Char::isDigit) },
                label = { Text("Presencial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = virtualRateText,
                onValueChange = { virtualRateText = it.filter(Char::isDigit) },
                label = { Text("Virtual") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        OutlinedTextField(
            value = monthlyRateText,
            onValueChange = { monthlyRateText = it.filter(Char::isDigit) },
            label = { Text("Paquete mensual (COP)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MiProfeBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Promoción activa",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MiProfeInk
                        )
                        Text(
                            "Se destaca en tus tarjetas de búsqueda",
                            style = MaterialTheme.typography.labelSmall,
                            color = MiProfeTextMuted
                        )
                    }
                    Switch(checked = discountEnabled, onCheckedChange = { discountEnabled = it })
                }

                AnimatedVisibility(
                    visible = discountEnabled,
                    enter = fadeIn(tween(170, easing = EmilEaseOut)) + expandVertically(tween(170, easing = EmilEaseOut)),
                    exit = fadeOut(tween(120, easing = EmilEaseOut)) + shrinkVertically(tween(120, easing = EmilEaseOut))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiscountType.entries.forEach { dt ->
                                FilterChip(
                                    selected = discountType == dt,
                                    onClick = { discountType = dt },
                                    label = { Text(dt.label) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = discountValText,
                            onValueChange = { discountValText = it.filter(Char::isDigit) },
                            label = {
                                Text(
                                    if (discountType == DiscountType.PORCENTAJE) "Porcentaje (%)" else "Valor descuento (COP)"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = discountCond,
                            onValueChange = { discountCond = it },
                            label = { Text("Condiciones de la promoción") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        MiProfePrimaryButton(
            text = "Guardar perfil comercial",
            icon = Icons.Default.Check,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                saveAttempted = true
                val updated = profile.copy(
                    especialidades = selectedSpecs.toList().ifEmpty { listOf("hipertrofia") },
                    anosExperiencia = yearsText.toIntOrNull() ?: profile.anosExperiencia,
                    nivelTrayectoria = if ((yearsText.toIntOrNull() ?: 1) >= 4) CoachTrajectory.EXPERIMENTADO else CoachTrajectory.EMERGENTE,
                    metodologia = metodologia,
                    disponibilidadHoraria = pairsToCoachSchedules(horarios),
                    zonasCobertura = selectedZones.toList().ifEmpty { listOf(baseLocation.barrio) },
                    tarifas = CoachRates(
                        sesionPresencialCop = presencialRateText.toIntOrNull() ?: profile.tarifas.sesionPresencialCop,
                        paqueteMensualCop = monthlyRateText.toIntOrNull() ?: profile.tarifas.paqueteMensualCop,
                        asesoriaVirtualCop = virtualRateText.toIntOrNull() ?: profile.tarifas.asesoriaVirtualCop
                    ),
                    descuentoActivo = profile.descuentoActivo.copy(
                        habilitado = discountEnabled,
                        tipo = discountType,
                        valor = discountValText.toDoubleOrNull() ?: 0.0,
                        condiciones = discountCond
                    )
                )
                onSave(updated, baseLocation)
            }
        )
    }
}
