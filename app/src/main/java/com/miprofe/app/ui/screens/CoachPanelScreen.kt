package com.miprofe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.model.*
import com.miprofe.app.ui.components.*
import com.miprofe.app.ui.theme.MiProfeLime
import com.miprofe.app.ui.theme.MiProfeNavy
import com.miprofe.app.ui.theme.MiProfeTextMuted

private enum class CoachTab(val label: String) {
    RESUMEN("Resumen"),
    SOLICITUDES("Solicitudes"),
    PROPUESTAS("Propuestas"),
    PERFIL("Mi Perfil")
}

@Composable
fun CoachPanelScreen(
    state: MiProfeUiState,
    coachUser: User,
    onSignOut: () -> Unit,
    onOpenAvatarSetup: () -> Unit,
    onSaveProfile: (CoachProfile, GeoLocation?) -> Unit,
    onSendProposal: (
        receptorId: String,
        receptorNombre: String,
        tipo: ProposalType,
        solicitudOrigenId: String?,
        mensaje: String,
        ofertaTarifaCop: Int,
        descuentoOfrecido: String,
        horarioPropuesto: String
    ) -> Unit,
    onRespondProposal: (String, Boolean) -> Unit
) {
    val profile = state.coachProfiles[coachUser.id] ?: CoachProfile(userId = coachUser.id)
    var selectedTab by remember { mutableStateOf(CoachTab.RESUMEN) }
    var proposalTargetRequest by remember { mutableStateOf<OpenRequest?>(null) }
    var proposalTargetStudent by remember { mutableStateOf<StudentSuggestion?>(null) }

    val myProposals = remember(state.proposals, coachUser.id) {
        state.proposals.filter { it.emisorId == coachUser.id || it.receptorId == coachUser.id }
    }
    val activeStudentsCount = remember(myProposals) {
        myProposals.count { it.estado == ProposalStatus.ACEPTADA }
    }
    val pendingProposalsCount = remember(myProposals) {
        myProposals.count { it.estado == ProposalStatus.PENDIENTE }
    }

    val studentPairs = remember(state.users, state.studentProfiles) {
        state.users.filter { it.rol == UserRole.ALUMNO }.mapNotNull { u ->
            state.studentProfiles[u.id]?.let { u to it }
        }
    }
    val suggestedStudents = remember(coachUser, profile, studentPairs) {
        MatchingEngine.suggestStudentsForCoach(coachUser, profile, studentPairs)
    }

    val matchingOpenRequests = remember(state.openRequests, profile) {
        state.openRequests.filter { req ->
            req.estado == OpenRequestStatus.ABIERTA &&
                (profile.zonasCobertura.any { it.equals(req.zona, ignoreCase = true) } ||
                    profile.especialidades.contains(req.especialidad))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MiProfeTopBar(
                user = coachUser,
                subtitle = coachUser.ubicacionBase.barrio,
                onSignOut = onSignOut
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MiProfeNavy,
                contentColor = Color.White
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MiProfeNavy,
                    selectedTextColor = MiProfeLime,
                    indicatorColor = MiProfeLime,
                    unselectedIconColor = Color(0xFF94A3B8),
                    unselectedTextColor = Color(0xFF94A3B8)
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.RESUMEN,
                    onClick = { selectedTab = CoachTab.RESUMEN },
                    icon = { Icon(Icons.Default.Dashboard, null) },
                    label = { Text("Resumen") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.SOLICITUDES,
                    onClick = { selectedTab = CoachTab.SOLICITUDES },
                    icon = { Icon(Icons.Default.Campaign, null) },
                    label = { Text("Solicitudes") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.PROPUESTAS,
                    onClick = { selectedTab = CoachTab.PROPUESTAS },
                    icon = { Icon(Icons.Default.Inbox, null) },
                    label = { Text("Propuestas") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = selectedTab == CoachTab.PERFIL,
                    onClick = { selectedTab = CoachTab.PERFIL },
                    icon = { Icon(Icons.Default.Person, null) },
                    label = { Text("Mi Perfil") },
                    colors = navColors
                )
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            label = "coach_tab_anim"
        ) { tab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    CoachTab.RESUMEN -> {
                        item {
                            AnimatedEntrance {
                                GymHeroBanner(
                                    title = "Centro Operativo del Coach",
                                    subtitle = "Especialidades: ${profile.especialidades.joinToString { GymCatalogs.especialidadLabel(it) }}"
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnimatedKpiCard("Alumnos activos", activeStudentsCount, modifier = Modifier.weight(1f))
                                AnimatedKpiCard("Propuestas pend.", pendingProposalsCount, modifier = Modifier.weight(1f))
                                AnimatedKpiCard(
                                    "Franjas/sem.",
                                    profile.disponibilidadHoraria.sumOf { it.franjas.size },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Alumnos sugeridos (${suggestedStudents.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MiProfeNavy
                                )
                                VerificationBadge(coachUser.estadoVerificacion)
                            }
                        }

                        if (suggestedStudents.isEmpty()) {
                            item {
                                SectionCard(title = "Sin sugerencias nuevas") {
                                    Text(
                                        "Amplía tus especialidades o zonas de cobertura en 'Mi Perfil' para recibir más sugerencias.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MiProfeTextMuted
                                    )
                                }
                            }
                        } else {
                            items(suggestedStudents, key = { it.user.id }) { suggestion ->
                                val stSchedules = remember(suggestion.profile.horariosDisponibles) {
                                    suggestion.profile.horariosDisponibles.map { "${it.dia} ${it.franja}" }
                                }
                                AnimatedEntrance {
                                    SectionCard(
                                        title = "${suggestion.user.nombre} · ${suggestion.user.ubicacionBase.barrio}",
                                        subtitle = "${suggestion.profile.nivelExperiencia.label} · ${suggestion.user.pesoKg.toInt()} kg / ${suggestion.user.estaturaCm} cm · ${suggestion.profile.modalidadPreferida.label}"
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = MiProfeLime.copy(alpha = 0.28f),
                                                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "Meta: ${GymCatalogs.objetivoLabel(suggestion.profile.objetivo)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MiProfeNavy,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Text(
                                                text = formatCop(suggestion.profile.presupuestoMaxCop),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MiProfeNavy
                                            )
                                        }
                                        Text(
                                            text = "Horarios del alumno:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MiProfeTextMuted
                                        )
                                        SchedulePillsRow(stSchedules)
                                        Text(
                                            text = "Coincidencias: ${suggestion.especialidadesComunes.joinToString { GymCatalogs.especialidadLabel(it) }}" +
                                                (if (suggestion.coincideZona) " · ✓ Zona" else "") +
                                                (if (suggestion.coincideHorario) " · ✓ Horario" else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MiProfeTextMuted
                                        )
                                        Button(onClick = { proposalTargetStudent = suggestion }) {
                                            Text("Enviar propuesta directa")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CoachTab.SOLICITUDES -> {
                        item {
                            Text(
                                text = "Solicitudes abiertas en tus zonas (${matchingOpenRequests.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeNavy
                            )
                        }
                        items(matchingOpenRequests, key = { it.id }) { req ->
                            AnimatedEntrance {
                                SectionCard(
                                    title = "${req.alumnoNombre} · ${req.zona}",
                                    subtitle = "${req.modalidad.label} · Presupuesto: ${formatCop(req.presupuestoCop)}"
                                ) {
                                    Text(
                                        text = "${GymCatalogs.objetivoLabel(req.objetivo)} / ${GymCatalogs.especialidadLabel(req.especialidad)}",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text("Horario: ${req.horario}", style = MaterialTheme.typography.bodySmall)
                                    Text(req.descripcion, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)
                                    Button(onClick = { proposalTargetRequest = req }) {
                                        Text("Postularme con oferta")
                                    }
                                }
                            }
                        }
                    }

                    CoachTab.PROPUESTAS -> {
                        item {
                            Text(
                                text = "Bandeja de propuestas (${myProposals.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MiProfeNavy
                            )
                        }
                        items(myProposals, key = { it.id }) { prop ->
                            val otherUserId = if (prop.emisorId == coachUser.id) prop.receptorId else prop.emisorId
                            val otherUser = state.users.firstOrNull { it.id == otherUserId }
                            val unlocked = MatchingEngine.isContactUnlocked(coachUser.id, otherUserId, state.proposals)

                            SectionCard(
                                title = "${prop.emisorNombre} → ${prop.receptorNombre}",
                                subtitle = "${prop.tipo.label} · Oferta: ${formatCop(prop.ofertaTarifaCop)}"
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Horario: ${prop.horarioPropuesto}", style = MaterialTheme.typography.bodySmall)
                                    ProposalStatusBadge(prop.estado)
                                }
                                if (prop.descuentoOfrecido.isNotBlank()) {
                                    Text("Bonificación: ${prop.descuentoOfrecido}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(prop.mensaje, style = MaterialTheme.typography.bodySmall, color = MiProfeTextMuted)

                                if (unlocked && otherUser != null) {
                                    HorizontalDivider()
                                    Text(
                                        text = "Contacto desbloqueado: ${otherUser.telefonoContacto} · ${otherUser.email}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MiProfeNavy
                                    )
                                } else {
                                    Text(
                                        text = "Datos de contacto protegidos hasta aceptar la propuesta.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MiProfeTextMuted
                                    )
                                }

                                if (prop.receptorId == coachUser.id && prop.estado == ProposalStatus.PENDIENTE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onRespondProposal(prop.id, true) }) {
                                            Text("Aceptar")
                                        }
                                        OutlinedButton(onClick = { onRespondProposal(prop.id, false) }) {
                                            Text("Rechazar")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CoachTab.PERFIL -> {
                        item {
                            SectionCard(
                                title = "Mi Personaje, Foto y Medidas",
                                subtitle = "${coachUser.pesoKg.toInt()} kg · ${coachUser.estaturaCm} cm · ${coachUser.edad} años"
                            ) {
                                Button(
                                    onClick = onOpenAvatarSetup,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Editar personaje, foto y punto en mapa")
                                }
                            }
                        }
                        item {
                            CoachProfileEditor(
                                coachUser = coachUser,
                                profile = profile,
                                especialidadesCatalog = state.especialidadesCatalog,
                                onSave = onSaveProfile
                            )
                        }
                    }
                }
            }
        }
    }

    proposalTargetRequest?.let { req ->
        SendProposalDialog(
            targetName = req.alumnoNombre,
            defaultRate = MatchingEngine.effectiveRateCop(profile, req.modalidad),
            defaultSchedule = req.horario,
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetRequest = null },
            onConfirm = { msg, rate, discount, schedule ->
                onSendProposal(
                    req.alumnoId,
                    req.alumnoNombre,
                    ProposalType.COACH_A_ALUMNO,
                    req.id,
                    msg,
                    rate,
                    discount,
                    schedule
                )
                proposalTargetRequest = null
            }
        )
    }

    proposalTargetStudent?.let { suggestion ->
        SendProposalDialog(
            targetName = suggestion.user.nombre,
            defaultRate = MatchingEngine.effectiveRateCop(profile, suggestion.profile.modalidadPreferida),
            defaultSchedule = suggestion.profile.horariosDisponibles.firstOrNull()?.let { "${it.dia} ${it.franja}" } ?: "LUN 17:00-21:00",
            defaultDiscount = if (profile.descuentoActivo.habilitado) profile.descuentoActivo.condiciones else "",
            onDismiss = { proposalTargetStudent = null },
            onConfirm = { msg, rate, discount, schedule ->
                onSendProposal(
                    suggestion.user.id,
                    suggestion.user.nombre,
                    ProposalType.COACH_A_ALUMNO,
                    null,
                    msg,
                    rate,
                    discount,
                    schedule
                )
                proposalTargetStudent = null
            }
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

    SectionCard(
        title = "Perfil profesional y comercial",
        subtitle = "Configura especialidades de gimnasio, tarifas COP, descuentos y cobertura"
    ) {
        Text("Especialidades de gimnasio:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(especialidadesCatalog) { item ->
                val selected = selectedSpecs.contains(item.key)
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedSpecs = if (selected) selectedSpecs - item.key else selectedSpecs + item.key
                    },
                    label = { Text(item.label) }
                )
            }
        }

        OutlinedTextField(
            value = yearsText,
            onValueChange = { yearsText = it.filter(Char::isDigit) },
            label = { Text("Años de experiencia") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = metodologia,
            onValueChange = { metodologia = it },
            label = { Text("Metodología de entrenamiento") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        LocationPickerField(
            location = baseLocation,
            label = "Punto base / gimnasio sede en el mapa",
            onLocationSelected = { baseLocation = it }
        )

        Text("Zonas de cobertura (Valle de Aburrá):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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

        Text("Disponibilidad horaria semanal:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        ScheduleMatrixPicker(
            selectedSlots = horarios,
            onToggleSlot = { day, slot ->
                val pair = day to slot
                horarios = if (horarios.contains(pair)) horarios - pair else horarios + pair
            }
        )

        Text("Tarifas (COP):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = presencialRateText,
            onValueChange = { presencialRateText = it.filter(Char::isDigit) },
            label = { Text("Sesión presencial (COP)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = monthlyRateText,
            onValueChange = { monthlyRateText = it.filter(Char::isDigit) },
            label = { Text("Paquete mensual (COP)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = virtualRateText,
            onValueChange = { virtualRateText = it.filter(Char::isDigit) },
            label = { Text("Asesoría virtual (COP)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Motor de descuentos activo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Switch(checked = discountEnabled, onCheckedChange = { discountEnabled = it })
        }

        if (discountEnabled) {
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
                label = { Text(if (discountType == DiscountType.PORCENTAJE) "Porcentaje (%)" else "Valor descuento (COP)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = discountCond,
                onValueChange = { discountCond = it },
                label = { Text("Condiciones de la promoción") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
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
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Guardar perfil comercial")
        }
    }
}

@Composable
fun SendProposalDialog(
    targetName: String,
    defaultRate: Int,
    defaultSchedule: String,
    defaultDiscount: String,
    onDismiss: () -> Unit,
    onConfirm: (mensaje: String, tarifaCop: Int, descuento: String, horario: String) -> Unit
) {
    var mensaje by remember { mutableStateOf("Hola $targetName, tengo disponibilidad en tu horario para iniciar tu plan de gimnasio.") }
    var tarifaText by remember { mutableStateOf(defaultRate.toString()) }
    var descuento by remember { mutableStateOf(defaultDiscount) }
    var horario by remember { mutableStateOf(defaultSchedule) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar propuesta a $targetName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = tarifaText,
                    onValueChange = { tarifaText = it.filter(Char::isDigit) },
                    label = { Text("Oferta tarifa por sesión (COP)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = descuento,
                    onValueChange = { descuento = it },
                    label = { Text("Descuento / bonificación") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = horario,
                    onValueChange = { horario = it },
                    label = { Text("Horario propuesto") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = mensaje,
                    onValueChange = { mensaje = it },
                    label = { Text("Mensaje") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(
                    mensaje,
                    tarifaText.toIntOrNull() ?: defaultRate,
                    descuento,
                    horario
                )
            }) {
                Text("Enviar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
