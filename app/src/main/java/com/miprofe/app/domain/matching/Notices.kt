package com.miprofe.app.domain.matching

import com.miprofe.app.domain.model.AdminReport
import com.miprofe.app.domain.model.ConnectionProposal
import com.miprofe.app.domain.model.ProposalStatus

enum class NoticeKind { PROPUESTA, CONTRAOFERTA, ACEPTADA, RECHAZADA, TERMINADA, REPORTE }

/** [proposal] es null en los reportes revisados. */
data class Notice(val kind: NoticeKind, val key: String, val proposal: ConnectionProposal?, val isNew: Boolean)

/** La lista de la campana: sale de las propuestas y reportes que ya se escuchan. */
object Notices {

    /** Cada cambio de la propuesta da otra clave, así que vuelve a ser un aviso nuevo. */
    fun key(p: ConnectionProposal) = "${p.id}|${p.estado.key}|${p.contraofertaron.size}|${p.terminada}"

    /** Con [seen] o [seenReports] en null todavía no se sabe qué se vio: nada cuenta como nuevo. */
    fun of(
        proposals: List<ConnectionProposal>,
        reports: List<AdminReport>,
        me: String,
        seen: Set<String>?,
        seenReports: Set<String>?
    ): List<Notice> {
        val fromProposals = proposals.sortedByDescending { it.fechaCreacion }.mapNotNull { p ->
            val kind = kind(p, me) ?: return@mapNotNull null
            val key = key(p)
            Notice(kind, key, p, seen != null && key !in seen)
        }
        val fromReports = reports.filter { it.reportadoPorId == me && it.estado == "resuelto" }.map {
            Notice(NoticeKind.REPORTE, it.id, null, seenReports != null && it.id !in seenReports)
        }
        return fromProposals + fromReports
    }

    /** Lo ya cerrado cuando se estrena la campana: nace visto. */
    fun closedKeys(proposals: List<ConnectionProposal>): List<String> =
        proposals.filter { it.estado != ProposalStatus.PENDIENTE || it.terminada }.map(::key)

    /** El filtro de la bandeja donde está: 0 pendientes, 1 aceptadas, 2 todas. */
    fun filterFor(p: ConnectionProposal) = when {
        p.estado == ProposalStatus.PENDIENTE -> 0
        p.activa -> 1
        else -> 2
    }

    private fun kind(p: ConnectionProposal, me: String): NoticeKind? = when {
        p.emisorId != me && p.receptorId != me -> null
        p.terminada -> NoticeKind.TERMINADA.takeIf { p.terminadaPor != me }
        p.estado == ProposalStatus.PENDIENTE -> when {
            p.decideId != me -> null
            p.contraofertaron.isEmpty() -> NoticeKind.PROPUESTA
            else -> NoticeKind.CONTRAOFERTA
        }
        // Contestó quien tenía el turno.
        p.decideId == me -> null
        p.estado == ProposalStatus.ACEPTADA -> NoticeKind.ACEPTADA
        else -> NoticeKind.RECHAZADA
    }

    fun selfCheck() {
        fun p(estado: ProposalStatus, turno: String = "", counters: List<String> = emptyList(), endedBy: String = "") =
            ConnectionProposal(
                id = "p", emisorId = "a", receptorId = "b", estado = estado, turnoDe = turno, contraofertaron = counters,
                terminadaPor = endedBy, terminadaEn = if (endedBy.isEmpty()) null else 1L
            )
        fun kinds(p: ConnectionProposal, me: String) = of(listOf(p), emptyList(), me, emptySet(), emptySet()).map { it.kind }
        val pending = p(ProposalStatus.PENDIENTE)
        check(kinds(pending, "b") == listOf(NoticeKind.PROPUESTA) && kinds(pending, "a").isEmpty() && kinds(pending, "x").isEmpty())
        val countered = p(ProposalStatus.PENDIENTE, turno = "a", counters = listOf("b"))
        check(kinds(countered, "a") == listOf(NoticeKind.CONTRAOFERTA) && kinds(countered, "b").isEmpty())
        check(kinds(p(ProposalStatus.ACEPTADA), "a") == listOf(NoticeKind.ACEPTADA) && kinds(p(ProposalStatus.ACEPTADA), "b").isEmpty())
        check(kinds(p(ProposalStatus.RECHAZADA, turno = "a"), "b") == listOf(NoticeKind.RECHAZADA))
        val ended = p(ProposalStatus.ACEPTADA, endedBy = "b")
        check(kinds(ended, "a") == listOf(NoticeKind.TERMINADA) && kinds(ended, "b").isEmpty())
        check(listOf(pending, countered, p(ProposalStatus.ACEPTADA), ended).map(::key).distinct().size == 4)
        check(closedKeys(listOf(pending, ended)) == listOf(key(ended)))
        check(filterFor(pending) == 0 && filterFor(p(ProposalStatus.ACEPTADA)) == 1 && filterFor(ended) == 2)
        check(of(listOf(pending), emptyList(), "b", null, null).none { it.isNew })
        check(of(listOf(pending), emptyList(), "b", setOf(key(pending)), null).none { it.isNew })
        val report = AdminReport(id = "r", reportadoPorId = "a", estado = "resuelto")
        check(of(emptyList(), listOf(report), "a", emptySet(), emptySet()).single().isNew)
        check(!of(emptyList(), listOf(report), "a", emptySet(), setOf("r")).single().isNew)
        check(of(emptyList(), listOf(report), "b", emptySet(), emptySet()).isEmpty())
    }
}
