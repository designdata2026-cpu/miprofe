package com.miprofe.app.domain.matching

/** Una franja semanal, en minutos desde medianoche. */
data class Slot(val day: String, val start: Int, val end: Int)

/** El único lector y escritor de horario_propuesto: "LUN y MIE 18:00-19:30, SAB 08:00-09:00". */
object Schedule {
    val DAYS = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB", "DOM")
    private val NAMES = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
    private const val DAY = "(?:LUN|MAR|MI[EÉ]|JUE|VIE|S[AÁ]B|DOM)"
    private val GROUP = Regex(
        "($DAY(?:(?:\\s*,\\s*|\\s+y\\s+)$DAY)*)\\s+(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})",
        RegexOption.IGNORE_CASE
    )
    private val ONE_DAY = Regex(DAY, RegexOption.IGNORE_CASE)
    private val SEPARATORS = Regex("[\\s,;]*")

    /** null si es texto libre o alguna parte no se entiende: no se adivina. */
    fun parse(text: String): List<Slot>? {
        val slots = mutableListOf<Slot>()
        var read = 0
        for (match in GROUP.findAll(text)) {
            if (!SEPARATORS.matches(text.substring(read, match.range.first))) return null
            read = match.range.last + 1
            val (days, h1, m1, h2, m2) = match.destructured
            val start = h1.toInt() * 60 + m1.toInt()
            val end = h2.toInt() * 60 + m2.toInt()
            if (m1.toInt() > 59 || m2.toInt() > 59 || start >= end || end > 24 * 60) return null
            ONE_DAY.findAll(days).forEach {
                slots += Slot(it.value.uppercase().replace('É', 'E').replace('Á', 'A'), start, end)
            }
        }
        if (!SEPARATORS.matches(text.substring(read))) return null
        return slots.distinct().ifEmpty { null }
    }

    fun write(slots: List<Slot>): String = byHour(slots).joinToString(", ") { (days, start, end) ->
        "${join(days)} ${clock(start)}-${clock(end)}"
    }

    /** "Lun y mié, 6:00 a 7:30 p. m."; el texto libre sale tal cual. */
    fun show(text: String): String {
        val slots = parse(text) ?: return text
        return byHour(slots).joinToString("; ") { (days, start, end) ->
            val from = time(start)
            val to = time(end)
            val suffix = from.takeLast(5)
            val range = if (to.endsWith(suffix)) "${from.dropLast(6)} a $to" else "$from a $to"
            "${join(days.map { NAMES[DAYS.indexOf(it)] })}, $range"
        }.replaceFirstChar { it.uppercase() }
    }

    /** "6:00 p. m.", con espacios que no dejan partir la hora en dos líneas. */
    fun time(minutes: Int): String {
        val hour = minutes / 60 % 24
        return "${(hour + 11) % 12 + 1}:${two(minutes % 60)} ${if (hour < 12) "a. m." else "p. m."}".replace(' ', '\u00a0')
    }

    /** Junta los días que comparten hora, en orden de semana. */
    private fun byHour(slots: List<Slot>): List<Triple<List<String>, Int, Int>> =
        slots.distinct().groupBy { it.start to it.end }
            .map { (hour, same) -> Triple(same.map { it.day }.sortedBy(DAYS::indexOf), hour.first, hour.second) }
            .sortedWith(compareBy({ DAYS.indexOf(it.first.first()) }, { it.second }))

    private fun join(days: List<String>): String =
        if (days.size < 2) days.joinToString() else days.dropLast(1).joinToString(", ") + " y " + days.last()

    private fun two(n: Int) = n.toString().padStart(2, '0')

    private fun clock(minutes: Int) = "${two(minutes / 60)}:${two(minutes % 60)}"

    private fun plain(text: String) = show(text).replace('\u00a0', ' ')

    fun selfCheck() {
        val both = listOf(Slot("LUN", 1080, 1170), Slot("MIE", 1080, 1170))
        check(parse("LUN y MIE 18:00-19:30") == both)
        check(parse("LUN 18:00-19:30, MIÉ 18:00-19:30") == both)
        val long = both + Slot("VIE", 1080, 1170) + Slot("SAB", 480, 540)
        check(write(long) == "LUN, MIE y VIE 18:00-19:30, SAB 08:00-09:00")
        check(parse(write(long))!!.toSet() == long.toSet())
        check(plain("LUN y MIE 18:00-19:30") == "Lun y mié, 6:00 a 7:30 p. m.")
        check(plain("SAB 11:00-12:30") == "Sáb, 11:00 a. m. a 12:30 p. m.")
        check(show("Los martes temprano") == "Los martes temprano")
        check(parse("lunes en la noche") == null && parse("LUN 19:00-18:00") == null && parse("") == null)
        check(parse("LUN 18:00-19:00 o JUE 18:00-19:00") == null)
    }
}
