package com.miprofe.app.domain.catalog

import com.miprofe.app.domain.model.AdminReport
import com.miprofe.app.domain.model.ConnectionProposal
import com.miprofe.app.domain.model.ProposalStatus

/** Los motivos son los mismos que dejan pasar las reglas. */
object Reports {
    const val TRAINER = "entrenador"
    const val OTHER = "otra"
    const val ELSEWHERE = "Otra parte"
    const val MAX_TEXT = 500

    private val app = listOf("se_cerro" to "Se cerró la app", "no_carga" to "Algo no carga")
    private val needsAccepted = listOf("no_llego" to "No llegó a la sesión", "cobro_distinto" to "Cobró distinto a lo acordado")
    private val always = listOf("mal_trato" to "Me trató mal", "perfil_falso" to "Su perfil no es real")

    fun choices(student: Boolean): List<Pair<String, String>> =
        app + listOfNotNull((TRAINER to "Un entrenador").takeIf { student }, OTHER to "Otra cosa")

    fun coachReasons(accepted: Boolean) = if (accepted) needsAccepted + always else always

    fun label(motivo: String): String =
        (app + (OTHER to "Otra cosa") + needsAccepted + always).firstOrNull { it.first == motivo }?.second ?: motivo

    /** Una propuesta por coach con quien el alumno tiene alguna: la aceptada manda, si no la más nueva. */
    fun coachesOf(proposals: List<ConnectionProposal>, studentId: String): List<Pair<String, ConnectionProposal>> =
        proposals.filter { it.emisorId == studentId || it.receptorId == studentId }
            .sortedWith(compareByDescending<ConnectionProposal> { it.estado == ProposalStatus.ACEPTADA }.thenByDescending { it.fechaCreacion })
            .distinctBy { it.otherId(studentId) }
            .sortedByDescending { it.fechaCreacion }
            .map { it.otherId(studentId) to it }

    fun complete(choice: String?, place: String?, coach: ConnectionProposal?, reason: String?, text: String): Boolean = when (choice) {
        null -> false
        OTHER -> text.isNotBlank()
        TRAINER -> coach != null && coachReasons(coach.estado == ProposalStatus.ACEPTADA).any { it.first == reason }
        else -> place != null
    }

    fun unseen(reports: List<AdminReport>, userId: String, seen: Set<String>?): List<String> =
        if (seen == null) emptyList()
        else reports.filter { it.reportadoPorId == userId && it.estado == "resuelto" && it.id !in seen }.map { it.id }

    fun selfCheck() {
        fun p(id: String, coach: String, estado: ProposalStatus, at: Long) =
            ConnectionProposal(id = id, emisorId = "a", receptorId = coach, estado = estado, fechaCreacion = at)
        val old = p("1", "c", ProposalStatus.ACEPTADA, 1)
        val new = p("2", "c", ProposalStatus.PENDIENTE, 2)
        check(coachesOf(listOf(new, old, p("3", "d", ProposalStatus.RECHAZADA, 3)), "a").map { it.second.id } == listOf("3", "1"))
        check(!complete(TRAINER, null, new, "no_llego", ""))
        check(complete(TRAINER, null, new, "mal_trato", ""))
        check(complete(TRAINER, null, old, "no_llego", ""))
        check(!complete(OTHER, null, null, null, "  "))
        check(!complete("no_carga", null, null, null, "x") && complete("no_carga", ELSEWHERE, null, null, ""))
        check(choices(false).none { it.first == TRAINER })
        val done = AdminReport(id = "r", reportadoPorId = "a", estado = "resuelto")
        check(unseen(listOf(done), "a", null).isEmpty() && unseen(listOf(done), "a", emptySet()) == listOf("r"))
        check(unseen(listOf(done), "a", setOf("r")).isEmpty() && unseen(listOf(done), "b", emptySet()).isEmpty())
    }
}
