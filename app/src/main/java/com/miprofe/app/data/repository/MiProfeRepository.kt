package com.miprofe.app.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.SeedData
import com.miprofe.app.domain.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class MiProfeUiState(
    val currentUser: User? = null,
    val users: List<User> = SeedData.users,
    val coachProfiles: Map<String, CoachProfile> = SeedData.coachProfiles.associateBy { it.userId },
    val studentProfiles: Map<String, StudentProfile> = SeedData.studentProfiles.associateBy { it.userId },
    val openRequests: List<OpenRequest> = SeedData.openRequests,
    val proposals: List<ConnectionProposal> = SeedData.connectionProposals,
    val reports: List<AdminReport> = SeedData.reports,
    val objetivosCatalog: List<CatalogItem> = GymCatalogs.objetivosGimnasio,
    val especialidadesCatalog: List<CatalogItem> = GymCatalogs.especialidadesGimnasio,
    val isLoading: Boolean = false,
    val firebaseSynced: Boolean = false,
    val statusMessage: String? = null
)

class MiProfeRepository {

    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    private val firestore: FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(MiProfeUiState())
    val uiState: StateFlow<MiProfeUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            syncFromFirestoreOrSeed()
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun signInWithDemoUser(userId: String) {
        val user = _uiState.value.users.firstOrNull { it.id == userId } ?: return
        _uiState.update {
            it.copy(
                currentUser = user,
                statusMessage = "Sesión iniciada como ${user.nombre} (${user.rol.label})"
            )
        }
    }

    fun signOut() {
        runCatching { auth?.signOut() }
        _uiState.update { it.copy(currentUser = null, statusMessage = null) }
    }

    suspend fun registerWithEmail(
        nombre: String,
        email: String,
        password: String,
        telefono: String,
        rol: UserRole,
        ubicacion: GeoLocation
    ): Result<User> {
        if (nombre.isBlank() || email.isBlank() || password.length < 6) {
            return Result.failure(IllegalArgumentException("Completa nombre, correo y contraseña (mín. 6 caracteres)."))
        }
        val uid = runCatching {
            val res = auth?.createUserWithEmailAndPassword(email.trim(), password)?.await()
            res?.user?.uid
        }.getOrNull() ?: "usr_${UUID.randomUUID().toString().take(8)}"

        val newUser = User(
            id = uid,
            nombre = nombre.trim(),
            email = email.trim(),
            telefonoContacto = telefono.trim().ifBlank { "+57 300 000 0000" },
            rol = rol,
            estadoVerificacion = if (rol == UserRole.COACH) VerificationStatus.PENDIENTE else VerificationStatus.VERIFICADO,
            ubicacionBase = ubicacion,
            activo = true,
            perfilCompletado = false
        )

        _uiState.update { state ->
            val updatedUsers = state.users.filterNot { it.id == newUser.id } + newUser
            val updatedCoaches = if (rol == UserRole.COACH) {
                state.coachProfiles + (newUser.id to CoachProfile(
                    userId = newUser.id,
                    especialidades = listOf("hipertrofia"),
                    zonasCobertura = listOf(ubicacion.barrio),
                    disponibilidadHoraria = listOf(DaySchedule("LUN", listOf("17:00-21:00")))
                ))
            } else state.coachProfiles
            val updatedStudents = if (rol == UserRole.ALUMNO) {
                state.studentProfiles + (newUser.id to StudentProfile(
                    userId = newUser.id,
                    objetivo = "hipertrofia",
                    especialidadesInteres = listOf("hipertrofia"),
                    zonasPreferidas = listOf(ubicacion.barrio),
                    horariosDisponibles = listOf(StudentSchedule("LUN", "17:00-21:00"))
                ))
            } else state.studentProfiles

            state.copy(
                currentUser = newUser,
                users = updatedUsers,
                coachProfiles = updatedCoaches,
                studentProfiles = updatedStudents,
                statusMessage = "Cuenta creada. Completa tu perfil y personaje."
            )
        }

        scope.launch {
            persistUserToFirestore(newUser)
            _uiState.value.coachProfiles[newUser.id]?.let { persistCoachProfileToFirestore(it) }
            _uiState.value.studentProfiles[newUser.id]?.let { persistStudentProfileToFirestore(it) }
        }
        return Result.success(newUser)
    }

