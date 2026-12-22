package com.miprofe.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.miprofe.app.MiProfeApplication
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.data.ai.GeminiAssistant
import com.miprofe.app.data.repository.MiProfeRepository
import com.miprofe.app.domain.model.CoachSearchResult
import com.miprofe.app.domain.model.StudentProfile
import com.miprofe.app.domain.model.TrainingModality
import com.miprofe.app.domain.model.User
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** La clave separa el estado de cada usuario: otra cuenta no hereda filtros ni comparados. */
@Composable
inline fun <reified VM : ViewModel> panelViewModel(
    key: String,
    crossinline create: (MiProfeRepository) -> VM
): VM = viewModel(
    key = key,
    factory = viewModelFactory {
        initializer { create((this[APPLICATION_KEY] as MiProfeApplication).container.repository) }
    }
)

class StudentViewModel(private val repository: MiProfeRepository, userId: String) : ViewModel() {

    // null = sin filtro propio, se usa la preferencia del perfil.
    var modalityOverride by mutableStateOf<TrainingModality?>(null)
    var budgetOverride by mutableStateOf<String?>(null)
    // Permite filtrar por "cualquier modalidad" aunque el perfil tenga una.
    var modalityFiltered by mutableStateOf(false)
    var filterSpecialty by mutableStateOf<String?>(null)
    var minExpYears by mutableIntStateOf(0)
    var maxDistanceKm by mutableDoubleStateOf(15.0)
    var inboxFilterIndex by mutableIntStateOf(0)

    var comparedCoachIds by mutableStateOf(emptyList<String>())
        private set
    var aiInsights by mutableStateOf(emptyMap<String, String>())
        private set
    var loadingInsightFor by mutableStateOf<String?>(null)
        private set

    val updateProfile = repository::updateStudentProfile
    val publishOpenRequest = repository::publishOpenRequest
    val sendProposal = repository::sendConnectionProposal
    val respondToProposal = repository::respondToProposal
    val correctMyData = repository::correctMyData
    val removeMeasures = repository::removeMeasures
    val removeExactLocation = repository::removeExactLocation
    val removeHealth = repository::removeHealth

    // En el scope del ViewModel: al borrar, la pantalla se va antes de que termine.
    suspend fun deleteAccount(password: String): Result<Unit> =
        viewModelScope.async { repository.deleteAccount(password) }.await()

    init {
        // Al cambiar el perfil, modalidad y presupuesto vuelven a sus nuevas preferencias.
        viewModelScope.launch {
            repository.uiState.map { it.studentProfiles[userId] }.distinctUntilChanged().drop(1).collect {
                modalityOverride = null
                modalityFiltered = false
                budgetOverride = null
            }
        }
        // La disciplina que respondió entra puesta en los filtros.
        viewModelScope.launch {
            repository.uiState.map { it.studentProfiles[userId]?.disciplinaDeseada }.distinctUntilChanged().collect { wanted ->
                filterSpecialty = wanted?.takeIf { key -> GymCatalogs.especialidadesGimnasio.any { it.key == key } }
            }
        }
    }

    fun toggleCompared(coachId: String) {
        comparedCoachIds = when {
            coachId in comparedCoachIds -> comparedCoachIds - coachId
            comparedCoachIds.size < 3 -> comparedCoachIds + coachId
            else -> comparedCoachIds
        }
    }

    fun clearCompared() {
        comparedCoachIds = emptyList()
    }

    fun askInsight(student: User, profile: StudentProfile, coach: CoachSearchResult) {
        loadingInsightFor = coach.user.id
        viewModelScope.launch {
            val reply = GeminiAssistant.suggestMatchInsight(
                studentUser = student,
                studentProfile = profile,
                coachUser = coach.user,
                coachProfile = coach.profile,
                distanceKm = coach.distanciaKm
            )
            aiInsights = aiInsights + (coach.user.id to reply.getOrElse {
                "No se pudo consultar Gemini: ${it.message}"
            })
            loadingInsightFor = null
        }
    }
}

class CoachViewModel(private val repository: MiProfeRepository) : ViewModel() {
    var proposalsFilterIndex by mutableIntStateOf(0)

    val updateProfile = repository::updateCoachProfile
    val sendProposal = repository::sendConnectionProposal
    val respondToProposal = repository::respondToProposal
    val correctMyData = repository::correctMyData
    val removeMeasures = repository::removeMeasures
    val removeExactLocation = repository::removeExactLocation

    // En el scope del ViewModel: al borrar, la pantalla se va antes de que termine.
    suspend fun deleteAccount(password: String): Result<Unit> =
        viewModelScope.async { repository.deleteAccount(password) }.await()
}

class AdminViewModel(repository: MiProfeRepository) : ViewModel() {
    val verifyCoach = repository::verifyCoach
    val toggleUserActive = repository::toggleUserActive
    val resolveReport = repository::resolveReport
    val addCatalogSpecialty = repository::addCatalogSpecialty
}
