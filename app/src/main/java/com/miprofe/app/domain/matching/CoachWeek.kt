package com.miprofe.app.domain.matching

import com.miprofe.app.domain.model.*

/** El Resumen del coach: a quién proponerle y en qué horas coinciden. */
object CoachWeek {
    enum class Cell { NONE, FREE, BOTH }

    private val DAY_NAMES = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

    fun coachSlots(list: List<DaySchedule>): List<Slot> =
        list.flatMap { day -> day.franjas.flatMap { Schedule.parse("${day.dia} $it").orEmpty() } }

    fun studentSlots(list: List<StudentSchedule>): List<Slot> =
        list.flatMap { Schedule.parse("${it.dia} ${it.franja}").orEmpty() }

    private fun common(a: Slot, b: Slot): Slot? {
        val start = maxOf(a.start, b.start)
        val end = minOf(a.end, b.end)
        return if (a.day == b.day && start < end) Slot(a.day, start, end) else null
    }

    fun overlaps(coach: List<Slot>, student: List<Slot>): Boolean =
        coach.any { c -> student.any { common(c, it) != null } }

    fun cell(box: Slot, coach: List<Slot>, student: List<Slot>): Cell {
        val free = coach.mapNotNull { common(it, box) }
        return when {
            free.isEmpty() -> Cell.NONE
            overlaps(free, student) -> Cell.BOTH
            else -> Cell.FREE
        }
    }

    /** La hora que sí cruza; si ninguna cruza, una del coach. Sin horario del alumno no se adivina. */
    fun proposalSchedule(coach: List<Slot>, student: List<Slot>): String {
        if (student.isEmpty()) return ""
        val slot = student.firstOrNull { overlaps(coach, listOf(it)) }
        return slot?.let { Schedule.write(listOf(it)) } ?: firstFree(coach)
    }

    /** La primera franja de la semana del coach; vacío si no ha marcado ninguna. */
    fun firstFree(coach: List<Slot>): String =
        coach.minByOrNull { Schedule.DAYS.indexOf(it.day) * 1440 + it.start }?.let { Schedule.write(listOf(it)) }.orEmpty()

    /** Ya entrena con este coach o tiene una propuesta sin responder con él. */
    fun taken(proposals: List<ConnectionProposal>, me: String): Set<String> =
        proposals.filter { (it.emisorId == me || it.receptorId == me) && (it.activa || it.estado == ProposalStatus.PENDIENTE) }
            .map { it.otherId(me) }.toSet()

    /** "Hipertrofia y fuerza, lunes y miércoles en la noche. Paga hasta $70.000." */
    fun pitch(what: List<String>, student: List<Slot>, budget: String?): String {
        val topics = join(what.mapIndexed { i, it -> if (i == 0) it else it.replaceFirstChar(Char::lowercase) })
        val times = student.groupBy {
            when {
                it.start < 12 * 60 -> "en la mañana"
                it.start < 17 * 60 -> "en la tarde"
                else -> "en la noche"
            }
        }.entries.joinToString("; ") { (part, slots) ->
            join(slots.map { Schedule.DAYS.indexOf(it.day) }.distinct().sorted().map { DAY_NAMES[it] }) + " " + part
        }
        val first = listOf(topics, times).filter { it.isNotEmpty() }.joinToString(", ").replaceFirstChar(Char::uppercase)
        return listOfNotNull(first.takeIf { it.isNotEmpty() }?.let { "$it." }, budget?.let { "Paga hasta $it." }).joinToString(" ")
    }

    private fun join(items: List<String>): String =
        if (items.size < 2) items.joinToString() else items.dropLast(1).joinToString(", ") + " y " + items.last()

    fun selfCheck() {
        val coach = coachSlots(listOf(DaySchedule("MIE", listOf("17:00-21:00")), DaySchedule("LUN", listOf("06:00-09:00"))))
        val night = studentSlots(listOf(StudentSchedule("MIE", "18:00-20:00")))
        check(overlaps(coach, night))
        check(!overlaps(coach, studentSlots(listOf(StudentSchedule("MIE", "09:00-12:00")))))
        check(cell(Slot("MIE", 1020, 1260), coach, night) == Cell.BOTH)
        check(cell(Slot("LUN", 360, 540), coach, night) == Cell.FREE)
        check(cell(Slot("LUN", 540, 720), coach, night) == Cell.NONE)
        check(proposalSchedule(coach, night) == "MIE 18:00-20:00")
        check(proposalSchedule(coach, studentSlots(listOf(StudentSchedule("JUE", "18:00-20:00")))) == "LUN 06:00-09:00")
        check(proposalSchedule(coach, emptyList()) == "")
        val both = studentSlots(listOf(StudentSchedule("MIE", "17:00-21:00"), StudentSchedule("LUN", "17:00-21:00")))
        check(pitch(listOf("Hipertrofia", "Fuerza"), both, "$70.000") == "Hipertrofia y fuerza, lunes y miércoles en la noche. Paga hasta $70.000.")
        check(pitch(listOf("Fuerza"), emptyList(), null) == "Fuerza.")
        fun proposal(to: String, state: ProposalStatus) =
            ConnectionProposal(id = to, emisorId = "c", receptorId = to, estado = state)
        val all = listOf(proposal("a", ProposalStatus.ACEPTADA), proposal("b", ProposalStatus.PENDIENTE), proposal("d", ProposalStatus.RECHAZADA))
        check(taken(all, "c") == setOf("a", "b"))
    }
}