    fun updateUserProfileSetup(
        userId: String,
        fotoPerfilUri: String,
        pesoKg: Float,
        estaturaCm: Int,
        edad: Int,
        generoCuerpo: String,
        ubicacion: GeoLocation,
        objetivoPrincipal: String,
        especialidades: List<String>,
        modalidad: TrainingModality,
        presupuestoOTarifaCop: Int,
        horarios: Set<Pair<String, String>>
    ) {
        var updatedUser: User? = null
        _uiState.update { state ->
            val users = state.users.map { u ->
                if (u.id == userId) {
                    u.copy(
                        fotoPerfilUri = fotoPerfilUri,
                        pesoKg = pesoKg,
                        estaturaCm = estaturaCm,
                        edad = edad,
                        generoCuerpo = generoCuerpo,
                        ubicacionBase = ubicacion,
                        perfilCompletado = true
                    ).also { updatedUser = it }
                } else u
            }
            val current = updatedUser ?: state.currentUser
            val updatedStudents = if (state.studentProfiles.containsKey(userId)) {
                val sp = state.studentProfiles.getValue(userId).copy(
                    objetivo = objetivoPrincipal,
                    especialidadesInteres = especialidades.ifEmpty { listOf("hipertrofia") },
                    modalidadPreferida = modalidad,
                    presupuestoMaxCop = presupuestoOTarifaCop,
                    horariosDisponibles = horarios.map { StudentSchedule(it.first, it.second) },
                    zonasPreferidas = (state.studentProfiles.getValue(userId).zonasPreferidas + ubicacion.barrio).distinct()
                )
                state.studentProfiles + (userId to sp)
            } else state.studentProfiles

            val updatedCoaches = if (state.coachProfiles.containsKey(userId)) {
                val cp = state.coachProfiles.getValue(userId)
                val grouped = horarios.groupBy { it.first }.map { (d, list) -> DaySchedule(d, list.map { it.second }) }
                val newCp = cp.copy(
                    especialidades = especialidades.ifEmpty { listOf("hipertrofia") },
                    modalidades = (cp.modalidades + modalidad).distinct(),
                    tarifas = cp.tarifas.copy(sesionPresencialCop = presupuestoOTarifaCop),
                    disponibilidadHoraria = grouped,
                    zonasCobertura = (cp.zonasCobertura + ubicacion.barrio).distinct()
                )
                state.coachProfiles + (userId to newCp)
            } else state.coachProfiles

            state.copy(
                users = users,
                currentUser = current,
                studentProfiles = updatedStudents,
                coachProfiles = updatedCoaches,
                statusMessage = "Cuestionario completo, horarios y personaje guardados"
            )
        }
        scope.launch {
            updatedUser?.let { persistUserToFirestore(it) }
            _uiState.value.studentProfiles[userId]?.let { persistStudentProfileToFirestore(it) }
            _uiState.value.coachProfiles[userId]?.let { persistCoachProfileToFirestore(it) }
        }
    }

    suspend fun loginWithEmail(email: String, password: String): Result<User> {
        if (email.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Ingresa correo y contraseña."))
        }
        val firebaseResult = runCatching {
            auth?.signInWithEmailAndPassword(email.trim(), password)?.await()
        }
        val uid = firebaseResult.getOrNull()?.user?.uid
        val matched = _uiState.value.users.firstOrNull {
            (uid != null && it.id == uid) || it.email.equals(email.trim(), ignoreCase = true)
        }
        return if (matched != null) {
            _uiState.update { it.copy(currentUser = matched, statusMessage = "Bienvenido, ${matched.nombre}") }
            Result.success(matched)
        } else if (firebaseResult.isFailure) {
            Result.failure(firebaseResult.exceptionOrNull() ?: IllegalStateException("Credenciales inválidas"))
        } else {
            Result.failure(IllegalStateException("Usuario no encontrado en Firestore."))
        }
    }

