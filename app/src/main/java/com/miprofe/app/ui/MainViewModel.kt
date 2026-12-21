package com.miprofe.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.miprofe.app.MiProfeApplication
import com.miprofe.app.data.repository.MiProfeRepository
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ViewModel de la raíz de la app: expone el estado del repositorio y guarda el
 * estado de navegación que antes vivía en `remember` dentro de la Activity
 * (splash y edición del perfil corporal), para que no se pierda al rotar.
 *
 * Las pantallas siguen recibiendo callbacks; en la fase 2 cada panel tendrá su
 * propio ViewModel y este quedará solo con la sesión.
 */
class MainViewModel(private val repository: MiProfeRepository) : ViewModel() {

    val uiState: StateFlow<MiProfeUiState> = repository.uiState

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _editingBodyProfile = MutableStateFlow(false)
    val editingBodyProfile: StateFlow<Boolean> = _editingBodyProfile.asStateFlow()

    fun onSplashFinished() { _showSplash.value = false }
    fun openBodyProfileEditor() { _editingBodyProfile.value = true }
    fun closeBodyProfileEditor() { _editingBodyProfile.value = false }

    fun clearMessage() = repository.clearMessage()

    // ---- Sesión ----
    fun signInWithDemoUser(userId: String) = repository.signInWithDemoUser(userId)

    suspend fun loginWithEmail(email: String, password: String): Result<User> =
        repository.loginWithEmail(email, password)

    suspend fun registerWithEmail(
        nombre: String,
        email: String,
        password: String,
        telefono: String,
        rol: UserRole,
        ubicacion: GeoLocation
    ): Result<User> = repository.registerWithEmail(nombre, email, password, telefono, rol, ubicacion)

    fun signOut() {
        _editingBodyProfile.value = false
        repository.signOut()
    }

    // ---- Perfil ----
    fun saveProfileSetup(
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
        repository.updateUserProfileSetup(
            userId = userId,
            fotoPerfilUri = fotoPerfilUri,
            pesoKg = pesoKg,
            estaturaCm = estaturaCm,
            edad = edad,
            generoCuerpo = generoCuerpo,
            ubicacion = ubicacion,
            objetivoPrincipal = objetivoPrincipal,
            especialidades = especialidades,
            modalidad = modalidad,
            presupuestoOTarifaCop = presupuestoOTarifaCop,
            horarios = horarios
        )
        _editingBodyProfile.value = false
    }

    fun updateCoachProfile(profile: CoachProfile, updatedLocation: GeoLocation?) =
        repository.updateCoachProfile(profile, updatedLocation)

    fun updateStudentProfile(profile: StudentProfile, updatedLocation: GeoLocation?) =
        repository.updateStudentProfile(profile, updatedLocation)

    // ---- Solicitudes y propuestas ----
    fun publishOpenRequest(
        objetivo: String,
        especialidad: String,
        zona: String,
        horario: String,
        presupuestoCop: Int,
        modalidad: TrainingModality,
        descripcion: String
    ) = repository.publishOpenRequest(objetivo, especialidad, zona, horario, presupuestoCop, modalidad, descripcion)

    fun sendConnectionProposal(
        receptorId: String,
        receptorNombre: String,
        tipo: ProposalType,
        solicitudOrigenId: String?,
        mensaje: String,
        ofertaTarifaCop: Int,
        descuentoOfrecido: String,
        horarioPropuesto: String
    ) = repository.sendConnectionProposal(
        receptorId = receptorId,
        receptorNombre = receptorNombre,
        tipo = tipo,
        solicitudOrigenId = solicitudOrigenId,
        mensaje = mensaje,
        ofertaTarifaCop = ofertaTarifaCop,
        descuentoOfrecido = descuentoOfrecido,
        horarioPropuesto = horarioPropuesto
    )

    fun respondToProposal(proposalId: String, accept: Boolean) =
        repository.respondToProposal(proposalId, accept)

    // ---- Admin ----
    fun verifyCoach(userId: String, status: VerificationStatus) = repository.verifyCoach(userId, status)
    fun toggleUserActive(userId: String) = repository.toggleUserActive(userId)
    fun resolveReport(reportId: String) = repository.resolveReport(reportId)
    fun addCatalogSpecialty(key: String, label: String) = repository.addCatalogSpecialty(key, label)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MiProfeApplication
                MainViewModel(app.container.repository)
            }
        }
    }
}
