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
        upcoming(proposals, me, now).firstOrNull()

    /** Las de hoy a seis días, en orden de fecha y hora. */
    fun week(proposals: List<ConnectionProposal>, me: String, now: ZonedDateTime): List<Session> {
        val limit = now.withZoneSameInstant(ZONE).toLocalDate().plusDays(7)
        return upcoming(proposals, me, now).filter { it.date < limit }
    }

    private fun upcoming(proposals: List<ConnectionProposal>, me: String, now: ZonedDateTime): List<Session> =
        proposals.filter { it.activa && (it.emisorId == me || it.receptorId == me) }
            .groupBy { it.otherId(me) }
            .flatMap { (_, same) -> repetitions(same.maxBy { it.fechaCreacion }, now.withZoneSameInstant(ZONE)) }
            .sortedWith(compareBy({ it.date }, { it.start }))

    /** La siguiente vez de cada franja; nada si el horario no se entiende o alguna pasa de dos horas. */
    private fun repetitions(proposal: ConnectionProposal, now: ZonedDateTime): List<Session> {
        val slots = Schedule.parse(proposal.horarioPropuesto) ?: return emptyList()
        if (slots.any { it.end - it.start > MAX_MINUTES }) return emptyList()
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
        }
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

        // La semana: dos coaches, varios días, una que ya pasó hoy, una terminada y un horario que no se entiende.
        val all = listOf(
            accepted("a", "x", "MIE y VIE 06:00-07:00"),
            accepted("b", "y", "LUN 06:00-07:00, MAR 18:00-19:00, DOM 08:00-09:00"),
            accepted("c", "z", "MAR 08:00-09:00").copy(terminadaPor = "z"),
            accepted("d", "w", "cuando pueda")
        )
        val days = week(all, "yo", now).map { it.proposal.id to it.date.dayOfMonth }
        // El lunes a las 6:00 a. m. ya pasó: su próxima vez es el 28, fuera de la semana.
        check(days == listOf("b" to 22, "a" to 23, "a" to 25, "b" to 27))
        check(week(all, "yo", now).first() == find(all, "yo", now))
    }
}