    fun updateCoachProfile(profile: CoachProfile, updatedLocation: GeoLocation? = null) {
        _uiState.update { state ->
            val updatedUsers = if (updatedLocation != null) {
                state.users.map {
                    if (it.id == profile.userId) {
                        it.copy(ubicacionBase = updatedLocation)
                    } else it
                }
            } else state.users
            val current = updatedUsers.firstOrNull { it.id == state.currentUser?.id } ?: state.currentUser
            state.copy(
                users = updatedUsers,
                currentUser = current,
                coachProfiles = state.coachProfiles + (profile.userId to profile),
                statusMessage = "Perfil de coach actualizado"
            )
        }
        scope.launch {
            persistCoachProfileToFirestore(profile)
            _uiState.value.users.firstOrNull { it.id == profile.userId }?.let { persistUserToFirestore(it) }
        }
    }

    fun updateStudentProfile(profile: StudentProfile, updatedLocation: GeoLocation? = null) {
        _uiState.update { state ->
            val updatedUsers = if (updatedLocation != null) {
                state.users.map {
                    if (it.id == profile.userId) {
                        it.copy(ubicacionBase = updatedLocation)
                    } else it
                }
            } else state.users
            val current = updatedUsers.firstOrNull { it.id == state.currentUser?.id } ?: state.currentUser
            state.copy(
                users = updatedUsers,
                currentUser = current,
                studentProfiles = state.studentProfiles + (profile.userId to profile),
                statusMessage = "Perfil de alumno actualizado"
            )
        }
        scope.launch {
            persistStudentProfileToFirestore(profile)
            _uiState.value.users.firstOrNull { it.id == profile.userId }?.let { persistUserToFirestore(it) }
        }
    }

    fun publishOpenRequest(
        objetivo: String,
        especialidad: String,
        zona: String,
        horario: String,
        presupuestoCop: Int,
        modalidad: TrainingModality,
        descripcion: String
    ) {
        val current = _uiState.value.currentUser ?: return
        val req = OpenRequest(
            id = "req_${UUID.randomUUID().toString().take(6)}",
            alumnoId = current.id,
            alumnoNombre = current.nombre,
            objetivo = objetivo,
            especialidad = especialidad,
            zona = zona,
            horario = horario,
            presupuestoCop = presupuestoCop,
            modalidad = modalidad,
            descripcion = descripcion,
            estado = OpenRequestStatus.ABIERTA
        )
        _uiState.update { state ->
            state.copy(
                openRequests = listOf(req) + state.openRequests,
                statusMessage = "Solicitud pública publicada en $zona"
            )
        }
        scope.launch { persistOpenRequestToFirestore(req) }
    }

    fun sendConnectionProposal(
        receptorId: String,
        receptorNombre: String,
        tipo: ProposalType,
        solicitudOrigenId: String? = null,
        mensaje: String,
        ofertaTarifaCop: Int,
        descuentoOfrecido: String,
        horarioPropuesto: String
    ) {
        val current = _uiState.value.currentUser ?: return
        val proposal = ConnectionProposal(
            id = "prop_${UUID.randomUUID().toString().take(6)}",
            emisorId = current.id,
            emisorNombre = current.nombre,
            receptorId = receptorId,
            receptorNombre = receptorNombre,
            tipo = tipo,
            solicitudOrigenId = solicitudOrigenId,
            mensaje = mensaje,
            ofertaTarifaCop = ofertaTarifaCop,
            descuentoOfrecido = descuentoOfrecido,
            horarioPropuesto = horarioPropuesto,
            estado = ProposalStatus.PENDIENTE
        )
        _uiState.update { state ->
            state.copy(
                proposals = listOf(proposal) + state.proposals,
                statusMessage = "Propuesta enviada a $receptorNombre"
            )
        }
        scope.launch { persistProposalToFirestore(proposal) }
    }

