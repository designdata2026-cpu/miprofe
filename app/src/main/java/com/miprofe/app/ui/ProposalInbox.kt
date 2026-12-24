package com.miprofe.app.ui

import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.miprofe.app.data.repository.MiProfeRepository
import com.miprofe.app.data.repository.ProposalResult
import com.miprofe.app.domain.model.ConnectionProposal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Estado de la bandeja de propuestas, igual para alumno y coach. */
class ProposalInbox(private val repository: MiProfeRepository, private val scope: CoroutineScope) {
    /** 0 pendientes, 1 aceptadas, 2 todas. */
    var filter by mutableIntStateOf(0)
    /** La que espera la confirmación en la hoja. */
    var accepting by mutableStateOf<ConnectionProposal?>(null)
        private set
    /** La que se está contraofertando; [countered] avisa que la hoja ya puede bajar. */
    var countering by mutableStateOf<ConnectionProposal?>(null)
        private set
    var countered by mutableStateOf(false)
        private set
    /** La que se va a terminar; [ended] avisa que el diálogo ya puede cerrarse. */
    var ending by mutableStateOf<ConnectionProposal?>(null)
        private set
    var ended by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    /** La aceptación ya quedó guardada: el botón muestra el visto antes del círculo. */
    var saved by mutableStateOf(false)
        private set
    /** Por qué no se pudo lo último que se intentó en la hoja. */
    var problem by mutableStateOf<ProposalResult?>(null)
        private set
    var celebrating by mutableStateOf<ConnectionProposal?>(null)
        private set
    /** Rechazada en pantalla y sin guardar: las reglas no dejan volver atrás. */
    var rejecting by mutableStateOf<ConnectionProposal?>(null)
        private set

    fun askAccept(proposal: ConnectionProposal) {
        commitReject()
        problem = null
        accepting = proposal
    }

    fun askCounter(proposal: ConnectionProposal) {
        commitReject()
        problem = null
        countered = false
        countering = proposal
    }

    fun askEnd(proposal: ConnectionProposal) {
        commitReject()
        problem = null
        ended = false
        ending = proposal
    }

    fun cancelEnd() {
        ending = null
    }

    fun end() {
        val proposal = ending ?: return
        val me = repository.uiState.value.currentUser?.id ?: return
        if (saving) return
        saving = true
        problem = null
        scope.launch {
            val ok = repository.endTraining(proposal.otherId(me))
            saving = false
            if (ok) ended = true else problem = ProposalResult.FALLO
        }
    }

    fun cancelCounter() {
        countering = null
    }

    fun counter(priceCop: Int, schedule: String) {
        val proposal = countering ?: return
        if (saving) return
        saving = true
        problem = null
        scope.launch {
            val result = repository.counterProposal(proposal, priceCop, schedule)
            saving = false
            if (result == ProposalResult.OK) countered = true else problem = result
        }
    }

    fun cancelAccept() {
        accepting = null
    }

    fun accept() {
        val proposal = accepting ?: return
        if (saving || saved) return
        saving = true
        problem = null
        scope.launch {
            val result = repository.acceptProposal(proposal)
            saving = false
            // La hoja sigue debajo mientras el círculo de la celebración crece desde su botón.
            if (result != ProposalResult.OK) {
                problem = result
                return@launch
            }
            saved = true
            delay(450)
            celebrating = proposal
            saved = false
        }
    }

    fun closeCelebration() {
        accepting = null
        celebrating = null
        filter = 1
    }

    fun reject(proposal: ConnectionProposal) {
        commitReject()
        rejecting = proposal
    }

    fun undoReject() {
        rejecting = null
    }

    fun commitReject() {
        val proposal = rejecting ?: return
        rejecting = null
        repository.rejectProposal(proposal.id)
    }
}
