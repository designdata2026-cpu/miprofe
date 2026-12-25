package com.miprofe.app.domain.catalog

import com.miprofe.app.domain.model.AdminReport
import java.text.Normalizer

/** Lo que el administrador ve junto: los reportes de un entrenador o un mismo error de la app. */
data class ReportGroup(val key: String, val reports: List<AdminReport>) {
    /** El más nuevo. */
    val first get() = reports.first()
    val ids get() = reports.map { it.id }
    val latest get() = first.creadoEn

    /** Los de cuentas borradas no se distinguen entre sí: cuentan como una sola persona. */
    val people get() = reports.map { it.reportadoPorId }.distinct().size

    val inRepair get() = reports.any { it.estado == "en_arreglo" }
    val lastText get() = reports.firstOrNull { it.detalle.isNotBlank() }?.detalle
    val versions get() = reports.map { it.version }.filter { it.isNotBlank() }.distinct().sorted()

    val title: String
        get() {
            val where = first.pantalla.let {
                when (it) {
                    "" -> ""
                    Reports.ELSEWHERE -> " en otra parte"
                    else -> " en $it"
                }
            }
            return when (first.motivo) {
                "se_cerro" -> "La app se cierra$where"
                "no_carga" -> "Algo no carga$where"
                else -> Reports.label(first.motivo)
            }
        }
}

data class ZoneCount(val name: String, val students: Int, val coaches: Int)

object AdminBoard {
    private val words = listOf("un", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve")

    fun word(n: Int): String = words.getOrNull(n - 1) ?: n.toString()

    const val MAX_REASON = 300

    /** La clave de una especialidad sale de su nombre: minúsculas, sin tildes y espacios como _. */
    fun specialtyKey(name: String): String =
        Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("\\s+"), "_")

    fun join(names: List<String>): String =
        if (names.size == 1) names[0] else names.dropLast(1).joinToString(", ") + " y " + names.last()

    fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

    private fun open(reports: List<AdminReport>, type: String) =
        reports.filter { it.tipo == type && it.estado != "resuelto" }.sortedByDescending { it.creadoEn }

    /** Primero a quien más personas distintas reportaron. */
    fun coachCases(reports: List<AdminReport>): List<ReportGroup> =
        open(reports, "coach").groupBy { it.coachId }.map { ReportGroup(it.key, it.value) }
            .sortedWith(compareByDescending<ReportGroup> { it.people }.thenByDescending { it.reports.size }.thenByDescending { it.latest })

    private fun issueKey(r: AdminReport) = if (r.motivo == Reports.OTHER) r.id else "${r.motivo}|${r.pantalla}"

    /** Por motivo y pantalla; cada "Otra cosa" va sola. Los nuevos primero. */
    fun appIssues(reports: List<AdminReport>): List<ReportGroup> =
        open(reports, "app").groupBy(::issueKey).map { ReportGroup(it.key, it.value) }
            .sortedWith(compareBy<ReportGroup> { it.inRepair }.thenByDescending { it.people }.thenByDescending { it.latest })

    /** Lo cerrado, junto por caso y día de cierre; lo último primero. */
    fun resolved(reports: List<AdminReport>, type: String, dayOf: (Long) -> Long): List<ReportGroup> =
        reports.filter { it.tipo == type && it.estado == "resuelto" }
            .sortedByDescending { it.resueltoEn ?: 0 }
            .groupBy { (if (type == "coach") it.coachId else issueKey(it)) to dayOf(it.resueltoEn ?: 0) }
            .map { ReportGroup("${it.key.first}|${it.key.second}", it.value) }

    fun caseSentence(case: ReportGroup): String {
        val days = (case.reports.maxOf { it.creadoEn } - case.reports.minOf { it.creadoEn }) / 86_400
        val span = if (days == 0L) "el mismo día" else "en ${count(days.toInt(), "día", "días")}"
        return when {
            case.reports.size == 1 -> "Es de un solo alumno."
            case.people == 1 -> "Son del mismo alumno, $span."
            else -> "Son de ${word(case.people)} alumnos distintos, $span."
        }
    }

    private fun names(zones: List<ZoneCount>) = join(zones.map { it.name })

    /** Título y explicación; primero donde hay alumnos sin quién los atienda. */
    fun zoneNote(zones: List<ZoneCount>): Pair<String, String>? {
        val needCoaches = zones.filter { it.students > it.coaches }.sortedByDescending { it.students - it.coaches }.take(2)
        if (needCoaches.isNotEmpty()) return "Faltan coaches en ${names(needCoaches)}." to "Hay más alumnos que coaches."
        val needPeople = zones.filter { it.coaches > 0 && it.students == 0 }.sortedByDescending { it.coaches }.take(2)
        if (needPeople.isNotEmpty()) return "Falta gente en ${names(needPeople)}." to "Hay coaches y ningún alumno."
        return null
    }

    fun selfCheck() {
        check(specialtyKey("  Pérdida de  Grasa ") == "perdida_de_grasa")
        fun r(id: String, by: String, coach: String = "", motivo: String = "mal_trato", at: Long = 0, screen: String = "", state: String = "abierto") =
            AdminReport(id = id, tipo = if (coach.isEmpty()) "app" else "coach", motivo = motivo, reportadoPorId = by, coachId = coach, pantalla = screen, creadoEn = at, estado = state)
        val cases = coachCases(listOf(r("1", "a", "x"), r("2", "a", "x"), r("3", "a", "x"), r("4", "a", "y"), r("5", "b", "y", at = 9 * 86_400)))
        check(cases.map { it.key } == listOf("y", "x"))
        check(caseSentence(cases[0]) == "Son de dos alumnos distintos, en 9 días.")
        check(caseSentence(cases[1]) == "Son del mismo alumno, el mismo día.")
        check(ReportGroup("", listOf(r("1", ""), r("2", ""))).people == 1)
        val issues = appIssues(
            listOf(
                r("1", "a", motivo = "se_cerro", screen = "Explorar", state = "en_arreglo"),
                r("2", "b", motivo = "se_cerro", screen = "Explorar"),
                r("3", "a", motivo = Reports.OTHER),
                r("4", "b", motivo = Reports.OTHER),
                r("5", "b", motivo = "no_carga", screen = "Perfil", state = "resuelto")
            )
        )
        check(issues.size == 3 && issues.last().inRepair && issues.last().people == 2)
        check(issues.last().title == "La app se cierra en Explorar")
        check(zoneNote(listOf(ZoneCount("A", 0, 2), ZoneCount("B", 1, 0)))?.first == "Faltan coaches en B.")
        check(zoneNote(listOf(ZoneCount("A", 0, 2), ZoneCount("B", 0, 1)))?.first == "Falta gente en A y B.")
        check(zoneNote(listOf(ZoneCount("A", 1, 1))) == null)
    }
}