    fun respondToProposal(proposalId: String, accept: Boolean) {
        val newStatus = if (accept) ProposalStatus.ACEPTADA else ProposalStatus.RECHAZADA
        var updatedProposal: ConnectionProposal? = null
        var updatedRequest: OpenRequest? = null
        var updatedStudentProfile: StudentProfile? = null

        _uiState.update { state ->
            val proposals = state.proposals.map { prop ->
                if (prop.id == proposalId) {
                    prop.copy(estado = newStatus).also { updatedProposal = it }
                } else prop
            }
            val openRequests = if (accept && updatedProposal?.solicitudOrigenId != null) {
                state.openRequests.map { req ->
                    if (req.id == updatedProposal?.solicitudOrigenId) {
                        req.copy(estado = OpenRequestStatus.CERRADA).also { updatedRequest = it }
                    } else req
                }
            } else state.openRequests

            val studentId = if (updatedProposal?.tipo == ProposalType.COACH_A_ALUMNO) {
                updatedProposal?.receptorId
            } else {
                updatedProposal?.emisorId
            }
            val studentProfiles = if (accept && studentId != null && state.studentProfiles.containsKey(studentId)) {
                val sp = state.studentProfiles.getValue(studentId).copy(tieneCoachActivo = true)
                updatedStudentProfile = sp
                state.studentProfiles + (studentId to sp)
            } else state.studentProfiles

            state.copy(
                proposals = proposals,
                openRequests = openRequests,
                studentProfiles = studentProfiles,
                statusMessage = if (accept) {
                    "Propuesta aceptada. Datos de contacto desbloqueados."
                } else {
                    "Propuesta rechazada."
                }
            )
        }

        scope.launch {
            updatedProposal?.let { persistProposalToFirestore(it) }
            updatedRequest?.let { persistOpenRequestToFirestore(it) }
            updatedStudentProfile?.let { persistStudentProfileToFirestore(it) }
        }
    }

    fun verifyCoach(userId: String, status: VerificationStatus) {
        var updatedUser: User? = null
        _uiState.update { state ->
            val users = state.users.map { u ->
                if (u.id == userId) u.copy(estadoVerificacion = status).also { updatedUser = it } else u
            }
            state.copy(
                users = users,
                statusMessage = "Estado de verificación actualizado a ${status.label}"
            )
        }
        scope.launch { updatedUser?.let { persistUserToFirestore(it) } }
    }

    fun toggleUserActive(userId: String) {
        var updatedUser: User? = null
        _uiState.update { state ->
            val users = state.users.map { u ->
                if (u.id == userId) u.copy(activo = !u.activo).also { updatedUser = it } else u
            }
            state.copy(
                users = users,
                statusMessage = if (updatedUser?.activo == true) "Usuario reactivado" else "Usuario suspendido"
            )
        }
        scope.launch { updatedUser?.let { persistUserToFirestore(it) } }
    }

    fun resolveReport(reportId: String) {
        _uiState.update { state ->
            state.copy(
                reports = state.reports.map { if (it.id == reportId) it.copy(estado = "resuelto") else it },
                statusMessage = "Reporte marcado como resuelto"
            )
        }
    }

    fun addCatalogSpecialty(key: String, label: String) {
        if (key.isBlank() || label.isBlank()) return
        _uiState.update { state ->
            if (state.especialidadesCatalog.any { it.key == key }) return@update state
            state.copy(
                especialidadesCatalog = state.especialidadesCatalog + CatalogItem(key.trim(), label.trim()),
                statusMessage = "Especialidad '$label' agregada al catálogo"
            )
        }
    }

    private suspend fun syncFromFirestoreOrSeed() {
        val db = firestore ?: return
        runCatching {
            val usersSnap = db.collection("users").get().await()
            if (usersSnap.isEmpty) {
                SeedData.users.forEach { persistUserToFirestore(it) }
                SeedData.coachProfiles.forEach { persistCoachProfileToFirestore(it) }
                SeedData.studentProfiles.forEach { persistStudentProfileToFirestore(it) }
                SeedData.openRequests.forEach { persistOpenRequestToFirestore(it) }
                SeedData.connectionProposals.forEach { persistProposalToFirestore(it) }
            }
            _uiState.update { it.copy(firebaseSynced = true) }
        }
    }

