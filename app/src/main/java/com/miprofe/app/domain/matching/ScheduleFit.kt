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

    /** Días pedidos que caben y que no, en orden de semana. */
    data class DayFit(val fit: List<Slot>, val miss: List<Slot>)

    /** null en los mismos casos que [note]. Un día cabe si caben todas sus horas. */
    fun days(proposed: String, marked: Set<Pair<String, String>>): DayFit? {
        val slots = Schedule.parse(proposed) ?: return null
        val mine = marked.flatMap { (day, range) -> Schedule.parse("$day $range").orEmpty() }
            .groupBy { it.day }
            .mapValues { (_, ranges) -> merge(ranges) }
        if (mine.isEmpty()) return null
        val missing = slots.filterNot { slot -> mine[slot.day].orEmpty().any { slot.start >= it.start && slot.end <= it.end } }
            .map { it.day }.toSet()
        val (miss, fit) = slots.sortedBy { Schedule.DAYS.indexOf(it.day) }.partition { it.day in missing }
        return DayFit(fit, miss)
    }

    fun line(days: DayFit): String = when {
        days.miss.isEmpty() -> "Cabe en tu semana"
        days.fit.isEmpty() -> "No tienes libre esas horas"
        else -> "Tienes libre ${name(days.fit)}, ${name(days.miss)} no"
    }

    private val DAY_NAMES = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

    private fun name(slots: List<Slot>): String {
        val names = slots.map { it.day }.distinct().map { "el " + DAY_NAMES[Schedule.DAYS.indexOf(it)] }
        return if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString(", ") + " y " + names.last()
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

        fun said(proposed: String) = days(proposed, marked)?.let(::line)
        check(said("LUN y MIE 18:00-19:30") == "Cabe en tu semana")
        check(said("LUN y JUE 18:00-19:00") == "Tienes libre el lunes, el jueves no")
        check(said("VIE, MIE, JUE y LUN 18:00-19:00") == "Tienes libre el lunes y el miércoles, el jueves y el viernes no")
        check(said("JUE 17:00-21:00") == "No tienes libre esas horas")
        check(said("LUN 18:00-19:00, LUN 22:00-23:00") == "No tienes libre esas horas")
        check(said("lunes por la noche") == null && days("LUN 17:00-21:00", emptySet()) == null)
        check(days("LUN y JUE 18:00-19:00", marked)!!.fit == listOf(Slot("LUN", 1080, 1140)))
    }
}
