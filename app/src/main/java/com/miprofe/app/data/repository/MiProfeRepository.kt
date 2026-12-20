package com.miprofe.app.data.repository

import com.miprofe.app.BuildConfig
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
    val users: List<User> = if (BuildConfig.DEBUG) SeedData.users else emptyList(),
    val coachProfiles: Map<String, CoachProfile> = if (BuildConfig.DEBUG) SeedData.coachProfiles.associateBy { it.userId } else emptyMap(),
    val studentProfiles: Map<String, StudentProfile> = if (BuildConfig.DEBUG) SeedData.studentProfiles.associateBy { it.userId } else emptyMap(),
    val openRequests: List<OpenRequest> = if (BuildConfig.DEBUG) SeedData.openRequests else emptyList(),
    val proposals: List<ConnectionProposal> = if (BuildConfig.DEBUG) SeedData.connectionProposals else emptyList(),
    val reports: List<AdminReport> = if (BuildConfig.DEBUG) SeedData.reports else emptyList(),
    val objetivosCatalog: List<CatalogItem> = GymCatalogs.objetivosGimnasio,
    val especialidadesCatalog: List<CatalogItem> = GymCatalogs.especialidadesGimnasio,
    val isLoading: Boolean = false,
    val firebaseSynced: Boolean = false,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false
)

class MiProfeRepository {

    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    private val firestore: FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(MiProfeUiState())
    val uiState: StateFlow<MiProfeUiState> = _uiState.asStateFlow()

    init {
        // Las reglas de Firestore exigen sesión iniciada; evitar lecturas anónimas que disparan PERMISSION_DENIED.
        if (auth?.currentUser != null) {
            scope.launch {
                syncFromFirestoreOrSeed()
            }
        }
    }

    // En modo Demo DEBUG no hay sesión de Firebase Auth; evitar escrituras que disparan PERMISSION_DENIED.
    private fun activeFirestore(): FirebaseFirestore? =
        if (auth?.currentUser != null) firestore else null