    private suspend fun persistUserToFirestore(user: User) {
        val db = firestore ?: return
        runCatching {
            val data = mapOf(
                "id" to user.id,
                "nombre" to user.nombre,
                "email" to user.email,
                "telefono_contacto" to user.telefonoContacto,
                "rol" to user.rol.key,
                "estado_verificacion" to user.estadoVerificacion.key,
                "ubicacion_base" to mapOf(
                    "latitud" to user.ubicacionBase.latitud,
                    "longitud" to user.ubicacionBase.longitud,
                    "barrio" to user.ubicacionBase.barrio,
                    "ciudad" to user.ubicacionBase.ciudad
                ),
                "fecha_registro" to user.fechaRegistro,
                "activo" to user.activo,
                "peso_kg" to user.pesoKg,
                "estatura_cm" to user.estaturaCm,
                "edad" to user.edad,
                "genero_cuerpo" to user.generoCuerpo,
                "perfil_completado" to user.perfilCompletado
            )
            db.collection("users").document(user.id).set(data).await()
        }
    }

    private suspend fun persistCoachProfileToFirestore(profile: CoachProfile) {
        val db = firestore ?: return
        runCatching {
            val data = mapOf(
                "user_id" to profile.userId,
                "especialidades" to profile.especialidades,
                "anos_experiencia" to profile.anosExperiencia,
                "nivel_trayectoria" to profile.nivelTrayectoria.key,
                "direccion_referencia" to profile.direccionReferencia,
                "zonas_cobertura" to profile.zonasCobertura,
                "modalidades" to profile.modalidades.map { it.key },
                "tarifas" to mapOf(
                    "sesion_presencial_cop" to profile.tarifas.sesionPresencialCop,
                    "paquete_mensual_cop" to profile.tarifas.paqueteMensualCop,
                    "asesoria_virtual_cop" to profile.tarifas.asesoriaVirtualCop
                ),
                "descuento_activo" to mapOf(
                    "habilitado" to profile.descuentoActivo.habilitado,
                    "tipo" to profile.descuentoActivo.tipo.key,
                    "valor" to profile.descuentoActivo.valor,
                    "condiciones" to profile.descuentoActivo.condiciones,
                    "vigencia_fin" to profile.descuentoActivo.vigenciaFin
                )
            )
            db.collection("coach_profiles").document(profile.userId).set(data).await()
        }
    }

    private suspend fun persistStudentProfileToFirestore(profile: StudentProfile) {
        val db = firestore ?: return
        runCatching {
            val data = mapOf(
                "user_id" to profile.userId,
                "objetivo" to profile.objetivo,
                "especialidades_interes" to profile.especialidadesInteres,
                "nivel_experiencia" to profile.nivelExperiencia.key,
                "zonas_preferidas" to profile.zonasPreferidas,
                "presupuesto_max_cop" to profile.presupuestoMaxCop,
                "modalidad_preferida" to profile.modalidadPreferida.key,
                "tiene_coach_activo" to profile.tieneCoachActivo
            )
            db.collection("student_profiles").document(profile.userId).set(data).await()
        }
    }

    private suspend fun persistOpenRequestToFirestore(req: OpenRequest) {
        val db = firestore ?: return
        runCatching {
            val data = mapOf(
                "id" to req.id,
                "alumno_id" to req.alumnoId,
                "alumno_nombre" to req.alumnoNombre,
                "objetivo" to req.objetivo,
                "especialidad" to req.especialidad,
                "zona" to req.zona,
                "horario" to req.horario,
                "presupuesto_cop" to req.presupuestoCop,
                "modalidad" to req.modalidad.key,
                "descripcion" to req.descripcion,
                "estado" to req.estado.key
            )
            db.collection("open_requests").document(req.id).set(data).await()
        }
    }

    private suspend fun persistProposalToFirestore(prop: ConnectionProposal) {
        val db = firestore ?: return
        runCatching {
            val data = mapOf(
                "id" to prop.id,
                "emisor_id" to prop.emisorId,
                "emisor_nombre" to prop.emisorNombre,
                "receptor_id" to prop.receptorId,
                "receptor_nombre" to prop.receptorNombre,
                "tipo" to prop.tipo.key,
                "solicitud_origen_id" to prop.solicitudOrigenId,
                "mensaje" to prop.mensaje,
                "oferta_tarifa_cop" to prop.ofertaTarifaCop,
                "descuento_ofrecido" to prop.descuentoOfrecido,
                "horario_propuesto" to prop.horarioPropuesto,
                "estado" to prop.estado.key
            )
            db.collection("connection_proposals").document(prop.id).set(data).await()
        }
    }
}
