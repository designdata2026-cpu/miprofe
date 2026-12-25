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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Entry { IDLE, SENDING, DONE }

/**
 * ViewModel de la raíz: sesión, perfil inicial y el estado de navegación
 * (entrada y edición del perfil corporal) para que no se pierda al rotar.
 * Cada panel tiene su propio ViewModel en PanelViewModels.kt.
 */
class MainViewModel(private val repository: MiProfeRepository) : ViewModel() {

    val uiState: StateFlow<MiProfeUiState> = repository.uiState

    /** Ingreso o registro en curso: la pantalla de entrada se queda hasta que el personaje termina. */
    private val _entry = MutableStateFlow(Entry.IDLE)
    val entry: StateFlow<Entry> = _entry.asStateFlow()

    private val _editingBodyProfile = MutableStateFlow(false)
    val editingBodyProfile: StateFlow<Boolean> = _editingBodyProfile.asStateFlow()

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
        enter(celebrationMs = 700) { repository.loginWithEmail(email, password) }

    suspend fun registerWithEmail(
        nombre: String,
        email: String,
        password: String,
        telefono: String,
        rol: UserRole,
        anioNacimiento: Int
    ): Result<User> =
        enter(celebrationMs = 1300) { repository.registerWithEmail(nombre, email, password, telefono, rol, anioNacimiento) }

    fun accountEmail(userId: String) = repository.accountEmail(userId)
    val sendPasswordReset: suspend (String) -> Result<Unit> = { repository.sendPasswordReset(it) }

    // La espera va aquí y no en la pantalla: si el celular gira, no se queda pegada.
    private suspend fun enter(celebrationMs: Long, block: suspend () -> Result<User>): Result<User> =
        outlivingScreen {
            _entry.value = Entry.SENDING
            try {
                block().also {
                    if (it.isSuccess) {
                        _entry.value = Entry.DONE
                        delay(celebrationMs)
                    }
                }
            } finally {
                _entry.value = Entry.IDLE
            }
        }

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
    /** El editor de foto, medidas y personaje. */
    fun saveProfileSetup(userId: String, answers: SetupAnswers) {
        repository.updateBody(userId, answers)
        _editingBodyProfile.value = false
    }

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** El registro del coach o su publicación: la pantalla se queda hasta que se guarde. */
    fun saveCoachSetup(userId: String, answers: SetupAnswers, profile: CoachProfile, publish: Boolean) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            try {
                if (repository.saveCoachSetup(userId, answers, profile, publish)) _editingStep.value = null
            } finally {
                _saving.value = false
            }
        }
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