    // En producción el usuario no ve mensajes técnicos del backend; en debug se añade el detalle.
    private fun failText(text: String, err: Throwable): String =
        if (BuildConfig.DEBUG) "$text (${err.localizedMessage})" else text

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null, statusIsError = false) }
    }

    fun signInWithDemoUser(userId: String) {
        if (!BuildConfig.DEBUG) {
            _uiState.update { it.copy(statusMessage = "El modo Demo solo está disponible en compilaciones de depuración", statusIsError = true) }
            return
        }
        val user = _uiState.value.users.firstOrNull { it.id == userId } ?: return
        _uiState.update {
            it.copy(
                currentUser = user,
                statusMessage = null
            )
        }
    }

    fun signOut() {
        runCatching { auth?.signOut() }
        _uiState.update { it.copy(currentUser = null, statusMessage = null, statusIsError = false) }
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
        val firebaseAuth = auth
            ?: return Result.failure(IllegalStateException("Firebase Auth no está disponible."))
        val authResult = runCatching {
            firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
        }
        val uid = authResult.getOrNull()?.user?.uid
            ?: return Result.failure(
                authResult.exceptionOrNull()
                    ?: IllegalStateException("No se pudo crear la cuenta en Firebase Auth.")
            )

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
                statusMessage = "Cuenta creada. Completa tu perfil para entrar"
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
                statusMessage = "Perfil guardado"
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
        val firebaseAuth = auth
            ?: return Result.failure(IllegalStateException("Firebase Auth no está disponible."))
        val firebaseResult = runCatching {
            firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
        }
        if (firebaseResult.isFailure) {
            return Result.failure(
                firebaseResult.exceptionOrNull()
                    ?: IllegalStateException("Correo o contraseña incorrectos.")
            )
        }
        val uid = firebaseResult.getOrNull()?.user?.uid
            ?: return Result.failure(IllegalStateException("No se obtuvo un identificador de usuario válido."))
        syncFromFirestoreOrSeed()
        val matched = _uiState.value.users.firstOrNull { it.id == uid }
        return if (matched != null) {
            _uiState.update { it.copy(currentUser = matched, statusMessage = null) }
            Result.success(matched)
        } else {
            Result.failure(IllegalStateException("Perfil no encontrado para esta cuenta en Firestore."))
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
            val db = activeFirestore()
            val prop = updatedProposal
            if (db == null || prop == null) return@launch
            val result = runCatching {
                db.runBatch { batch ->
                    batch.set(
                        db.collection("connection_proposals").document(prop.id),
                        proposalToMap(prop)
                    )
                    updatedRequest?.let { req ->
                        batch.set(
                            db.collection("open_requests").document(req.id),
                            openRequestToMap(req)
                        )
                    }
                    updatedStudentProfile?.let { sp ->
                        batch.set(
                            db.collection("student_profiles").document(sp.userId),
                            studentProfileToMap(sp)
                        )
                    }
                }.await()
            }
            result.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = failText("No se pudieron guardar los cambios. Inténtalo de nuevo", err), statusIsError = true)
                }
            }
        }
    }

    private fun requireAdmin(): Boolean {
        val isAdmin = _uiState.value.currentUser?.rol == UserRole.ADMIN
        if (!isAdmin) {
            _uiState.update { it.copy(statusMessage = "Acción restringida al rol Administrador", statusIsError = true) }
        }
        return isAdmin
    }

    fun verifyCoach(userId: String, status: VerificationStatus) {
        if (!requireAdmin()) return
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
        if (!requireAdmin()) return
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
        if (!requireAdmin()) return
        _uiState.update { state ->
            state.copy(
                reports = state.reports.map { if (it.id == reportId) it.copy(estado = "resuelto") else it },
                statusMessage = "Reporte marcado como resuelto"
            )
        }
    }

    fun addCatalogSpecialty(key: String, label: String) {
        if (!requireAdmin()) return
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
        val currentFirebaseUser = auth?.currentUser ?: return
        val uid = currentFirebaseUser.uid
        runCatching {
            val usersSnap = db.collection("users").get().await()
            if (usersSnap.isEmpty) {
                if (BuildConfig.DEBUG) {
                    SeedData.users.forEach { persistUserToFirestore(it) }
                    SeedData.coachProfiles.forEach { persistCoachProfileToFirestore(it) }
                    SeedData.studentProfiles.forEach { persistStudentProfileToFirestore(it) }
                    SeedData.openRequests.forEach { persistOpenRequestToFirestore(it) }
                    SeedData.connectionProposals.forEach { persistProposalToFirestore(it) }
                }
                _uiState.update { it.copy(firebaseSynced = true) }
                return@runCatching
            }

            val remoteUsers = usersSnap.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val nombre = doc.getString("nombre") ?: return@mapNotNull null
                val email = doc.getString("email") ?: return@mapNotNull null
                val rolKey = doc.getString("rol") ?: UserRole.ALUMNO.key
                val verKey = doc.getString("estado_verificacion") ?: VerificationStatus.PENDIENTE.key
                @Suppress("UNCHECKED_CAST")
                val locMap = doc.get("ubicacion_base") as? Map<String, Any?>
                User(
                    id = id,
                    nombre = nombre,
                    email = email,
                    telefonoContacto = doc.getString("telefono_contacto").orEmpty(),
                    rol = UserRole.entries.firstOrNull { it.key == rolKey } ?: UserRole.ALUMNO,
                    estadoVerificacion = VerificationStatus.entries.firstOrNull { it.key == verKey } ?: VerificationStatus.PENDIENTE,
                    ubicacionBase = GeoLocation(
                        latitud = (locMap?.get("latitud") as? Number)?.toDouble() ?: 6.2442,
                        longitud = (locMap?.get("longitud") as? Number)?.toDouble() ?: -75.5812,
                        barrio = locMap?.get("barrio") as? String ?: "El Poblado",
                        ciudad = locMap?.get("ciudad") as? String ?: "Medellín"
                    ),
                    fechaRegistro = doc.getLong("fecha_registro") ?: (System.currentTimeMillis() / 1000L),
                    activo = doc.getBoolean("activo") ?: true,
                    pesoKg = (doc.getDouble("peso_kg") ?: 70.0).toFloat(),
                    estaturaCm = (doc.getLong("estatura_cm") ?: 170L).toInt(),
                    edad = (doc.getLong("edad") ?: 25L).toInt(),
                    generoCuerpo = doc.getString("genero_cuerpo") ?: "neutro",
                    perfilCompletado = doc.getBoolean("perfil_completado") ?: false
                )
            }

            val coachProfilesSnap = db.collection("coach_profiles").get().await()
            val remoteCoachProfiles = coachProfilesSnap.documents.mapNotNull { doc ->
                val userId = doc.getString("user_id") ?: doc.id
                @Suppress("UNCHECKED_CAST")
                val tarifasMap = doc.get("tarifas") as? Map<String, Any?>
                @Suppress("UNCHECKED_CAST")
                val descMap = doc.get("descuento_activo") as? Map<String, Any?>
                @Suppress("UNCHECKED_CAST")
                val specs = (doc.get("especialidades") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                @Suppress("UNCHECKED_CAST")
                val zones = (doc.get("zonas_cobertura") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                @Suppress("UNCHECKED_CAST")
                val mods = (doc.get("modalidades") as? List<*>)
                    ?.mapNotNull { key -> TrainingModality.fromKey(key as? String) }
                    ?.ifEmpty { listOf(TrainingModality.PRESENCIAL) }
                    ?: listOf(TrainingModality.PRESENCIAL)
                val descType = DiscountType.fromKey(descMap?.get("tipo") as? String)
                userId to CoachProfile(
                    userId = userId,
                    especialidades = specs,
                    anosExperiencia = (doc.getLong("anos_experiencia") ?: 1L).toInt(),
                    nivelTrayectoria = CoachTrajectory.fromKey(doc.getString("nivel_trayectoria")),
                    metodologia = doc.getString("metodologia").orEmpty(),
                    direccionReferencia = doc.getString("direccion_referencia").orEmpty(),
                    zonasCobertura = zones,
                    modalidades = mods,
                    tarifas = CoachRates(
                        sesionPresencialCop = (tarifasMap?.get("sesion_presencial_cop") as? Number)?.toInt() ?: 60000,
                        paqueteMensualCop = (tarifasMap?.get("paquete_mensual_cop") as? Number)?.toInt() ?: 550000,
                        asesoriaVirtualCop = (tarifasMap?.get("asesoria_virtual_cop") as? Number)?.toInt() ?: 40000
                    ),
                    descuentoActivo = ActiveDiscount(
                        habilitado = descMap?.get("habilitado") as? Boolean ?: false,
                        tipo = descType,
                        valor = (descMap?.get("valor") as? Number)?.toDouble() ?: 0.0,
                        condiciones = descMap?.get("condiciones") as? String ?: "",
                        vigenciaFin = (descMap?.get("vigencia_fin") as? Number)?.toLong() ?: 0L
                    )
                )
            }.toMap()

            val studentProfilesSnap = db.collection("student_profiles").get().await()
            val remoteStudentProfiles = studentProfilesSnap.documents.mapNotNull { doc ->
                val userId = doc.getString("user_id") ?: doc.id
                @Suppress("UNCHECKED_CAST")
                val specs = (doc.get("especialidades_interes") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                @Suppress("UNCHECKED_CAST")
                val zones = (doc.get("zonas_preferidas") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                userId to StudentProfile(
                    userId = userId,
                    objetivo = doc.getString("objetivo") ?: "hipertrofia",
                    especialidadesInteres = specs,
                    nivelExperiencia = StudentLevel.fromKey(doc.getString("nivel_experiencia")),
                    zonasPreferidas = zones,
                    presupuestoMaxCop = (doc.getLong("presupuesto_max_cop") ?: 60000L).toInt(),
                    modalidadPreferida = TrainingModality.fromKey(doc.getString("modalidad_preferida")),
                    tieneCoachActivo = doc.getBoolean("tiene_coach_activo") ?: false
                )
            }.toMap()

            val openRequestsSnap = db.collection("open_requests").get().await()
            val remoteRequests = openRequestsSnap.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val modKey = doc.getString("modalidad") ?: TrainingModality.PRESENCIAL.key
                val statusKey = doc.getString("estado") ?: OpenRequestStatus.ABIERTA.key
                OpenRequest(
                    id = id,
                    alumnoId = doc.getString("alumno_id") ?: return@mapNotNull null,
                    alumnoNombre = doc.getString("alumno_nombre").orEmpty(),
                    objetivo = doc.getString("objetivo") ?: "hipertrofia",
                    especialidad = doc.getString("especialidad") ?: "hipertrofia",
                    zona = doc.getString("zona").orEmpty(),
                    horario = doc.getString("horario").orEmpty(),
                    presupuestoCop = (doc.getLong("presupuesto_cop") ?: 0L).toInt(),
                    modalidad = TrainingModality.entries.firstOrNull { it.key == modKey } ?: TrainingModality.PRESENCIAL,
                    descripcion = doc.getString("descripcion").orEmpty(),
                    estado = OpenRequestStatus.entries.firstOrNull { it.key == statusKey } ?: OpenRequestStatus.ABIERTA
                )
            }

            val isAdminClaim = runCatching {
                currentFirebaseUser.getIdToken(false).await().claims["admin"] == true
            }.getOrDefault(false)
            val proposalDocs = if (isAdminClaim) {
                db.collection("connection_proposals").get().await().documents
            } else {
                val sent = db.collection("connection_proposals")
                    .whereEqualTo("emisor_id", uid)
                    .get().await().documents
                val received = db.collection("connection_proposals")
                    .whereEqualTo("receptor_id", uid)
                    .get().await().documents
                (sent + received).distinctBy { it.id }
            }
            val remoteProposals = proposalDocs.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val typeKey = doc.getString("tipo") ?: ProposalType.ALUMNO_A_COACH.key
                val statusKey = doc.getString("estado") ?: ProposalStatus.PENDIENTE.key
                ConnectionProposal(
                    id = id,
                    emisorId = doc.getString("emisor_id") ?: return@mapNotNull null,
                    emisorNombre = doc.getString("emisor_nombre").orEmpty(),
                    receptorId = doc.getString("receptor_id") ?: return@mapNotNull null,
                    receptorNombre = doc.getString("receptor_nombre").orEmpty(),
                    tipo = ProposalType.entries.firstOrNull { it.key == typeKey } ?: ProposalType.ALUMNO_A_COACH,
                    solicitudOrigenId = doc.getString("solicitud_origen_id"),
                    mensaje = doc.getString("mensaje").orEmpty(),
                    ofertaTarifaCop = (doc.getLong("oferta_tarifa_cop") ?: 0L).toInt(),
                    descuentoOfrecido = doc.getString("descuento_ofrecido").orEmpty(),
                    horarioPropuesto = doc.getString("horario_propuesto").orEmpty(),
                    estado = ProposalStatus.entries.firstOrNull { it.key == statusKey } ?: ProposalStatus.PENDIENTE
                )
            }

            _uiState.update { state ->
                state.copy(
                    users = if (remoteUsers.isNotEmpty()) remoteUsers else state.users,
                    coachProfiles = if (remoteCoachProfiles.isNotEmpty()) remoteCoachProfiles else state.coachProfiles,
                    studentProfiles = if (remoteStudentProfiles.isNotEmpty()) remoteStudentProfiles else state.studentProfiles,
                    openRequests = if (remoteRequests.isNotEmpty()) remoteRequests else state.openRequests,
                    proposals = if (remoteProposals.isNotEmpty()) remoteProposals else state.proposals,
                    firebaseSynced = true
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    firebaseSynced = false,
                    statusMessage = failText("Sin conexión: puede que no veas los datos más recientes", err),
                    statusIsError = true
                )
            }
        }
    }

    private suspend fun persistUserToFirestore(user: User) {
        val db = activeFirestore() ?: return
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
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = failText("No se pudo guardar el usuario. Revisa tu conexión e inténtalo de nuevo", err), statusIsError = true)
            }
        }
    }

    private suspend fun persistCoachProfileToFirestore(profile: CoachProfile) {
        val db = activeFirestore() ?: return
        runCatching {
            val data = mapOf(
                "user_id" to profile.userId,
                "especialidades" to profile.especialidades,
                "anos_experiencia" to profile.anosExperiencia,
                "nivel_trayectoria" to profile.nivelTrayectoria.key,
                "metodologia" to profile.metodologia,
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
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = failText("No se pudo guardar el perfil de coach. Revisa tu conexión e inténtalo de nuevo", err), statusIsError = true)
            }
        }
    }

    private fun studentProfileToMap(profile: StudentProfile): Map<String, Any?> = mapOf(
        "user_id" to profile.userId,
        "objetivo" to profile.objetivo,
        "especialidades_interes" to profile.especialidadesInteres,
        "nivel_experiencia" to profile.nivelExperiencia.key,
        "zonas_preferidas" to profile.zonasPreferidas,
        "presupuesto_max_cop" to profile.presupuestoMaxCop,
        "modalidad_preferida" to profile.modalidadPreferida.key,
        "tiene_coach_activo" to profile.tieneCoachActivo
    )

    private suspend fun persistStudentProfileToFirestore(profile: StudentProfile) {
        val db = activeFirestore() ?: return
        runCatching {
            db.collection("student_profiles").document(profile.userId).set(studentProfileToMap(profile)).await()
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = failText("No se pudo guardar el perfil de alumno. Revisa tu conexión e inténtalo de nuevo", err), statusIsError = true)
            }
        }
    }

    private fun openRequestToMap(req: OpenRequest): Map<String, Any?> = mapOf(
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

    private suspend fun persistOpenRequestToFirestore(req: OpenRequest) {
        val db = activeFirestore() ?: return
        runCatching {
            db.collection("open_requests").document(req.id).set(openRequestToMap(req)).await()
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = failText("No se pudo publicar la solicitud. Revisa tu conexión e inténtalo de nuevo", err), statusIsError = true)
            }
        }
    }

    private fun proposalToMap(prop: ConnectionProposal): Map<String, Any?> = mapOf(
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

    private suspend fun persistProposalToFirestore(prop: ConnectionProposal) {
        val db = activeFirestore() ?: return
        runCatching {
            db.collection("connection_proposals").document(prop.id).set(proposalToMap(prop)).await()
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusMessage = failText("No se pudo enviar la propuesta. Revisa tu conexión e inténtalo de nuevo", err), statusIsError = true)
            }
        }
    }
}
