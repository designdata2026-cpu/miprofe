package com.miprofe.app.domain.matching

/** Si el horario de una propuesta cabe dentro de las franjas que alguien marcó. */
object ScheduleFit {
    /** null si no hay franjas marcadas o el horario es texto libre: no se adivina. */
    fun note(proposed: String, marked: Set<Pair<String, String>>): String? {
        val slots = Schedule.parse(proposed) ?: return null
        val mine = marked.flatMap { (day, range) -> Schedule.parse("$day $range").orEmpty() }
            .groupBy { it.day }
            .mapValues { (_, ranges) -> merge(ranges) }
        if (mine.isEmpty()) return null
        val fit = slots.count { slot -> mine[slot.day].orEmpty().any { slot.start >= it.start && slot.end <= it.end } }
        return when (fit) {
            slots.size -> "Cabe en las horas que marcaste"
            0 -> "No está en las horas que marcaste"
            else -> "Caben $fit de ${slots.size} días en las horas que marcaste"
        }
    }

    /** Dos franjas seguidas cuentan como una. */
    private fun merge(ranges: List<Slot>): List<Slot> =
        ranges.sortedBy { it.start }.fold(emptyList()) { done, next ->
            val last = done.lastOrNull()
            if (last != null && next.start <= last.end) done.dropLast(1) + last.copy(end = maxOf(last.end, next.end))
            else done + next
        }

    fun selfCheck() {
        val marked = setOf("LUN" to "17:00-21:00", "MIE" to "17:00-21:00", "SAB" to "06:00-09:00", "SAB" to "09:00-12:00")
        check(note("LUN y MIE 18:00-19:30", marked) == "Cabe en las horas que marcaste")
        check(note("SAB 08:00-10:00", marked) == "Cabe en las horas que marcaste")
        check(note("JUE 17:00-21:00", marked) == "No está en las horas que marcaste")
        check(note("LUN 18:00-19:00, JUE 18:00-19:00", marked)!!.startsWith("Caben 1 de 2"))
        check(note("LUN 20:30-21:30", marked) == "No está en las horas que marcaste")
        check(note("lunes por la noche", marked) == null)
        check(note("LUN 17:00-21:00", emptySet()) == null)
    }
}
