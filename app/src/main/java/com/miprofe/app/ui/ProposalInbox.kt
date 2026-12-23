package com.miprofe.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.miprofe.app.data.repository.MiProfeRepository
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
    var saving by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var celebrating by mutableStateOf<ConnectionProposal?>(null)
        private set
    /** Rechazada en pantalla y sin guardar: las reglas no dejan volver atrás. */
    var rejecting by mutableStateOf<ConnectionProposal?>(null)
        private set

    fun askAccept(proposal: ConnectionProposal) {
        commitReject()
        failed = false
        accepting = proposal
    }

    fun cancelAccept() {
        accepting = null
    }

    fun accept() {
        val proposal = accepting ?: return
        if (saving) return
        saving = true
        failed = false
        scope.launch {
            val ok = repository.acceptProposal(proposal.id)
            saving = false
            if (ok) {
                accepting = null
                celebrating = proposal
            } else failed = true
        }
    }

    fun closeCelebration() {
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
