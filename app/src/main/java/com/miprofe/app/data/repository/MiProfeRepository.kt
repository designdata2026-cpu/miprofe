package com.miprofe.app.data.repository

import android.os.Build
import com.miprofe.app.domain.matching.CoachVisibility
import com.miprofe.app.domain.matching.MatchingEngine
import com.miprofe.app.domain.matching.Notices
import com.miprofe.app.domain.matching.Publication
import java.time.LocalDate
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.miprofe.app.BuildConfig
import com.miprofe.app.data.remote.FirestoreMappers
import com.miprofe.app.data.remote.FirestoreMappers.Collections
import com.miprofe.app.data.remote.FirestoreMappers.Private
import com.miprofe.app.data.remote.snapshotFlow
import com.miprofe.app.domain.catalog.BodyMeasures
import com.miprofe.app.domain.catalog.AdminBoard
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.Medida
import com.miprofe.app.domain.catalog.Medidas
import com.miprofe.app.domain.catalog.SeedData
import com.miprofe.app.domain.model.*
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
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
    /** Reportes resueltos que ya se avisaron; null mientras no se lea private/avisos. */
    val reportesVistos: Set<String>? = null,
    /** Claves de los avisos ya vistos; null mientras no se lea private/avisos. */
    val avisosVistos: Set<String>? = null,
    /** Por qué se rechazó la cuenta propia (private/revision). */
    val motivoRechazo: String? = null,
    val objetivosCatalog: List<CatalogItem> = GymCatalogs.objetivosGimnasio,
    val especialidadesCatalog: List<CatalogItem> = GymCatalogs.especialidadesGimnasio,
    val isLoading: Boolean = false,
    val firebaseSynced: Boolean = false,
    /** true mientras hay sesión de Firebase pero todavía no llegó el documento del usuario. */
    val sessionRestoring: Boolean = false,
    val ageStatus: AgeStatus = AgeStatus.UNKNOWN,
    /** Paso guardado de "Tu perfil"; [setupLoaded] evita pintar la pantalla antes de leerlo. */
    val setupProgress: SetupProgress? = null,
    /** Molestias del alumno en sesión; nunca las de otra persona. */
    val health: HealthData? = null,
    /** Medidas con cinta; null mientras no haya permiso ni datos. */
    val bodyMeasures: Medidas? = null,
    val setupLoaded: Boolean = false,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false,
    /** Aún faltan coaches por llegar: "Tus profes sugeridos" no puede calcularse todavía. */
    val coachesLoading: Boolean = false,
    /** Todavía no llegó el primer dato de avisos o de propuestas. */
    val requestsLoading: Boolean = false,
    val studentsLoading: Boolean = false,
    val reportsLoading: Boolean = false,
    val proposalsLoading: Boolean = false,
    /** Textos de config/pildoras; vacío si no cargaron. */
    val pills: List<String> = emptyList()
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
/** OK: el servidor lo confirmó. CAMBIO: ya no es lo que se veía. FALLO: no se pudo guardar. */
enum class ProposalResult { OK, CAMBIO, FALLO }

