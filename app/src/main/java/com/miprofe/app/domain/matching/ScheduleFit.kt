package com.miprofe.app.domain.matching

/** Si el horario de una propuesta cabe en las franjas que alguien marcó. */
object ScheduleFit {
    private val SLOT = Regex("(LUN|MAR|MIE|JUE|VIE|SAB|DOM)\\s+(\\d{2}:\\d{2}-\\d{2}:\\d{2})", RegexOption.IGNORE_CASE)

    /** null si no hay franjas marcadas o el horario es texto libre: no se adivina. */
    fun note(proposed: String, marked: Set<Pair<String, String>>): String? {
        val parts = proposed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val slots = parts.mapNotNull { part ->
            SLOT.matchEntire(part)?.let { it.groupValues[1].uppercase() to it.groupValues[2] }
        }
        if (marked.isEmpty() || slots.isEmpty() || slots.size != parts.size) return null
        val mine = marked.map { it.first.uppercase() to it.second }.toSet()
        return when (val fit = slots.count { it in mine }) {
            slots.size -> "Cabe en las horas que marcaste"
            0 -> "No está en las horas que marcaste"
            else -> "Caben $fit de ${slots.size} franjas en las horas que marcaste"
        }
    }

    fun selfCheck() {
        val marked = setOf("LUN" to "17:00-21:00", "MIE" to "17:00-21:00")
        check(note("LUN 17:00-21:00, MIE 17:00-21:00", marked) == "Cabe en las horas que marcaste")
        check(note("JUE 17:00-21:00", marked) == "No está en las horas que marcaste")
        check(note("LUN 17:00-21:00, JUE 17:00-21:00", marked)!!.startsWith("Caben 1 de 2"))
        check(note("lunes por la noche", marked) == null)
        check(note("LUN 17:00-21:00", emptySet()) == null)
    }
}
