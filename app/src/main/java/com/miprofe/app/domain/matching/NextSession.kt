package com.miprofe.app.domain.matching

import com.miprofe.app.domain.model.ConnectionProposal
import com.miprofe.app.domain.model.ProposalStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** La sesión que viene. [day] es "Hoy", "Mañana" o el día corto; [start] y [end], minutos del día. */
data class Session(
    val proposal: ConnectionProposal,
    val date: LocalDate,
    val day: String,
    val start: Int,
    val end: Int,
    val ongoing: Boolean
)

/** La propuesta aceptada se repite cada semana, en hora de Bogotá. */
object NextSession {
    val ZONE: ZoneId = ZoneId.of("America/Bogota")
    private const val MAX_MINUTES = 120
    private val SHORT = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

    /** La más cercana; de cada persona solo cuenta la última aceptada. */
    fun find(proposals: List<ConnectionProposal>, me: String, now: ZonedDateTime): Session? =
        proposals.filter { it.activa && (it.emisorId == me || it.receptorId == me) }
            .groupBy { it.otherId(me) }
            .mapNotNull { (_, same) -> next(same.maxBy { it.fechaCreacion }, now.withZoneSameInstant(ZONE)) }
            .minWithOrNull(compareBy({ it.date }, { it.start }))

    /** null si el horario no se entiende o alguna franja pasa de dos horas. */
    private fun next(proposal: ConnectionProposal, now: ZonedDateTime): Session? {
        val slots = Schedule.parse(proposal.horarioPropuesto) ?: return null
        if (slots.any { it.end - it.start > MAX_MINUTES }) return null
        val today = now.toLocalDate()
        val minute = now.hour * 60 + now.minute
        return slots.map { slot ->
            val weekday = DayOfWeek.of(Schedule.DAYS.indexOf(slot.day) + 1)
            var date = today.with(TemporalAdjusters.nextOrSame(weekday))
            if (date == today && slot.end <= minute) date = date.plusWeeks(1)
            val day = when (date) {
                today -> "Hoy"
                today.plusDays(1) -> "Mañana"
                else -> SHORT[weekday.value - 1]
            }
            Session(proposal, date, day, slot.start, slot.end, date == today && slot.start <= minute)
        }.minWithOrNull(compareBy({ it.date }, { it.start }))
    }

    fun selfCheck() {
        fun accepted(id: String, other: String, schedule: String, created: Long = 1) = ConnectionProposal(
            id = id, emisorId = "yo", receptorId = other, horarioPropuesto = schedule,
            estado = ProposalStatus.ACEPTADA, fechaCreacion = created
        )
        // Lunes 21 de diciembre de 2026, 6:30 p. m. en Bogotá.
        val now = ZonedDateTime.of(2026, 12, 21, 18, 30, 0, 0, ZONE)
        fun at(vararg p: ConnectionProposal) = find(p.toList(), "yo", now)

        check(at(accepted("a", "x", "LUN 18:00-19:30"))!!.let { it.ongoing && it.day == "Hoy" })
        check(at(accepted("a", "x", "MAR 06:00-07:00"))!!.day == "Mañana")
        check(at(accepted("a", "x", "LUN 17:00-18:30"))!!.let { it.day == "Lun" && it.date.dayOfMonth == 28 })
        check(at(accepted("a", "x", "JUE 06:00-07:00"), accepted("b", "y", "MIE 06:00-07:00"))!!.proposal.id == "b")
        check(at(accepted("a", "x", "MAR 06:00-07:00", 1), accepted("b", "x", "VIE 06:00-07:00", 2))!!.proposal.id == "b")
        check(at(accepted("a", "x", "LUN 17:00-21:00")) == null)
        check(at(accepted("a", "x", "los lunes")) == null)
        check(at(accepted("a", "x", "MAR 06:00-07:00").copy(terminadaPor = "x")) == null)
        // Otra zona horaria del teléfono no cambia la hora de Bogotá.
        check(find(listOf(accepted("a", "x", "LUN 18:00-19:30")), "yo", now.withZoneSameInstant(ZoneId.of("Europe/Madrid")))!!.ongoing)
    }
}
