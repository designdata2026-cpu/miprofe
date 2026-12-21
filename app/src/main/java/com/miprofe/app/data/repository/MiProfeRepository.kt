package com.miprofe.app.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.miprofe.app.BuildConfig
import com.miprofe.app.data.remote.FirestoreMappers
import com.miprofe.app.data.remote.FirestoreMappers.Collections
import com.miprofe.app.data.remote.snapshotFlow
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.SeedData
import com.miprofe.app.domain.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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
    /** true mientras hay sesión de Firebase pero todavía no llegó el documento del usuario. */
    val sessionRestoring: Boolean = false,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false
)

/**
 * Fuente única del estado de la app.
 *
 * Vive en [com.miprofe.app.AppContainer] (un solo objeto por proceso), así que un
 * cambio de configuración (rotar, modo oscuro del sistema) ya no cierra la sesión.
 *
 * La sesión sale de Firebase Auth: al abrir la app con una sesión guardada se
 * restaura sola, y mientras hay sesión se escuchan las colecciones en tiempo real.
 */
class MiProfeRepository(
    private val auth: FirebaseAuth?,
    private val firestore: FirebaseFirestore?,
    private val scope: CoroutineScope
) {

    private val _uiState = MutableStateFlow(
        MiProfeUiState(sessionRestoring = auth?.currentUser != null)
    )
    val uiState: StateFlow<MiProfeUiState> = _uiState.asStateFlow()

    /** uid de Firebase cuyos listeners están activos. */
    private var sessionUid: String? = null
    private var listenersJob: Job? = null
    private var seedAttempted = false

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        onAuthChanged(firebaseAuth.currentUser?.uid)
    }

    init {
        auth?.addAuthStateListener(authListener)
    }

    // En modo Demo DEBUG no hay sesión de Firebase Auth; evitar escrituras que disparan PERMISSION_DENIED.
    private fun activeFirestore(): FirebaseFirestore? =
        if (auth?.currentUser != null) firestore else null

    /** ID generado por Firestore (sin colisiones); en modo demo un UUID completo. */
    private fun newDocId(collection: String): String =
        firestore?.collection(collection)?.document()?.id ?: UUID.randomUUID().toString()

    // En producción el usuario no ve mensajes técnicos del backend; en debug se añade el detalle.
    private fun failText(text: String, err: Throwable): String =
        if (BuildConfig.DEBUG) "$text (${err.localizedMessage})" else text

    private fun signedOutState(): MiProfeUiState =
        MiProfeUiState(especialidadesCatalog = _uiState.value.especialidadesCatalog)

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null, statusIsError = false) }
    }

    // ---------------------------------------------------------------------
    // Sesión
    // ---------------------------------------------------------------------

    private fun onAuthChanged(uid: String?) {
        if (uid == sessionUid) {
            if (uid == null) _uiState.update { it.copy(sessionRestoring = false) }
            return
        }
        listenersJob?.cancel()
        listenersJob = null

        if (uid == null) {
            val hadSession = sessionUid != null
            sessionUid = null
            if (hadSession) {
                _uiState.value = signedOutState()
            } else {
                _uiState.update { it.copy(sessionRestoring = false) }
            }
            return
        }

        sessionUid = uid
        _uiState.update { it.copy(sessionRestoring = it.currentUser?.id != uid) }
        listenersJob = scope.launch { listenToFirestore(uid) }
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
                sessionRestoring = false,
                statusMessage = null
            )
        }
    }

    fun signOut() {
        runCatching { auth?.signOut() }
        listenersJob?.cancel()
        listenersJob = null
        sessionUid = null
        _uiState.value = signedOutState()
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
            // Sin teléfono inventado: si no lo da, queda vacío y la UI lo pide más adelante.
            telefonoContacto = telefono.trim(),
            rol = rol,
            estadoVerificacion = if (rol == UserRole.COACH) VerificationStatus.PENDIENTE else VerificationStatus.VERIFICADO,
            ubicacionBase = ubicacion,
            activo = true,
            perfilCompletado = false
        )

        val newCoach = if (rol == UserRole.COACH) CoachProfile(
            userId = newUser.id,
            especialidades = listOf("hipertrofia"),
            zonasCobertura = listOf(ubicacion.barrio),
            disponibilidadHoraria = listOf(DaySchedule("LUN", listOf("17:00-21:00")))
        ) else null
        val newStudent = if (rol == UserRole.ALUMNO) StudentProfile(
            userId = newUser.id,
            objetivo = "hipertrofia",
            especialidadesInteres = listOf("hipertrofia"),
            zonasPreferidas = listOf(ubicacion.barrio),
            horariosDisponibles = listOf(StudentSchedule("LUN", "17:00-21:00"))
        ) else null

        _uiState.update { state ->
            state.copy(
                currentUser = newUser,
                users = state.users.filterNot { it.id == newUser.id } + newUser,
                coachProfiles = if (newCoach != null) state.coachProfiles + (newUser.id to newCoach) else state.coachProfiles,
                studentProfiles = if (newStudent != null) state.studentProfiles + (newUser.id to newStudent) else state.studentProfiles,
                sessionRestoring = false,
                statusMessage = "Cuenta creada. Completa tu perfil para entrar"
            )
        }

        scope.launch {
            persistUserToFirestore(newUser)
            newCoach?.let { persistCoachProfileToFirestore(it) }
            newStudent?.let { persistStudentProfileToFirestore(it) }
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
        val db = firestore
            ?: return Result.failure(IllegalStateException("Firestore no está disponible."))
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

        // Solo el documento propio: el resto llega por los listeners.
        val userResult = runCatching {
            db.collection(Collections.USERS).document(uid).get().await()
        }
        val matched = userResult.getOrNull()?.let { FirestoreMappers.userFrom(it) }
        return if (matched != null) {
            _uiState.update { state ->
                state.copy(
                    currentUser = matched,
                    users = state.users.filterNot { it.id == matched.id } + matched,
                    sessionRestoring = false,
                    statusMessage = null
                )
            }
            Result.success(matched)
        } else {
            runCatching { firebaseAuth.signOut() }
            Result.failure(
                userResult.exceptionOrNull()
                    ?: IllegalStateException("Perfil no encontrado para esta cuenta en Firestore.")
            )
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
            id = newDocId(Collections.OPEN_REQUESTS),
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
                openRequests = listOf(req) + state.openRequests.filterNot { it.id == req.id },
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
        if (receptorId == current.id) return
        val proposal = ConnectionProposal(
            id = newDocId(Collections.PROPOSALS),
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
                proposals = listOf(proposal) + state.proposals.filterNot { it.id == proposal.id },
                statusMessage = "Propuesta enviada a $receptorNombre"
            )
        }
        scope.launch { persistProposalToFirestore(proposal) }
    }

    /**
     * Acepta o rechaza una propuesta recibida.
     *
     * En Firestore solo se tocan documentos que el usuario actual puede escribir:
     * el estado de la propuesta, su propia solicitud y su propio perfil de alumno.
     * Antes el batch escribía el perfil del alumno aunque aceptara el coach, las reglas
     * lo negaban y se perdía todo el batch. Ahora, cuando acepta el coach, la app del
     * alumno cierra su solicitud y marca su perfil al ver la propuesta aceptada
     * (ver [reconcileAcceptedProposals]).
     */
    fun respondToProposal(proposalId: String, accept: Boolean) {
        val state = _uiState.value
        val me = state.currentUser ?: return
        val original = state.proposals.firstOrNull { it.id == proposalId } ?: return
        if (original.receptorId != me.id || original.estado != ProposalStatus.PENDIENTE) {
            _uiState.update { it.copy(statusMessage = "Esta propuesta ya no se puede responder", statusIsError = true) }
            return
        }

        val newStatus = if (accept) ProposalStatus.ACEPTADA else ProposalStatus.RECHAZADA
        val studentId = if (original.tipo == ProposalType.COACH_A_ALUMNO) original.receptorId else original.emisorId
        val requestToClose = if (accept) {
            original.solicitudOrigenId?.let { reqId ->
                state.openRequests.firstOrNull { it.id == reqId && it.estado == OpenRequestStatus.ABIERTA }
            }
        } else null
        val myRequestToClose = requestToClose?.takeIf { it.alumnoId == me.id }
        val markMeAsStudentWithCoach = accept && studentId == me.id &&
            state.studentProfiles[me.id]?.tieneCoachActivo == false

        _uiState.update { s ->
            s.copy(
                proposals = s.proposals.map { if (it.id == proposalId) it.copy(estado = newStatus) else it },
                openRequests = if (requestToClose != null) {
                    s.openRequests.map { if (it.id == requestToClose.id) it.copy(estado = OpenRequestStatus.CERRADA) else it }
                } else s.openRequests,
                studentProfiles = if (accept) {
                    s.studentProfiles[studentId]?.let { sp -> s.studentProfiles + (studentId to sp.copy(tieneCoachActivo = true)) }
                        ?: s.studentProfiles
                } else s.studentProfiles,
                statusMessage = if (accept) "Propuesta aceptada. Datos de contacto desbloqueados." else "Propuesta rechazada."
            )
        }

        val db = activeFirestore() ?: return
        scope.launch {
            val result = runCatching {
                db.runBatch { batch ->
                    batch.update(
                        db.collection(Collections.PROPOSALS).document(original.id),
                        "estado", newStatus.key
                    )
                    myRequestToClose?.let { req ->
                        batch.update(
                            db.collection(Collections.OPEN_REQUESTS).document(req.id),
                            "estado", OpenRequestStatus.CERRADA.key
                        )
                    }
                    if (markMeAsStudentWithCoach) {
                        batch.update(
                            db.collection(Collections.STUDENT_PROFILES).document(me.id),
                            "tiene_coach_activo", true
                        )
                    }
                }.await()
            }
            result.onFailure { err ->
                // El listener no vuelve a emitir por un cambio local que falló: revertir a mano.
                _uiState.update { s ->
                    s.copy(
                        proposals = s.proposals.map { if (it.id == original.id) original else it },
                        statusMessage = failText("No se pudieron guardar los cambios. Inténtalo de nuevo", err),
                        statusIsError = true
                    )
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

    // ---------------------------------------------------------------------
    // Sincronización en tiempo real
    // ---------------------------------------------------------------------

    private suspend fun listenToFirestore(uid: String) {
        val db = firestore
        if (db == null) {
            _uiState.update { it.copy(sessionRestoring = false) }
            return
        }
        coroutineScope { startListeners(db, uid) }
    }

    private fun CoroutineScope.startListeners(db: FirebaseFirestore, uid: String) {
        // Si no hay red ni caché, no dejar la pantalla de carga para siempre.
        launch {
            delay(SESSION_RESTORE_TIMEOUT_MS)
            _uiState.update { it.copy(sessionRestoring = false) }
        }

        launch {
            observe(uid, db.collection(Collections.USERS).snapshotFlow()) { onUsersSnapshot(uid, it) }
        }
        launch {
            observe(uid, db.collection(Collections.COACH_PROFILES).snapshotFlow()) { snap ->
                val remote = snap.documents.associate { doc ->
                    val profile = FirestoreMappers.coachProfileFrom(doc)
                    profile.userId to profile
                }
                _uiState.update { it.copy(coachProfiles = keepSeedIfEmpty(remote, it.coachProfiles)) }
            }
        }
        launch {
            observe(uid, db.collection(Collections.STUDENT_PROFILES).snapshotFlow()) { snap ->
                val remote = snap.documents.associate { doc ->
                    val profile = FirestoreMappers.studentProfileFrom(doc)
                    profile.userId to profile
                }
                _uiState.update { it.copy(studentProfiles = keepSeedIfEmpty(remote, it.studentProfiles)) }
                reconcileAcceptedProposals(uid)
            }
        }
        launch {
            observe(uid, db.collection(Collections.OPEN_REQUESTS).snapshotFlow()) { snap ->
                val remote = snap.documents
                    .mapNotNull { FirestoreMappers.openRequestFrom(it) }
                    .sortedByDescending { it.fechaCreacion }
                _uiState.update { it.copy(openRequests = keepSeedIfEmpty(remote, it.openRequests)) }
                reconcileAcceptedProposals(uid)
            }
        }
        launch {
            val isAdminClaim = runCatching {
                auth?.currentUser?.getIdToken(false)?.await()?.claims?.get("admin") == true
            }.getOrDefault(false)
            val proposals = db.collection(Collections.PROPOSALS)
            val docsFlow: Flow<List<DocumentSnapshot>> = if (isAdminClaim) {
                proposals.snapshotFlow().map { it.documents }
            } else {
                combine(
                    proposals.whereEqualTo("emisor_id", uid).snapshotFlow(),
                    proposals.whereEqualTo("receptor_id", uid).snapshotFlow()
                ) { sent, received ->
                    (sent.documents + received.documents).distinctBy { it.id }
                }
            }
            observe(uid, docsFlow) { docs ->
                val remote = docs
                    .mapNotNull { FirestoreMappers.proposalFrom(it) }
                    .sortedByDescending { it.fechaCreacion }
                _uiState.update { it.copy(proposals = keepSeedIfEmpty(remote, it.proposals)) }
                reconcileAcceptedProposals(uid)
            }
        }
    }

    private suspend fun <T> observe(uid: String, flow: Flow<T>, onEach: (T) -> Unit) {
        try {
            flow.collect { value -> onEach(value) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Al cerrar sesión los listeners pueden fallar con PERMISSION_DENIED antes de cancelarse.
            if (auth?.currentUser?.uid != uid) return
            _uiState.update {
                it.copy(
                    firebaseSynced = false,
                    sessionRestoring = false,
                    statusMessage = failText("Sin conexión: puede que no veas los datos más recientes", e),
                    statusIsError = true
                )
            }
        }
    }

    private fun onUsersSnapshot(uid: String, snap: QuerySnapshot) {
        if (snap.isEmpty && !snap.metadata.isFromCache && BuildConfig.DEBUG && !seedAttempted) {
            seedAttempted = true
            scope.launch { seedFirestoreForDebug() }
        }
        val remote = snap.documents.mapNotNull { FirestoreMappers.userFrom(it) }
        _uiState.update { state ->
            val me = remote.firstOrNull { it.id == uid }
                // Registro recién hecho: el documento aún no llegó, conservar el usuario local.
                ?: state.currentUser?.takeIf { it.id == uid }
            state.copy(
                users = keepSeedIfEmpty(remote, state.users),
                currentUser = me,
                // Desde caché vacía todavía puede llegar el servidor: seguir esperando.
                sessionRestoring = me == null && snap.metadata.isFromCache,
                firebaseSynced = !snap.metadata.isFromCache
            )
        }
    }

    /** En debug se conservan los datos semilla si Firestore está vacío. */
    private fun <T> keepSeedIfEmpty(remote: List<T>, current: List<T>): List<T> =
        if (remote.isEmpty() && BuildConfig.DEBUG) current else remote

    private fun <K, V> keepSeedIfEmpty(remote: Map<K, V>, current: Map<K, V>): Map<K, V> =
        if (remote.isEmpty() && BuildConfig.DEBUG) current else remote

    /**
     * Si al alumno le aceptaron una propuesta (por ejemplo la aceptó el coach),
     * cierra su solicitud de origen y marca su perfil con coach activo.
     * Lo hace la app del alumno porque las reglas solo le dejan escribir sus documentos.
     */
    private fun reconcileAcceptedProposals(uid: String) {
        val state = _uiState.value
        val me = state.currentUser ?: return
        if (me.id != uid || me.rol != UserRole.ALUMNO) return
        val db = activeFirestore() ?: return

        val accepted = state.proposals.filter {
            it.estado == ProposalStatus.ACEPTADA && (it.emisorId == uid || it.receptorId == uid)
        }
        if (accepted.isEmpty()) return

        val myProfile = state.studentProfiles[uid]
        val needsFlag = myProfile != null && !myProfile.tieneCoachActivo
        val requestsToClose = accepted.mapNotNull { it.solicitudOrigenId }.distinct().filter { reqId ->
            state.openRequests.any { it.id == reqId && it.alumnoId == uid && it.estado == OpenRequestStatus.ABIERTA }
        }
        if (!needsFlag && requestsToClose.isEmpty()) return

        scope.launch {
            runCatching {
                db.runBatch { batch ->
                    if (needsFlag) {
                        batch.update(db.collection(Collections.STUDENT_PROFILES).document(uid), "tiene_coach_activo", true)
                    }
                    requestsToClose.forEach { reqId ->
                        batch.update(db.collection(Collections.OPEN_REQUESTS).document(reqId), "estado", OpenRequestStatus.CERRADA.key)
                    }
                }.await()
            }
        }
    }

    private suspend fun seedFirestoreForDebug() {
        val db = activeFirestore() ?: return
        // Las reglas solo dejan escribir documentos propios, así que esto solo funciona
        // contra el emulador o con reglas abiertas. Los fallos se ignoran en silencio.
        runCatching {
            db.runBatch { batch ->
                SeedData.users.forEach { batch.set(db.collection(Collections.USERS).document(it.id), FirestoreMappers.userToMap(it)) }
                SeedData.coachProfiles.forEach { batch.set(db.collection(Collections.COACH_PROFILES).document(it.userId), FirestoreMappers.coachProfileToMap(it)) }
                SeedData.studentProfiles.forEach { batch.set(db.collection(Collections.STUDENT_PROFILES).document(it.userId), FirestoreMappers.studentProfileToMap(it)) }
                SeedData.openRequests.forEach { batch.set(db.collection(Collections.OPEN_REQUESTS).document(it.id), FirestoreMappers.openRequestToMap(it)) }
                SeedData.connectionProposals.forEach { batch.set(db.collection(Collections.PROPOSALS).document(it.id), FirestoreMappers.proposalToMap(it)) }
            }.await()
        }
    }

    // ---------------------------------------------------------------------
    // Escrituras
    // ---------------------------------------------------------------------

    private suspend fun persist(
        collection: String,
        docId: String,
        data: Map<String, Any?>,
        errorText: String
    ) {
        val db = activeFirestore() ?: return
        runCatching {
            // merge: no borra campos que la app no maneja (p. ej. valoraciones escritas por el backend).
            db.collection(collection).document(docId).set(data, SetOptions.merge()).await()
        }.onFailure { err ->
            _uiState.update { it.copy(statusMessage = failText(errorText, err), statusIsError = true) }
        }
    }

    private suspend fun persistUserToFirestore(user: User) = persist(
        Collections.USERS, user.id, FirestoreMappers.userToMap(user),
        "No se pudo guardar el usuario. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistCoachProfileToFirestore(profile: CoachProfile) = persist(
        Collections.COACH_PROFILES, profile.userId, FirestoreMappers.coachProfileToMap(profile),
        "No se pudo guardar el perfil de coach. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistStudentProfileToFirestore(profile: StudentProfile) = persist(
        Collections.STUDENT_PROFILES, profile.userId, FirestoreMappers.studentProfileToMap(profile),
        "No se pudo guardar el perfil de alumno. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistOpenRequestToFirestore(req: OpenRequest) = persist(
        Collections.OPEN_REQUESTS, req.id, FirestoreMappers.openRequestToMap(req),
        "No se pudo publicar la solicitud. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistProposalToFirestore(prop: ConnectionProposal) = persist(
        Collections.PROPOSALS, prop.id, FirestoreMappers.proposalToMap(prop),
        "No se pudo enviar la propuesta. Revisa tu conexión e inténtalo de nuevo"
    )

    private companion object {
        const val SESSION_RESTORE_TIMEOUT_MS = 8_000L
    }
}