class MiProfeRepository(
    private val auth: FirebaseAuth?,
    private val firestore: FirebaseFirestore?,
    private val scope: CoroutineScope,
    private val onAccountDeleted: () -> Unit = {}
) {

    private val _uiState = MutableStateFlow(
        MiProfeUiState(sessionRestoring = auth?.currentUser != null)
    )
    val uiState: StateFlow<MiProfeUiState> = _uiState.asStateFlow()

    /** uid de Firebase cuyos listeners están activos. */
    private var sessionUid: String? = null
    private var listenersJob: Job? = null
    private var seedAttempted = false

    /** Lo leído de Firestore sin combinar; [publishUsers] y [publishCoaches] arman el estado. */
    private class SessionCache {
        var users: List<DocumentSnapshot> = emptyList()
        var contact: Map<String, Any?>? = null
        var body: Map<String, Any?>? = null
        var location: Map<String, Any?>? = null
        var bodyKnown = false
        var noticesKnown = false
        /** Si a private/avisos le faltaba avisos_vistos; se decide una sola vez por sesión. */
        var noticesMissing: Boolean? = null
        var noticesCreated = false
        /** Las propuestas propias según el servidor. */
        var proposals: List<ConnectionProposal>? = null
        var underage = false
        val otherContacts = mutableMapOf<String, Map<String, Any?>>()
        val contactTargets = MutableStateFlow(emptySet<String>())
        var linked: Set<String> = emptySet()
        var pendingLinks: Set<String> = emptySet()
        var linksKnown = false
        val linkAttempts = mutableSetOf<String>()
        var coaches: Map<String, CoachProfile>? = null
        var usersArrived = false
        var coachesArrived = false
        var seals: Map<String, List<CoachStudy>> = emptyMap()
    }

    private var cache = SessionCache()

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
        cache = SessionCache()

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
        // En el hilo principal: los listeners comparten [cache], que no admite varios hilos.
        listenersJob = scope.launch(Dispatchers.Main) { listenToFirestore(uid) }
    }

    /** Correo de la sesión de Firebase, solo si es la de [userId] (el modo demo no tiene). */
    fun accountEmail(userId: String): String? = auth?.currentUser?.takeIf { it.uid == userId }?.email

    /** Responde igual exista o no la cuenta: solo falla si no hay red. */
    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Firebase Auth no está disponible."))
        firebaseAuth.setLanguageCode("es")
        val sent = runCatching { firebaseAuth.sendPasswordResetEmail(email.trim()).await() }
        val error = sent.exceptionOrNull()
        return if (error is FirebaseNetworkException) Result.failure(error) else Result.success(Unit)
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
                ageStatus = AgeStatus.OK,
                setupLoaded = true,
                reportesVistos = it.reportesVistos.orEmpty(),
                avisosVistos = it.avisosVistos.orEmpty(),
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
        anioNacimiento: Int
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
            // Sin zona inventada: la elige en "Tu perfil".
            ubicacionBase = GeoLocation(barrio = "", ciudad = ""),
            anioNacimiento = anioNacimiento,
            // Personaje básico: queda así si no lo personaliza.
            generoCuerpo = "masculino",
            avatar = AvatarStyle(),
            activo = true,
            perfilCompletado = false
        )

        // Sin nada puesto: lo llena con lo que responda en "Tu perfil".
        val newCoach = if (rol == UserRole.COACH) CoachProfile(userId = newUser.id, modalidades = emptyList(), borrador = true) else null
        val newStudent = if (rol == UserRole.ALUMNO) StudentProfile(userId = newUser.id) else null

        cache.body = FirestoreMappers.bodyToMap(newUser)
        cache.contact = FirestoreMappers.contactToMap(newUser)
        cache.bodyKnown = true
        cache.noticesKnown = true
        _uiState.update { state ->
            state.copy(
                ageStatus = AgeStatus.OK,
                setupLoaded = true,
                currentUser = newUser,
                users = state.users.filterNot { it.id == newUser.id } + newUser,
                coachProfiles = if (newCoach != null) state.coachProfiles + (newUser.id to newCoach) else state.coachProfiles,
                studentProfiles = if (newStudent != null) state.studentProfiles + (newUser.id to newStudent) else state.studentProfiles,
                sessionRestoring = false,
                statusMessage = "Cuenta creada. Completa tu perfil para entrar"
            )
        }

        // En un solo lote: las reglas leen el año de nacimiento para dejar crear el perfil.
        scope.launch {
            write("No se pudo guardar la cuenta. Revisa tu conexión e inténtalo de nuevo") { db, batch ->
                batch.set(db.userDoc(uid), FirestoreMappers.userToMap(newUser))
                batch.set(db.privateDoc(uid, Private.CONTACT), FirestoreMappers.contactToMap(newUser))
                FirestoreMappers.bodyToMap(newUser)?.let { batch.set(db.privateDoc(uid, Private.BODY), it) }
                newCoach?.let { batch.set(db.collection(Collections.COACH_PROFILES).document(uid), FirestoreMappers.coachProfileToMap(it)) }
                newStudent?.let { batch.set(db.collection(Collections.STUDENT_PROFILES).document(uid), FirestoreMappers.studentProfileToMap(it)) }
            }
        }
        return Result.success(newUser)
    }

    /**
     * "Tu perfil" del coach: todo en un lote y con transacción, así sin red falla en vez de quedar en cola.
     * [profile] es el mismo que se vio en la vista previa.
     */
    suspend fun saveCoachSetup(userId: String, answers: SetupAnswers, profile: CoachProfile, publish: Boolean): Boolean =
        scope.async { saveCoach(userId, answers, profile, publish) }.await()

    private suspend fun saveCoach(userId: String, answers: SetupAnswers, profile: CoachProfile, publish: Boolean): Boolean {
        val before = _uiState.value.currentUser?.takeIf { it.id == userId } ?: return false
        val updated = Publication.user(before, answers)
        val coach = profile.copy(borrador = !publish)
        val db = activeFirestore()
        if (db != null) {
            val exact = !FirestoreMappers.isZoneCenter(updated.ubicacionBase)
            val result = runCatching {
                db.runTransaction<Unit> { tx ->
                    tx.set(db.userDoc(userId), FirestoreMappers.userToMap(updated), SetOptions.merge())
                    tx.set(db.privateDoc(userId, Private.CONTACT), FirestoreMappers.contactToMap(updated))
                    FirestoreMappers.bodyToMap(updated)?.let { tx.set(db.privateDoc(userId, Private.BODY), it) }
                    val location = db.privateDoc(userId, Private.LOCATION)
                    if (exact) tx.set(location, FirestoreMappers.locationToMap(updated.ubicacionBase)) else tx.delete(location)
                    // El permiso se registra la primera vez que se guarda el punto exacto.
                    if (exact && FirestoreMappers.isZoneCenter(before.ubicacionBase)) {
                        tx.set(db.userDoc(userId).collection(Collections.CONSENTS).document(), consentData("ubicacion", true))
                    }
                    tx.set(db.collection(Collections.COACH_PROFILES).document(userId), FirestoreMappers.coachProfileMerge(coach), SetOptions.merge())
                    tx.set(db.privateDoc(userId, Private.ONBOARDING), FirestoreMappers.setupToMap(updated.rol, 6, answers, finished = true))
                    Unit
                }.await()
            }
            result.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = failText("No se pudo guardar tu perfil. Revisa tu conexión e inténtalo de nuevo", err), statusIsError = true)
                }
                return false
            }
        }
        _uiState.update { state ->
            state.copy(
                users = state.users.map { if (it.id == userId) updated else it },
                currentUser = updated,
                coachProfiles = state.coachProfiles + (userId to coach),
                statusMessage = if (publish) "Perfil publicado" else "Perfil guardado sin publicar",
                statusIsError = false
            )
        }
        return true
    }

    /** Se llama al cambiar de paso en "Tu perfil": al volver a abrir sigue en el mismo. */
    fun saveSetupProgress(step: Int, answers: SetupAnswers) {
        val me = _uiState.value.currentUser ?: return
        _uiState.update { it.copy(setupProgress = SetupProgress(step, answers)) }
        scope.launch {
            write("No se pudo guardar el avance. Revisa tu conexión") { db, batch ->
                batch.set(db.privateDoc(me.id, Private.ONBOARDING), FirestoreMappers.setupToMap(me.rol, step, answers, finished = false))
            }
        }
    }

    /** Un "Seguir" del cuestionario: cada respuesta en su sitio y el avance en private/onboarding. */
    fun saveStudentStep(
        user: User,
        profile: StudentProfile,
        fields: Set<String>,
        progress: SetupProgress,
        finished: Boolean
    ) {
        val before = _uiState.value.currentUser?.takeIf { it.id == user.id } ?: return
        _uiState.update { state ->
            state.copy(
                currentUser = user,
                users = state.users.map { if (it.id == user.id) user else it },
                studentProfiles = state.studentProfiles + (user.id to profile),
                setupProgress = progress
            )
        }
        scope.launch {
            if (user != before) persistOwnData(before, user)
            if (fields.isNotEmpty()) {
                persist(
                    Collections.STUDENT_PROFILES, user.id,
                    FirestoreMappers.studentProfileToMap(profile).filterKeys { it in fields || it == "user_id" },
                    "No se pudo guardar tu respuesta. Revisa tu conexión"
                )
            }
            write("No se pudo guardar el avance. Revisa tu conexión") { db, batch ->
                batch.set(db.privateDoc(user.id, Private.ONBOARDING), FirestoreMappers.studentSetupToMap(progress, finished))
            }
        }
    }

    /** Foto, medidas y personaje del alumno: no toca sus respuestas de entrenamiento. */
    fun updateBody(userId: String, answers: SetupAnswers) {
        val before = _uiState.value.currentUser?.takeIf { it.id == userId } ?: return
        val updated = before.copy(
            fotoPerfilUri = answers.fotoPerfilUri,
            pesoKg = answers.pesoKg,
            estaturaCm = answers.estaturaCm,
            generoCuerpo = answers.generoCuerpo,
            avatar = answers.avatar,
            figuraFija = answers.figuraFija
        )
        applyOwn(updated, "Perfil guardado")
        scope.launch { persistOwnData(before, updated) }
    }

    /** El permiso y el dato van en el mismo lote: nunca queda una molestia sin registro. */
    fun saveHealth(data: HealthData) {
        val me = _uiState.value.currentUser ?: return
        // El permiso se registra al darlo, no en cada cambio.
        val first = _uiState.value.health == null
        _uiState.update { it.copy(health = data) }
        scope.launch {
            write("No se pudo guardar. Revisa tu conexión") { db, batch ->
                if (first) batch.set(db.userDoc(me.id).collection(Collections.CONSENTS).document(), consentData("salud", true))
                batch.set(db.privateDoc(me.id, Private.HEALTH), FirestoreMappers.healthToMap(data))
            }
        }
    }

    /** Borra las molestias y retira el permiso. */
    fun removeHealth() {
        val me = _uiState.value.currentUser ?: return
        _uiState.update { it.copy(health = null, statusMessage = "Molestias borradas y permiso retirado") }
        scope.launch {
            write("No se pudo borrar. Revisa tu conexión") { db, batch ->
                batch.delete(db.privateDoc(me.id, Private.HEALTH))
                batch.set(db.userDoc(me.id).collection(Collections.CONSENTS).document(), consentData("salud", false))
            }
        }
    }

    /** Como las molestias: la primera vez, el permiso va en el mismo lote que el dato. */
    fun saveBodyMeasures(values: Map<Medida, Int>) {
        val me = _uiState.value.currentUser ?: return
        val current = _uiState.value.bodyMeasures
        val today = LocalDate.now().toString()
        val data = BodyMeasures.agregar(current.orEmpty(), values, today)
        _uiState.update { it.copy(bodyMeasures = data, statusMessage = "Medidas guardadas", statusIsError = false) }
        scope.launch {
            write("No se pudo guardar. Revisa tu conexión") { db, batch ->
                if (current == null) batch.set(
                    db.userDoc(me.id).collection(Collections.CONSENTS).document(),
                    consentData("medidas_cuerpo", true, MEASURES_TEXT_VERSION)
                )
                // Solo lo nuevo y mezclando: así no se pisa el historial si aún no había cargado.
                val added = BodyMeasures.agregar(emptyMap(), values, today)
                batch.set(db.privateDoc(me.id, Private.MEASURES), FirestoreMappers.measuresToMap(added), SetOptions.merge())
            }
        }
    }

    /** Borra las medidas con cinta y retira el permiso. */
    fun removeBodyMeasures() {
        val me = _uiState.value.currentUser ?: return
        _uiState.update { it.copy(bodyMeasures = null, statusMessage = "Medidas borradas y permiso retirado") }
        scope.launch {
            write("No se pudo borrar. Revisa tu conexión") { db, batch ->
                batch.delete(db.privateDoc(me.id, Private.MEASURES))
                batch.set(
                    db.userDoc(me.id).collection(Collections.CONSENTS).document(),
                    consentData("medidas_cuerpo", false, MEASURES_TEXT_VERSION)
                )
            }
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
        val matched = userResult.getOrNull()?.let { FirestoreMappers.userFrom(it, includeContact = true, includeBody = true) }
        return if (matched != null) {
            _uiState.update { state ->
                state.copy(
                    // Si los listeners ya publicaron la versión con datos privados, no pisarla.
                    currentUser = state.currentUser?.takeIf { it.id == matched.id } ?: matched,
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
        // El sello no cambia por editar: se vuelve a calcular contra la copia del admin.
        val sealed = if (cache.coaches != null) profile.withSeals(cache.seals[profile.userId]) else profile
        saveLocation(profile.userId, updatedLocation) {
            it.copy(coachProfiles = it.coachProfiles + (profile.userId to sealed), statusMessage = "Perfil de coach actualizado")
        }
        scope.launch { persistCoachProfileToFirestore(profile) }
    }

    fun updateStudentProfile(profile: StudentProfile, updatedLocation: GeoLocation? = null) {
        saveLocation(profile.userId, updatedLocation) {
            it.copy(studentProfiles = it.studentProfiles + (profile.userId to profile), statusMessage = "Perfil de alumno actualizado")
        }
        scope.launch { persistStudentProfileToFirestore(profile) }
    }

    private fun saveLocation(userId: String, location: GeoLocation?, change: (MiProfeUiState) -> MiProfeUiState) {
        val before = _uiState.value.currentUser?.takeIf { it.id == userId } ?: return
        val updated = if (location != null) before.copy(ubicacionBase = location) else before
        _uiState.update { state ->
            change(state.copy(users = state.users.map { if (it.id == userId) updated else it }, currentUser = updated))
        }
        if (updated != before) scope.launch { persistOwnData(before, updated) }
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

    fun updateOpenRequest(request: OpenRequest) = saveOwnRequest(request, "Aviso actualizado")

    fun closeOpenRequest(requestId: String) {
        val request = _uiState.value.openRequests.firstOrNull { it.id == requestId } ?: return
        saveOwnRequest(request.copy(estado = OpenRequestStatus.CERRADA), "Aviso cerrado")
    }

    private fun saveOwnRequest(request: OpenRequest, message: String) {
        if (request.alumnoId != _uiState.value.currentUser?.id) return
        _uiState.update { state ->
            state.copy(
                openRequests = state.openRequests.map { if (it.id == request.id) request else it },
                statusMessage = message
            )
        }
        scope.launch { persistOpenRequestToFirestore(request) }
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
        val canSend = CoachVisibility.canSendProposals(current, _uiState.value.coachProfiles[current.id])
        if (!canSend || _uiState.value.users.any { it.id == receptorId && it.sinPropuestas }) {
            // En pausa o rechazado, publicar no arregla nada: no se le pide.
            val why = if (!canSend && !current.sinPropuestas) "Publica tu perfil para enviar propuestas"
            else "Ahora no se puede enviar esa propuesta"
            _uiState.update { it.copy(statusMessage = why, statusIsError = true) }
            return
        }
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
            estado = ProposalStatus.PENDIENTE,
            claseDiagnostica = _uiState.value
                .coachProfiles[if (tipo == ProposalType.ALUMNO_A_COACH) receptorId else current.id]?.ofertaInicial
        )
        _uiState.update { state ->
            state.copy(
                proposals = listOf(proposal) + state.proposals.filterNot { it.id == proposal.id },
                statusMessage = "Propuesta enviada a $receptorNombre"
            )
        }
        scope.launch { persistProposalToFirestore(proposal) }
    }

    fun rejectProposal(proposalId: String) {
        val original = answerable(proposalId) ?: return
        fun setLocal(proposal: ConnectionProposal) = _uiState.update { s ->
            s.copy(proposals = s.proposals.map { if (it.id == proposalId) proposal else it })
        }
        setLocal(original.copy(estado = ProposalStatus.RECHAZADA))
        val db = activeFirestore() ?: return
        // La escritura queda encolada ya, aunque enseguida se cierre la sesión.
        val write = db.collection(Collections.PROPOSALS).document(proposalId)
            .update("estado", ProposalStatus.RECHAZADA.key)
        scope.launch {
            runCatching { write.await() }.onFailure { err ->
                setLocal(original)
                _uiState.update {
                    it.copy(statusMessage = failText("No se pudo rechazar. La propuesta sigue pendiente", err), statusIsError = true)
                }
            }
        }
    }

    /**
     * Acepta la propuesta tal como se vio en [seen] y solo da OK cuando el servidor lo confirma.
     * Va en una transacción: sin red falla en vez de quedar en cola y aplicarse después.
     *
     * Solo se tocan documentos que el usuario actual puede escribir: el estado de la propuesta,
     * el vínculo, su propia solicitud y su propio perfil de alumno. Cuando acepta el coach, la app
     * del alumno hace lo suyo al ver la propuesta aceptada (ver [reconcileAcceptedProposals]).
     */
    suspend fun acceptProposal(seen: ConnectionProposal): ProposalResult = scope.async { accept(seen) }.await()

    /** Cambia precio u horario y le pasa el turno a la otra persona. Una vez por persona. */
    suspend fun counterProposal(seen: ConnectionProposal, priceCop: Int, schedule: String): ProposalResult =
        scope.async { counter(seen, priceCop, schedule) }.await()

    /**
     * "Ya no entrenamos": cierra todas las aceptadas con esa persona y borra el vínculo, que es lo que
     * abre el contacto. Solo devuelve true cuando el servidor lo confirma.
     */
    suspend fun endTraining(otherId: String): Boolean = scope.async { end(otherId) }.await()

    private suspend fun end(otherId: String): Boolean {
        val me = _uiState.value.currentUser ?: return false
        val mine = _uiState.value.proposals.filter { it.activa && it.otherId(me.id) == otherId }
        val first = mine.firstOrNull() ?: return true
        val studentId = if (first.tipo == ProposalType.COACH_A_ALUMNO) first.receptorId else first.emisorId
        val coachId = first.otherId(studentId)

        val db = activeFirestore()
        if (db != null) {
            val result = runCatching {
                db.runTransaction<Unit> { tx ->
                    val open = mine.map { db.collection(Collections.PROPOSALS).document(it.id) }
                        .filter { tx.get(it).getString("terminada_por") == null }
                    open.forEach {
                        tx.update(it, mapOf("terminada_por" to me.id, "terminada_en" to FieldValue.serverTimestamp()))
                    }
                    // Borrar un vínculo que no existe lo niegan las reglas.
                    if (otherId in cache.linked) tx.delete(db.linkDoc(studentId, coachId))
                }.await()
            }
            result.onFailure { err ->
                _uiState.update {
                    it.copy(statusMessage = failText("No se pudo terminar. Todo sigue como estaba", err), statusIsError = true)
                }
                return false
            }
        }

        val ids = mine.map { it.id }.toSet()
        val now = System.currentTimeMillis() / 1000L
        _uiState.update { s ->
            s.copy(proposals = s.proposals.map { if (it.id in ids) it.copy(terminadaPor = me.id, terminadaEn = now) else it })
        }
        return true
    }

    private fun answerable(proposalId: String): ConnectionProposal? {
        val state = _uiState.value
        val me = state.currentUser ?: return null
        val original = state.proposals.firstOrNull { it.id == proposalId } ?: return null
        if (!original.awaits(me.id)) {
            _uiState.update { it.copy(statusMessage = "Esta propuesta ya no se puede responder", statusIsError = true) }
            return null
        }
        return original
    }

    private suspend fun accept(seen: ConnectionProposal): ProposalResult {
        val state = _uiState.value
        val me = state.currentUser ?: return ProposalResult.FALLO
        val original = state.proposals.firstOrNull { it.id == seen.id } ?: return ProposalResult.CAMBIO
        if (!original.sameTerms(seen) || original.decideId != me.id) return ProposalResult.CAMBIO
        // Si el servidor confirmó y la respuesta se perdió, reintentar no puede decir que sigue pendiente.
        if (original.terminada) return ProposalResult.CAMBIO
        if (original.estado == ProposalStatus.ACEPTADA) return ProposalResult.OK
        if (original.estado != ProposalStatus.PENDIENTE) return ProposalResult.CAMBIO
        val studentId = if (original.tipo == ProposalType.COACH_A_ALUMNO) original.receptorId else original.emisorId
        val otherId = original.otherId(me.id)
        val coachId = if (studentId == me.id) otherId else me.id
        val requestToClose = original.solicitudOrigenId?.let { reqId ->
            state.openRequests.firstOrNull { it.id == reqId && it.estado == OpenRequestStatus.ABIERTA }
        }
        val myRequestToClose = requestToClose?.takeIf { it.alumnoId == me.id }
        val markMeAsStudentWithCoach = studentId == me.id &&
            state.studentProfiles[me.id]?.tieneCoachActivo == false

        val db = activeFirestore()
        if (db != null) {
            val result = runCatching {
                db.runTransaction { tx ->
                    val doc = db.collection(Collections.PROPOSALS).document(original.id)
                    val now = FirestoreMappers.proposalFrom(tx.get(doc))
                    // Nunca se acepta un precio u horario que no se vio.
                    if (now == null || !now.sameTerms(seen) || now.decideId != me.id) return@runTransaction false
                    if (now.terminada) return@runTransaction false
                    if (now.estado == ProposalStatus.ACEPTADA) return@runTransaction true
                    if (now.estado != ProposalStatus.PENDIENTE) return@runTransaction false
                    // El vínculo, que es lo que abre el contacto, va en el mismo lote que la aceptación.
                    if (otherId !in cache.linked) {
                        tx.set(db.linkDoc(studentId, coachId), linkData(studentId, coachId, original.id))
                    }
                    tx.update(doc, "estado", ProposalStatus.ACEPTADA.key)
                    myRequestToClose?.let {
                        tx.update(db.collection(Collections.OPEN_REQUESTS).document(it.id), "estado", OpenRequestStatus.CERRADA.key)
                    }
                    if (markMeAsStudentWithCoach) {
                        tx.update(db.collection(Collections.STUDENT_PROFILES).document(me.id), "tiene_coach_activo", true)
                    }
                    true
                }.await()
            }
            val accepted = result.getOrElse { err ->
                _uiState.update {
                    it.copy(statusMessage = failText("No se pudo aceptar. La propuesta sigue pendiente", err), statusIsError = true)
                }
                return ProposalResult.FALLO
            }
            if (!accepted) return ProposalResult.CAMBIO
        }

        _uiState.update { s ->
            s.copy(
                proposals = s.proposals.map { if (it.id == seen.id) it.copy(estado = ProposalStatus.ACEPTADA) else it },
                openRequests = if (requestToClose != null) {
                    s.openRequests.map { if (it.id == requestToClose.id) it.copy(estado = OpenRequestStatus.CERRADA) else it }
                } else s.openRequests,
                studentProfiles = s.studentProfiles[studentId]
                    ?.let { s.studentProfiles + (studentId to it.copy(tieneCoachActivo = true)) }
                    ?: s.studentProfiles
            )
        }
        return ProposalResult.OK
    }

    private suspend fun counter(seen: ConnectionProposal, priceCop: Int, schedule: String): ProposalResult {
        val state = _uiState.value
        val me = state.currentUser ?: return ProposalResult.FALLO
        val original = state.proposals.firstOrNull { it.id == seen.id } ?: return ProposalResult.CAMBIO
        val next = seen.copy(
            ofertaTarifaCop = priceCop,
            horarioPropuesto = schedule,
            turnoDe = seen.otherId(me.id),
            contraofertaron = seen.contraofertaron + me.id,
            precioAnterior = seen.ofertaTarifaCop,
            horarioAnterior = seen.horarioPropuesto
        )
        // Ya quedó guardada y solo se perdió la respuesta.
        fun sent(p: ConnectionProposal) = me.id in p.contraofertaron && p.sameTerms(next)
        if (sent(original)) return ProposalResult.OK
        fun open(p: ConnectionProposal) =
            p.awaits(me.id) && p.sameTerms(seen) && me.id !in p.contraofertaron
        if (!open(original)) return ProposalResult.CAMBIO

        val db = activeFirestore()
        if (db != null) {
            val result = runCatching {
                db.runTransaction { tx ->
                    val doc = db.collection(Collections.PROPOSALS).document(seen.id)
                    val now = FirestoreMappers.proposalFrom(tx.get(doc)) ?: return@runTransaction false
                    if (sent(now)) return@runTransaction true
                    if (!open(now)) return@runTransaction false
                    tx.update(
                        doc,
                        mapOf(
                            "oferta_tarifa_cop" to next.ofertaTarifaCop,
                            "horario_propuesto" to next.horarioPropuesto,
                            "turno_de" to next.turnoDe,
                            "contraofertaron" to next.contraofertaron,
                            "precio_anterior" to next.precioAnterior,
                            "horario_anterior" to next.horarioAnterior
                        )
                    )
                    true
                }.await()
            }
            val saved = result.getOrElse { err ->
                _uiState.update {
                    it.copy(statusMessage = failText("No se pudo enviar tu cambio", err), statusIsError = true)
                }
                return ProposalResult.FALLO
            }
            if (!saved) return ProposalResult.CAMBIO
        }

        _uiState.update { s -> s.copy(proposals = s.proposals.map { if (it.id == seen.id) next else it }) }
        return ProposalResult.OK
    }

    private fun requireAdmin(): Boolean {
        val isAdmin = _uiState.value.currentUser?.rol == UserRole.ADMIN
        if (!isAdmin) {
            _uiState.update { it.copy(statusMessage = "Acción restringida al rol Administrador", statusIsError = true) }
        }
        return isAdmin
    }

    fun verifyCoach(userId: String, status: VerificationStatus, motivo: String = "") {
        if (!requireAdmin()) return
        val reason = motivo.trim().take(AdminBoard.MAX_REASON)
        if (status == VerificationStatus.RECHAZADO && reason.isEmpty()) return
        // Copia de los títulos revisados: si el coach cambia uno, pierde el sello.
        val studies = if (status == VerificationStatus.VERIFICADO) {
            _uiState.value.coachProfiles[userId]?.estudios.orEmpty()
        } else emptyList()
        _uiState.update { state ->
            state.copy(
                users = state.users.map { if (it.id == userId) it.copy(estadoVerificacion = status) else it },
                statusMessage = "Estado de verificación actualizado a ${status.label}"
            )
        }
        scope.launch {
            write("No se pudo guardar la verificación") { db, batch ->
                batch.update(db.userDoc(userId), "estado_verificacion", status.key)
                batch.set(
                    db.collection(Collections.VERIFICATIONS).document(userId),
                    mapOf(
                        "estado" to status.key,
                        "estudios_verificados" to studies.map { mapOf("institucion" to it.institucion, "titulo" to it.titulo, "ano" to it.ano) },
                        "revisado_en" to FieldValue.serverTimestamp()
                    )
                )
                // El motivo va en privado: coach_verificaciones lo lee cualquiera.
                val review = db.privateDoc(userId, Private.REVIEW)
                if (status == VerificationStatus.RECHAZADO) {
                    batch.set(review, mapOf("motivo" to reason, "rechazado_en" to FieldValue.serverTimestamp()))
                } else if (status == VerificationStatus.VERIFICADO) {
                    batch.delete(review)
                }
            }
        }
    }

    fun toggleUserActive(userId: String) {
        if (!requireAdmin()) return
        val active = !(_uiState.value.users.firstOrNull { it.id == userId } ?: return).activo
        _uiState.update { state ->
            state.copy(
                users = state.users.map { if (it.id == userId) it.copy(activo = active) else it },
                statusMessage = if (active) "Usuario reactivado" else "Usuario suspendido"
            )
        }
        scope.launch {
            write("No se pudo cambiar el usuario") { db, batch -> batch.update(db.userDoc(userId), "activo", active) }
        }
    }

    fun setReportState(ids: List<String>, estado: String) {
        if (!requireAdmin()) return
        val done = estado == "resuelto"
        _uiState.update { state ->
            state.copy(
                reports = state.reports.map {
                    if (it.id !in ids) it
                    else it.copy(estado = estado, resueltoEn = if (done) System.currentTimeMillis() / 1000L else it.resueltoEn)
                },
                statusMessage = if (done) "Marcado como resuelto" else "Marcado en arreglo"
            )
        }
        val changes = buildMap<String, Any> {
            put("estado", estado)
            if (done) put("resuelto_en", FieldValue.serverTimestamp())
        }
        scope.launch {
            write("No se pudo actualizar el reporte") { db, batch ->
                ids.forEach { batch.update(db.collection(Collections.REPORTS).document(it), changes) }
            }
        }
    }

    /** Un coach en pausa deja de salir para los alumnos; su cuenta y sus sesiones siguen. */
    fun setPaused(userId: String, paused: Boolean) {
        if (!requireAdmin()) return
        _uiState.update { state ->
            state.copy(
                users = state.users.map { if (it.id == userId) it.copy(pausado = paused) else it },
                statusMessage = if (paused) "Coach en pausa" else "Coach reactivado"
            )
        }
        scope.launch {
            write("No se pudo cambiar la pausa") { db, batch -> batch.update(db.userDoc(userId), "pausado", paused) }
        }
    }

    fun newReportId(): String = newDocId(Collections.REPORTS)

    /** Con transacción: sin red falla en vez de quedar en cola. */
    suspend fun sendReport(report: AdminReport): Boolean = scope.async { send(report) }.await()

    private suspend fun send(report: AdminReport): Boolean {
        val me = _uiState.value.currentUser ?: return false
        if (_uiState.value.reports.any { it.id == report.id }) return true
        // Las reglas admiten hasta 60 en estos tres.
        val full = report.copy(
            reportadoPorId = me.id,
            zonaId = GymCatalogs.zoneIdOf(me.ubicacionBase.barrio).orEmpty().take(60),
            pantalla = report.pantalla.take(60),
            version = "Android ${Build.VERSION.RELEASE} · app ${BuildConfig.VERSION_NAME}".take(60)
        )
        val db = activeFirestore()
        if (db != null) {
            val result = runCatching {
                db.runTransaction<Unit> { tx ->
                    tx.set(db.collection(Collections.REPORTS).document(full.id), FirestoreMappers.reportToMap(full))
                    Unit
                }.await()
            }
            if (result.isFailure) return false
        }
        _uiState.update { state -> state.copy(reports = listOf(full) + state.reports.filterNot { it.id == full.id }) }
        return true
    }

    fun markReportsSeen(ids: List<String>) {
        val me = _uiState.value.currentUser ?: return
        _uiState.update { it.copy(reportesVistos = it.reportesVistos.orEmpty() + ids) }
        scope.launch {
            write("No se pudo guardar el aviso") { db, batch ->
                batch.set(
                    db.privateDoc(me.id, Private.NOTICES),
                    mapOf("reportes_vistos" to FieldValue.arrayUnion(*ids.toTypedArray())),
                    SetOptions.merge()
                )
            }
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
        val cache = this@MiProfeRepository.cache
        _uiState.update { it.copy(coachesLoading = true, requestsLoading = true, proposalsLoading = true, studentsLoading = true, reportsLoading = true) }

        // Si las reglas aún no abren config, se usan las píldoras fijas sin avisar.
        launch {
            val doc = runCatching { db.collection(Collections.CONFIG).document("pildoras").get().await() }.getOrNull()
            val texts = (doc?.get("textos") as? List<*>)?.filterIsInstance<String>()?.filter { it.isNotBlank() }
            if (!texts.isNullOrEmpty()) _uiState.update { it.copy(pills = texts) }
        }

        // Si no hay red ni caché, no dejar la pantalla de carga para siempre.
        launch {
            delay(SESSION_RESTORE_TIMEOUT_MS)
            cache.bodyKnown = true
            cache.noticesKnown = true
            _uiState.update {
                it.copy(sessionRestoring = false, setupLoaded = true, coachesLoading = false, requestsLoading = false, proposalsLoading = false,
                    studentsLoading = false, reportsLoading = false)
            }
            publishUsers(uid)
        }

        launch {
            // Con metadatos: el servidor avisa aunque confirme lo mismo que había en caché.
            observe(uid, db.collection(Collections.USERS).snapshotFlow(MetadataChanges.INCLUDE)) { snap ->
                onUsersSnapshot(uid, snap)
                // La caché puede traer solo el documento propio: eso no son los coaches.
                if (!snap.metadata.isFromCache || snap.documents.any { it.getString("rol") == UserRole.COACH.key }) {
                    cache.usersArrived = true
                    finishCoachLoading()
                }
            }
        }

        // ---- Lo privado propio ----
        launch {
            observe(uid, db.privateDoc(uid, Private.CONTACT).snapshotFlow()) {
                cache.contact = it.data
                publishUsers(uid)
            }
        }
        launch {
            observe(uid, db.privateDoc(uid, Private.BODY).snapshotFlow()) {
                cache.body = it.data
                if (it.exists() || !it.metadata.isFromCache) cache.bodyKnown = true
                publishUsers(uid)
                reconcileAcceptedProposals(uid)
            }
        }
        launch {
            observe(uid, db.privateDoc(uid, Private.LOCATION).snapshotFlow()) {
                cache.location = it.data
                publishUsers(uid)
            }
        }
        launch {
            observe(uid, db.privateDoc(uid, Private.NOTICES).snapshotFlow()) {
                cache.underage = it.getBoolean("menor_de_edad") == true
                if (it.exists() || !it.metadata.isFromCache) {
                    cache.noticesKnown = true
                    val seen = (it.get("reportes_vistos") as? List<*>).orEmpty().filterIsInstance<String>().toSet()
                    _uiState.update { state -> state.copy(reportesVistos = state.reportesVistos.orEmpty() + seen) }
                    val notices = (it.get("avisos_vistos") as? List<*>)?.filterIsInstance<String>()
                    if (notices != null) _uiState.update { state -> state.copy(avisosVistos = state.avisosVistos.orEmpty() + notices) }
                    if (cache.noticesMissing == null && !it.metadata.isFromCache && !it.metadata.hasPendingWrites()) {
                        cache.noticesMissing = notices == null
                        createSeenNotices(uid)
                    }
                }
                publishUsers(uid)
            }
        }
        launch {
            observe(uid, db.privateDoc(uid, Private.HEALTH).snapshotFlow()) { doc ->
                _uiState.update { it.copy(health = FirestoreMappers.healthFrom(doc)) }
            }
        }
        launch {
            // Es opcional: si no se puede leer (reglas sin desplegar), no se avisa "Sin conexión".
            observe(uid, db.privateDoc(uid, Private.MEASURES).snapshotFlow().catch { }) { doc ->
                _uiState.update { it.copy(bodyMeasures = FirestoreMappers.measuresFrom(doc)) }
            }
        }
        launch {
            observe(uid, db.privateDoc(uid, Private.REVIEW).snapshotFlow().catch { }) { doc ->
                _uiState.update { it.copy(motivoRechazo = doc.getString("motivo")) }
            }
        }
        launch {
            observe(uid, db.privateDoc(uid, Private.ONBOARDING).snapshotFlow()) { doc ->
                if (doc.exists() || !doc.metadata.isFromCache) {
                    _uiState.update { it.copy(setupProgress = FirestoreMappers.setupFrom(doc), setupLoaded = true) }
                }
            }
        }

        // ---- Vínculos y contacto de quien está vinculado ----
        launch {
            val links = db.collection(Collections.LINKS)
            // Con metadatos: avisa también cuando el servidor confirma un vínculo que era solo local.
            val both = combine(
                links.whereEqualTo("alumno_id", uid).snapshotFlow(MetadataChanges.INCLUDE),
                links.whereEqualTo("coach_id", uid).snapshotFlow(MetadataChanges.INCLUDE)
            ) { asStudent, asCoach ->
                val others = asStudent.documents.map { it to "coach_id" } + asCoach.documents.map { it to "alumno_id" }
                val ids = others.mapNotNull { (doc, field) -> doc.getString(field) }.toSet()
                val pending = others.filter { it.first.metadata.hasPendingWrites() }
                    .mapNotNull { (doc, field) -> doc.getString(field) }.toSet()
                Triple(ids, pending, !asStudent.metadata.isFromCache && !asCoach.metadata.isFromCache)
            }
            observe(uid, both) { (ids, pending, fromServer) ->
                // Sin vínculo, el contacto que ya se había leído se olvida.
                (cache.linked - ids).forEach {
                    cache.otherContacts.remove(it)
                    cache.linkAttempts.remove(it)
                }
                cache.linked = ids
                cache.pendingLinks = pending
                if (fromServer) cache.linksKnown = true
                updateContactTargets(uid)
                publishUsers(uid)
                reconcileAcceptedProposals(uid)
            }
        }
        launch {
            cache.contactTargets.collectLatest { ids ->
                coroutineScope {
                    ids.forEach { id ->
                        launch {
                            db.privateDoc(id, Private.CONTACT).snapshotFlow()
                                // Si la otra persona terminó, el permiso se cae antes de saberlo: no es un fallo de red.
                                .catch {
                                    cache.otherContacts.remove(id)
                                    publishUsers(uid)
                                }
                                .collect { doc ->
                                    doc.data?.let { cache.otherContacts[id] = it }
                                    publishUsers(uid)
                                }
                        }
                    }
                }
            }
        }

        // ---- Coaches y sello de títulos ----
        launch {
            observe(uid, db.collection(Collections.COACH_PROFILES).snapshotFlow(MetadataChanges.INCLUDE)) { snap ->
                cache.coaches = snap.documents.associate { doc ->
                    val profile = FirestoreMappers.coachProfileFrom(doc)
                    profile.userId to profile
                }
                publishCoaches()
                if (!snap.metadata.isFromCache || !snap.isEmpty) {
                    cache.coachesArrived = true
                    finishCoachLoading()
                }
            }
        }
        launch {
            observe(uid, db.collection(Collections.VERIFICATIONS).snapshotFlow()) { snap ->
                cache.seals = snap.documents.associate { it.id to FirestoreMappers.reviewedStudiesFrom(it) }
                publishCoaches()
            }
        }

        // ---- Alumnos: el alumno solo ve su perfil; coach y admin, todos ----
        launch {
            val role = runCatching {
                db.userDoc(uid).snapshotFlow()
                    .filter { it.exists() && !it.metadata.hasPendingWrites() }
                    .map { UserRole.fromKey(it.getString("rol")) }
                    .first()
            }.getOrNull() ?: return@launch
            val students = db.collection(Collections.STUDENT_PROFILES)
            val docs: Flow<Pair<List<DocumentSnapshot>, Boolean>> = if (role == UserRole.ALUMNO) {
                students.document(uid).snapshotFlow().map { listOfNotNull(it.takeIf { doc -> doc.exists() }) to true }
            } else {
                students.snapshotFlow(MetadataChanges.INCLUDE).map { it.documents to !it.metadata.isFromCache }
            }
            observe(uid, docs) { (list, fromServer) ->
                if (fromServer || list.isNotEmpty()) _uiState.update { it.copy(studentsLoading = false) }
                val remote = list.associate { doc ->
                    val profile = FirestoreMappers.studentProfileFrom(doc)
                    profile.userId to profile
                }
                _uiState.update { it.copy(studentProfiles = keepSeedIfEmpty(remote, it.studentProfiles)) }
                reconcileAcceptedProposals(uid)
            }
        }
        launch {
            observe(uid, db.collection(Collections.OPEN_REQUESTS).snapshotFlow(MetadataChanges.INCLUDE)) { snap ->
                if (!snap.metadata.isFromCache || !snap.isEmpty) _uiState.update { it.copy(requestsLoading = false) }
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
            val reports = db.collection(Collections.REPORTS)
            val ownReports = if (isAdminClaim) reports else reports.whereEqualTo("reportado_por", uid)
            launch {
                // Sin las reglas nuevas desplegadas no se lee: no es "Sin conexión".
                val readable = ownReports.snapshotFlow(MetadataChanges.INCLUDE)
                    .catch { _uiState.update { it.copy(reportsLoading = false) } }
                observe(uid, readable) { snap ->
                    if (!snap.metadata.isFromCache || !snap.isEmpty) _uiState.update { it.copy(reportsLoading = false) }
                    val remote = snap.documents.mapNotNull { FirestoreMappers.reportFrom(it) }.sortedByDescending { it.creadoEn }
                    _uiState.update { it.copy(reports = keepSeedIfEmpty(remote, it.reports)) }
                }
            }
            val proposals = db.collection(Collections.PROPOSALS)
            // El segundo valor: el servidor ya contestó, así que una lista vacía es de verdad.
            val docsFlow: Flow<Pair<List<DocumentSnapshot>, Boolean>> = if (isAdminClaim) {
                proposals.snapshotFlow(MetadataChanges.INCLUDE).map { it.documents to !it.metadata.isFromCache }
            } else {
                combine(
                    proposals.whereEqualTo("emisor_id", uid).snapshotFlow(MetadataChanges.INCLUDE),
                    proposals.whereEqualTo("receptor_id", uid).snapshotFlow(MetadataChanges.INCLUDE)
                ) { sent, received ->
                    (sent.documents + received.documents).distinctBy { it.id } to
                        (!sent.metadata.isFromCache && !received.metadata.isFromCache)
                }
            }
            observe(uid, docsFlow) { (docs, fromServer) ->
                if (fromServer || docs.isNotEmpty()) _uiState.update { it.copy(proposalsLoading = false) }
                val remote = docs
                    .mapNotNull { FirestoreMappers.proposalFrom(it) }
                    .sortedByDescending { it.fechaCreacion }
                _uiState.update { it.copy(proposals = keepSeedIfEmpty(remote, it.proposals)) }
                if (fromServer && !isAdminClaim) {
                    cache.proposals = remote
                    createSeenNotices(uid)
                }
                reconcileAcceptedProposals(uid)
            }
        }
    }

    /** La primera vez, lo ya cerrado nace visto para que la campana no estrene con historia vieja. */
    private fun createSeenNotices(uid: String) {
        if (cache.noticesMissing != true || cache.noticesCreated) return
        val closed = Notices.closedKeys(cache.proposals ?: return)
        cache.noticesCreated = true
        scope.launch { writeSeenNotices(uid, closed) }
    }

    private suspend fun writeSeenNotices(uid: String, keys: List<String>) {
        write("No se pudo guardar el aviso") { db, batch ->
            batch.set(db.privateDoc(uid, Private.NOTICES), mapOf("avisos_vistos" to FieldValue.arrayUnion(*keys.toTypedArray())), SetOptions.merge())
        }
    }

    fun markNoticesSeen(keys: List<String>) {
        val me = _uiState.value.currentUser ?: return
        if (keys.isEmpty()) return
        _uiState.update { it.copy(avisosVistos = it.avisosVistos.orEmpty() + keys) }
        scope.launch { writeSeenNotices(me.id, keys) }
    }

    private fun finishCoachLoading() {
        if (cache.usersArrived && cache.coachesArrived) _uiState.update { it.copy(coachesLoading = false) }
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
                    coachesLoading = false,
                    requestsLoading = false,
                    proposalsLoading = false,
                    studentsLoading = false,
                    reportsLoading = false,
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
        cache.users = snap.documents
        updateContactTargets(uid)
        publishUsers(uid, fromCache = snap.metadata.isFromCache)
    }

    /** El admin ve además el contacto de los coaches, para verificarlos. */
    private fun updateContactTargets(uid: String) {
        val isAdmin = cache.users.any { it.id == uid && it.getString("rol") == UserRole.ADMIN.key }
        // Las reglas solo abren el contacto cuando el vínculo ya está en el servidor.
        val linked = cache.linked - cache.pendingLinks
        cache.contactTargets.value = if (!isAdmin) linked else
            linked + cache.users.filter { it.getString("rol") == UserRole.COACH.key }.map { it.id }
    }

    private fun publishUsers(uid: String, fromCache: Boolean? = null) {
        val remote = cache.users.mapNotNull { doc ->
            val own = doc.id == uid
            var user = FirestoreMappers.userFrom(
                doc,
                includeContact = own || doc.id in cache.contactTargets.value,
                includeBody = own && cache.body == null
            ) ?: return@mapNotNull null
            if (own) user = withOwnData(user)
            else cache.otherContacts[doc.id]?.let { with(FirestoreMappers) { user = user.withContact(it) } }
            user
        }
        _uiState.update { state ->
            val me = remote.firstOrNull { it.id == uid }
                // Registro recién hecho: el documento aún no llegó, conservar el usuario local.
                ?: state.currentUser?.takeIf { it.id == uid }?.let { withOwnData(it) }
            val age = me?.edad
            state.copy(
                // Sin la lista todavía (respondió antes un documento privado), no tocarla.
                users = if (cache.users.isEmpty()) state.users else keepSeedIfEmpty(remote, state.users),
                currentUser = me,
                ageStatus = when {
                    me == null -> AgeStatus.UNKNOWN
                    me.rol == UserRole.ADMIN -> AgeStatus.OK
                    cache.underage || (age != null && age < 18) -> AgeStatus.UNDERAGE
                    age != null -> AgeStatus.OK
                    cache.bodyKnown && cache.noticesKnown -> AgeStatus.NEEDED
                    else -> AgeStatus.UNKNOWN
                },
                // Desde caché vacía todavía puede llegar el servidor: seguir esperando.
                sessionRestoring = if (fromCache == null) state.sessionRestoring && me == null else me == null && fromCache,
                firebaseSynced = if (fromCache == null) state.firebaseSynced else !fromCache
            )
        }
    }

    private fun withOwnData(user: User): User = with(FirestoreMappers) {
        var result = user
        cache.contact?.let { result = result.withContact(it) }
        cache.body?.let { result = result.withBody(it) }
        cache.location?.let { result = result.withLocation(it) }
        result
    }

    private fun publishCoaches() {
        val coaches = cache.coaches ?: return
        val sealed = coaches.mapValues { (id, profile) -> profile.withSeals(cache.seals[id]) }
        _uiState.update { it.copy(coachProfiles = keepSeedIfEmpty(sealed, it.coachProfiles)) }
    }

    private fun CoachProfile.withSeals(reviewed: List<CoachStudy>?): CoachProfile = copy(
        estudios = estudios.map { it.copy(verificado = reviewed.orEmpty().contains(it.copy(verificado = false))) }
    )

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
        createMissingLinks(uid)
        val state = _uiState.value
        val me = state.currentUser ?: return
        if (me.id != uid || me.rol != UserRole.ALUMNO) return
        val db = activeFirestore() ?: return

        val mine = state.proposals.filter {
            it.estado == ProposalStatus.ACEPTADA && (it.emisorId == uid || it.receptorId == uid)
        }
        val accepted = mine.filter { !it.terminada }
        if (mine.isEmpty()) return

        val myProfile = state.studentProfiles[uid]
        // Se enciende con una vigente y se apaga cuando se terminaron todas.
        val hasCoach = accepted.isNotEmpty()
        val needsFlag = myProfile != null && myProfile.tieneCoachActivo != hasCoach
        val requestsToClose = accepted.mapNotNull { it.solicitudOrigenId }.distinct().filter { reqId ->
            state.openRequests.any { it.id == reqId && it.alumnoId == uid && it.estado == OpenRequestStatus.ABIERTA }
        }
        if (!needsFlag && requestsToClose.isEmpty()) return

        scope.launch {
            runCatching {
                db.runBatch { batch ->
                    if (needsFlag) {
                        batch.update(db.collection(Collections.STUDENT_PROFILES).document(uid), "tiene_coach_activo", hasCoach)
                    }
                    requestsToClose.forEach { reqId ->
                        batch.update(db.collection(Collections.OPEN_REQUESTS).document(reqId), "estado", OpenRequestStatus.CERRADA.key)
                    }
                }.await()
            }
        }
    }

    /** Propuestas aceptadas antes de existir los vínculos: lo crea la app de quien la aceptó. */
    private fun createMissingLinks(uid: String) {
        val state = _uiState.value
        if (!cache.linksKnown || state.ageStatus != AgeStatus.OK) return
        val db = activeFirestore() ?: return
        state.proposals
            .filter { it.activa && it.decideId == uid }
            .forEach { p ->
                val otherId = p.otherId(uid)
                if (otherId in cache.linked || !cache.linkAttempts.add(otherId)) return@forEach
                val studentId = if (p.tipo == ProposalType.COACH_A_ALUMNO) p.receptorId else p.emisorId
                val coachId = if (studentId == p.emisorId) p.receptorId else p.emisorId
                db.linkDoc(studentId, coachId).set(linkData(studentId, coachId, p.id))
            }
    }

    private fun linkData(studentId: String, coachId: String, proposalId: String) = mapOf(
        "alumno_id" to studentId,
        "coach_id" to coachId,
        "propuesta_id" to proposalId,
        "creado_en" to FieldValue.serverTimestamp()
    )

    private fun FirebaseFirestore.userDoc(uid: String) = collection(Collections.USERS).document(uid)

    private fun FirebaseFirestore.privateDoc(uid: String, name: String) =
        userDoc(uid).collection(Collections.PRIVATE).document(name)

    private fun FirebaseFirestore.linkDoc(studentId: String, coachId: String) =
        collection(Collections.LINKS).document("${studentId}_$coachId")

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

    /** Lote en Firestore; en modo demo no hace nada. */
    private suspend fun write(errorText: String, block: (FirebaseFirestore, WriteBatch) -> Unit): Boolean {
        val db = activeFirestore() ?: return false
        return runCatching { db.runBatch { block(db, it) }.await() }
            .onFailure { err -> _uiState.update { it.copy(statusMessage = failText(errorText, err), statusIsError = true) } }
            .isSuccess
    }

    /** Datos propios, cada cosa en su sitio: lo público en users y el resto en private/. */
    private suspend fun persistOwnData(before: User, user: User) {
        val exact = !FirestoreMappers.isZoneCenter(user.ubicacionBase)
        write("No se pudieron guardar tus datos. Revisa tu conexión e inténtalo de nuevo") { db, batch ->
            batch.set(db.userDoc(user.id), FirestoreMappers.userToMap(user), SetOptions.merge())
            batch.set(db.privateDoc(user.id, Private.CONTACT), FirestoreMappers.contactToMap(user))
            FirestoreMappers.bodyToMap(user)?.let { batch.set(db.privateDoc(user.id, Private.BODY), it) }
            val location = db.privateDoc(user.id, Private.LOCATION)
            if (exact) batch.set(location, FirestoreMappers.locationToMap(user.ubicacionBase)) else batch.delete(location)
        }
        // El permiso se registra la primera vez que se guarda cada dato opcional.
        if (before.pesoKg == null && before.estaturaCm == null && (user.pesoKg != null || user.estaturaCm != null)) {
            recordConsent(user.id, "medidas", true)
        }
        if (exact && FirestoreMappers.isZoneCenter(before.ubicacionBase)) recordConsent(user.id, "ubicacion", true)
    }

    private suspend fun recordConsent(uid: String, type: String, granted: Boolean) {
        write("No se pudo registrar el permiso") { db, batch ->
            batch.set(db.userDoc(uid).collection(Collections.CONSENTS).document(), consentData(type, granted))
        }
    }

    private fun consentData(type: String, granted: Boolean, version: String = CONSENT_TEXT_VERSION): Map<String, Any> = mapOf(
        "tipo" to type,
        "version_texto" to version,
        "otorgado" to granted,
        "fecha" to FieldValue.serverTimestamp(),
        "version_app" to BuildConfig.VERSION_NAME
    )

    // ---------------------------------------------------------------------
    // Edad, "Mis datos" y borrado de cuenta
    // ---------------------------------------------------------------------

    /** Cuenta anterior a guardar la edad: responde el año una vez. */
    fun confirmAge(year: Int) {
        val me = _uiState.value.currentUser ?: return
        val updated = me.copy(anioNacimiento = year)
        _uiState.update { it.copy(currentUser = updated, ageStatus = AgeStatus.OK) }
        scope.launch {
            write("No se pudo guardar tu respuesta. Revisa tu conexión") { db, batch ->
                FirestoreMappers.bodyToMap(updated)?.let { batch.set(db.privateDoc(me.id, Private.BODY), it) }
            }
        }
    }

    /** Menor de 18: se quita lo que le hace aparecer y queda marcado para que no vuelva a entrar. */
    fun declareUnderage() {
        val me = _uiState.value.currentUser ?: return
        _uiState.update { it.copy(ageStatus = AgeStatus.UNDERAGE) }
        val db = activeFirestore() ?: return
        scope.launch {
            val requests = runCatching {
                db.collection(Collections.OPEN_REQUESTS).whereEqualTo("alumno_id", me.id).get().await().documents
            }.getOrDefault(emptyList())
            write("No se pudo ocultar tu perfil") { _, batch ->
                batch.set(db.privateDoc(me.id, Private.NOTICES), mapOf("menor_de_edad" to true), SetOptions.merge())
                requests.forEach { batch.delete(it.reference) }
                batch.delete(db.collection(Collections.STUDENT_PROFILES).document(me.id))
                if (me.rol == UserRole.COACH) batch.delete(db.collection(Collections.COACH_PROFILES).document(me.id))
            }
        }
    }

    fun correctMyData(nombre: String, telefono: String, year: Int) {
        val me = _uiState.value.currentUser ?: return
        val updated = me.copy(nombre = nombre.trim(), telefonoContacto = telefono.trim(), anioNacimiento = year)
        applyOwn(updated, "Datos actualizados")
        scope.launch { persistOwnData(me, updated) }
    }

    /** Solo peso y estatura; sin dato se queda sin dato. */
    fun updateMeasures(pesoKg: Float?, estaturaCm: Int?) {
        val me = _uiState.value.currentUser ?: return
        val updated = me.copy(pesoKg = pesoKg, estaturaCm = estaturaCm)
        applyOwn(updated, "Medidas guardadas")
        scope.launch { persistOwnData(me, updated) }
    }

    fun removeMeasures() {
        val me = _uiState.value.currentUser ?: return
        val updated = me.copy(pesoKg = null, estaturaCm = null)
        applyOwn(updated, "Medidas borradas")
        scope.launch {
            write("No se pudieron borrar las medidas") { db, batch ->
                FirestoreMappers.bodyToMap(updated)?.let { batch.set(db.privateDoc(me.id, Private.BODY), it) }
                // En cuentas sin migrar también hay copia en el documento público.
                batch.update(db.userDoc(me.id), mapOf<String, Any>("peso_kg" to FieldValue.delete(), "estatura_cm" to FieldValue.delete()))
            }
            recordConsent(me.id, "medidas", false)
        }
    }

    fun removeExactLocation() {
        val me = _uiState.value.currentUser ?: return
        val zone = GymCatalogs.zoneById(GymCatalogs.zoneIdOf(me.ubicacionBase.barrio))
        val updated = me.copy(
            ubicacionBase = if (zone != null) me.ubicacionBase.copy(latitud = zone.latitud, longitud = zone.longitud)
            else GeoLocation(barrio = "", ciudad = "")
        )
        applyOwn(updated, "Punto exacto borrado")
        scope.launch {
            write("No se pudo borrar la ubicación") { db, batch ->
                batch.delete(db.privateDoc(me.id, Private.LOCATION))
                batch.update(db.userDoc(me.id), mapOf<String, Any>("ubicacion_base" to FieldValue.delete(), "zona_id" to zone?.id.orEmpty()))
            }
            recordConsent(me.id, "ubicacion", false)
        }
    }

    private fun applyOwn(user: User, message: String) {
        _uiState.update { state ->
            state.copy(currentUser = user, users = state.users.map { if (it.id == user.id) user else it }, statusMessage = message)
        }
    }

    /**
     * Borra perfil, solicitudes del Tablón, datos privados y acceso. Quedan propuestas y consentimientos.
     * Primero vuelve a pedir la contraseña: Firebase no deja borrar el acceso con una sesión vieja.
     */
    suspend fun deleteAccount(password: String): Result<Unit> {
        val me = _uiState.value.currentUser
        val account = auth?.currentUser
        val db = firestore
        if (me == null || account == null || db == null) {
            return Result.failure(IllegalStateException("En modo Demo no hay cuenta que eliminar."))
        }
        if (!me.activo || me.estadoVerificacion == VerificationStatus.RECHAZADO) {
            return Result.failure(IllegalStateException("La cuenta está suspendida o rechazada: pide el borrado al equipo de MiProfe."))
        }
        runCatching {
            account.reauthenticate(EmailAuthProvider.getCredential(account.email.orEmpty(), password)).await()
        }.onFailure { return Result.failure(IllegalStateException("La contraseña no es correcta o no hay conexión.")) }

        return runCatching {
            val requests = db.collection(Collections.OPEN_REQUESTS).whereEqualTo("alumno_id", me.id).get().await()
            // Los reportes quedan sin dueño; si no se pueden leer, el borrado sigue.
            val reports = runCatching {
                db.collection(Collections.REPORTS).whereEqualTo("reportado_por", me.id).get().await().documents
            }.getOrDefault(emptyList())
            // Sin listeners mientras se borra, para que no repongan el estado a medias.
            listenersJob?.cancel()
            db.runBatch { batch ->
                requests.documents.forEach { batch.delete(it.reference) }
                reports.forEach { batch.update(it.reference, mapOf("reportado_por" to "", "detalle" to "", "zona_id" to "")) }
                batch.delete(db.collection(Collections.STUDENT_PROFILES).document(me.id))
                if (me.rol == UserRole.COACH) batch.delete(db.collection(Collections.COACH_PROFILES).document(me.id))
                Private.ALL.forEach { batch.delete(db.privateDoc(me.id, it)) }
                batch.delete(db.userDoc(me.id))
            }.await()
            account.delete().await()
            onAccountDeleted()
            signOut()
        }.onFailure {
            signOut()
            _uiState.update { s ->
                s.copy(statusMessage = "No se pudo completar el borrado. Vuelve a entrar e inténtalo de nuevo", statusIsError = true)
            }
        }
    }

    private suspend fun persistCoachProfileToFirestore(profile: CoachProfile) = persist(
        Collections.COACH_PROFILES, profile.userId, FirestoreMappers.coachProfileMerge(profile),
        "No se pudo guardar el perfil de coach. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistStudentProfileToFirestore(profile: StudentProfile) = persist(
        Collections.STUDENT_PROFILES, profile.userId, FirestoreMappers.studentProfileToMap(profile),
        "No se pudo guardar el perfil de alumno. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistOpenRequestToFirestore(req: OpenRequest) = persist(
        Collections.OPEN_REQUESTS, req.id, FirestoreMappers.openRequestToMap(req),
        "No se pudo guardar el aviso. Revisa tu conexión e inténtalo de nuevo"
    )

    private suspend fun persistProposalToFirestore(prop: ConnectionProposal) = persist(
        Collections.PROPOSALS, prop.id, FirestoreMappers.proposalToMap(prop),
        "No se pudo enviar la propuesta. Revisa tu conexión e inténtalo de nuevo"
    )

    private companion object {
        const val CONSENT_TEXT_VERSION = "borrador-2"
        const val MEASURES_TEXT_VERSION = "medidas-1"
        const val SESSION_RESTORE_TIMEOUT_MS = 8_000L
    }
}
