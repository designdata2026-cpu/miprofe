package com.miprofe.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.miprofe.app.data.repository.MiProfeRepository
import com.miprofe.app.domain.catalog.Reports
import com.miprofe.app.domain.model.AdminReport
import com.miprofe.app.domain.model.ConnectionProposal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Vive en el ViewModel: al girar no se pierde lo escrito ni el envío en curso. */
class ReportForm(private val repository: MiProfeRepository, private val scope: CoroutineScope) {
    var open by mutableStateOf(false)
        private set
    var choice by mutableStateOf<String?>(null)
    var place by mutableStateOf<String?>(null)
    var coachId by mutableStateOf<String?>(null)
    var reason by mutableStateOf<String?>(null)
    var text by mutableStateOf("")
    var sending by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var done by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    // El mismo id en cada reintento: un envío que sí llegó no se repite.
    private var id = ""

    val dirty: Boolean get() = !done && (choice != null || text.isNotBlank())

    fun start() {
        choice = null
        place = null
        coachId = null
        reason = null
        text = ""
        sending = false
        saved = false
        done = false
        failed = false
        id = repository.newReportId()
        open = true
    }

    fun close() {
        open = false
    }

    fun send(coach: ConnectionProposal?) {
        if (sending || saved) return
        val motive = choice ?: return
        val trainer = motive == Reports.TRAINER
        val report = AdminReport(
            id = id,
            tipo = if (trainer) "coach" else "app",
            motivo = if (trainer) reason ?: return else motive,
            detalle = text.trim(),
            coachId = if (trainer) coachId.orEmpty() else "",
            propuestaId = if (trainer) coach?.id ?: return else "",
            pantalla = if (trainer || motive == Reports.OTHER) "" else place.orEmpty()
        )
        sending = true
        failed = false
        scope.launch {
            val sent = repository.sendReport(report)
            if (id != report.id) return@launch
            sending = false
            if (sent) {
                saved = true
                delay(700)
                if (id == report.id) done = true
            } else failed = true
        }
    }
}
