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
    /** Pregunta del cuestionario abierta desde Perfil. */
    private val _editingStep = MutableStateFlow<String?>(null)
    val editingStep: StateFlow<String?> = _editingStep.asStateFlow()

    fun openStep(step: String) { _editingStep.value = step }
    fun closeStep() { _editingStep.value = null }

    /** El editor se abre solo al terminar el cuestionario: ahí se puede saltar. */
    var offeringAvatar = false
        private set

    fun openBodyProfileEditor() {
        offeringAvatar = false
        _editingBodyProfile.value = true
    }
    fun closeBodyProfileEditor() { _editingBodyProfile.value = false }

    /** "Tus profes sugeridos": sale una vez, al terminar el cuestionario. */
    private val _showSuggestions = MutableStateFlow(false)
    val showSuggestions: StateFlow<Boolean> = _showSuggestions.asStateFlow()

    fun closeSuggestions() { _showSuggestions.value = false }
    val publishOpenRequest = repository::publishOpenRequest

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
        anioNacimiento: Int
    ): Result<User> =
        outlivingScreen { repository.registerWithEmail(nombre, email, password, telefono, rol, anioNacimiento) }

    // Al autenticar, el splash saca el formulario de pantalla y cancela su corrutina a medias:
    // sin esto quedaba una cuenta sin perfil, o el inicio de sesión se deshacía solo.
    private suspend fun <T> outlivingScreen(block: suspend () -> T): T =
        viewModelScope.async { block() }.await()

    fun signOut() {
        _editingBodyProfile.value = false
        _editingStep.value = null
        _showSuggestions.value = false
        repository.signOut()
    }

    // ---- Perfil ----
    fun saveProfileSetup(userId: String, answers: SetupAnswers) {
        if (repository.uiState.value.currentUser?.rol == UserRole.ALUMNO) repository.updateBody(userId, answers)
        else repository.updateUserProfileSetup(userId, answers)
        _editingBodyProfile.value = false
    }

    val saveSetupProgress = repository::saveSetupProgress
    fun saveStudentStep(user: User, profile: StudentProfile, fields: Set<String>, progress: SetupProgress, finished: Boolean) {
        val firstTime = user.perfilCompletado && repository.uiState.value.currentUser?.perfilCompletado == false
        if (firstTime) {
            offeringAvatar = true
            _showSuggestions.value = true
            _editingBodyProfile.value = true
        }
        repository.saveStudentStep(user, profile, fields, progress, finished)
    }
    val saveHealth = repository::saveHealth
    val confirmAge = repository::confirmAge
    val declareUnderage = repository::declareUnderage

    /** Sobrevive a la pantalla: al borrar, la sesión se cierra y la saca de la composición. */
    suspend fun deleteAccount(password: String): Result<Unit> =
        outlivingScreen { repository.deleteAccount(password) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MiProfeApplication
                MainViewModel(app.container.repository)
            }
        }
    }
}
