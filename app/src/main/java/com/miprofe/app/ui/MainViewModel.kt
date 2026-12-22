package com.miprofe.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.miprofe.app.MiProfeApplication
import com.miprofe.app.data.repository.MiProfeRepository
import com.miprofe.app.data.repository.MiProfeUiState
import com.miprofe.app.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async

/**
 * ViewModel de la raíz: sesión, perfil inicial y el estado de navegación
 * (splash y edición del perfil corporal) para que no se pierda al rotar.
 * Cada panel tiene su propio ViewModel en PanelViewModels.kt.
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
        outlivingScreen { repository.loginWithEmail(email, password) }

    suspend fun registerWithEmail(
        nombre: String,
        email: String,
        password: String,
        telefono: String,
        rol: UserRole,
        ubicacion: GeoLocation
    ): Result<User> =
        outlivingScreen { repository.registerWithEmail(nombre, email, password, telefono, rol, ubicacion) }

    // Al autenticar, el splash saca el formulario de pantalla y cancela su corrutina a medias:
    // sin esto quedaba una cuenta sin perfil, o el inicio de sesión se deshacía solo.
    private suspend fun <T> outlivingScreen(block: suspend () -> T): T =
        viewModelScope.async { block() }.await()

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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MiProfeApplication
                MainViewModel(app.container.repository)
            }
        }
    }
}
