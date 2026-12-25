package com.miprofe.app.domain.matching

import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.StudentQuestions
import com.miprofe.app.domain.model.*

/**
 * Qué tanto coincide un coach con lo que el alumno respondió, y por qué.
 * Se calcula en el celular del alumno: usa sus molestias, así que nada de esto se guarda ni se envía.
 */
data class CoachMatch(
    val user: User,
    val profile: CoachProfile,
    val rateCop: Int,
    val score: Double,
    val met: Int,
    val asked: Int,
    val reason: String
)

/** Lo que se afloja cuando hay menos de [Suggestions.ENOUGH] resultados, en este orden. */
enum class Relax { HORARIO, PRESUPUESTO, ZONA, VIRTUAL }

data class Suggested(val matches: List<CoachMatch>, val relaxed: List<Relax>, val strictCount: Int) {
    /** Qué se aflojó, para decírselo al alumno. */
    val notice: String?
        get() = relaxed.joinToString(" ") {
            when (it) {
                Relax.HORARIO ->
                    if (strictCount == 0) "No hay nadie en tu horario exacto, estos son los más cercanos."
                    else "Hay pocos en tu horario exacto, así que sumamos otros horarios."
                Relax.PRESUPUESTO -> "Incluimos tarifas hasta 20 % por encima de tu presupuesto."
                Relax.ZONA -> "Incluimos profes de zonas vecinas."
                Relax.VIRTUAL -> "Incluimos asesoría virtual."
            }
        }.ifBlank { null }
}

object Suggestions {
    const val ENOUGH = 3
    private const val NEIGHBOR_KM = 4.0
    private const val REHAB = "rehabilitacion_fisica"

    /** Qué especialidades sirven para cada meta. */
    val goalBranches: Map<String, List<String>> = mapOf(
        "perdida_grasa" to listOf("perdida_grasa", "funcional", "recomposicion_corporal"),
        "hipertrofia" to listOf("hipertrofia", "recomposicion_corporal"),
        "fuerza_maxima" to listOf("fuerza", "preparacion_fisica"),
        "acondicionamiento_funcional" to listOf("funcional", "preparacion_fisica"),
        "recomposicion_corporal" to listOf("recomposicion_corporal", "hipertrofia", "perdida_grasa"),
        REHAB to listOf(REHAB),
        "iniciacion_principiantes" to listOf("hipertrofia", "fuerza", "funcional")
    )

    /** Hasta [limit] coaches; afloja filtros en orden mientras no haya [ENOUGH]. */
    fun suggest(
        coaches: List<Pair<User, CoachProfile>>,
        me: User,
        profile: StudentProfile,
        health: HealthData?,
        limit: Int = 5
    ): Suggested {
        val published = coaches.filter { (user, _) ->
            user.rol == UserRole.COACH && user.activo && user.perfilCompletado
        }
        val found = LinkedHashMap<String, CoachMatch>()
        val relaxed = mutableSetOf<Relax>()
        var strictCount = 0
        for (stage in 0..Relax.entries.size) {
            val off = Relax.entries.take(stage).toSet()
            val added = published
                .filter { it.first.id !in found }
                .mapNotNull { (user, coach) ->
                    passingModality(user, coach, me, profile, off)?.let { judge(user, coach, me, profile, health, it) }
                }
                .sortedWith(order(profile))
            added.forEach { found[it.user.id] = it }
            if (stage == 0) strictCount = added.size
            // Solo se anuncia lo que algún coach de este paso necesitó de verdad.
            relaxed += off.filter { step ->
                added.any { passingModality(it.user, it.profile, me, profile, off - step) == null }
            }
            if (found.size >= ENOUGH) break
        }
        val ranked = found.values.sortedWith(compareBy<CoachMatch, User>(CoachVisibility.order(profile.modalidadPreferida == TrainingModality.VIRTUAL)) { it.user })
        return Suggested(ranked.take(limit), relaxed.sorted(), strictCount)
    }

    /** La coincidencia de un coach que ya salió en una búsqueda, cumpla o no los filtros. */
    fun evaluate(user: User, coach: CoachProfile, me: User, profile: StudentProfile, health: HealthData?): CoachMatch {
        val offered = coach.modalidades.filter { profile.modalidadPreferida == null || it == profile.modalidadPreferida }
            .ifEmpty { coach.modalidades }
        val modality = offered.firstOrNull { it == TrainingModality.VIRTUAL || covers(user, coach, me) }
            ?: offered.firstOrNull() ?: TrainingModality.PRESENCIAL
        return judge(user, coach, me, profile, health, modality)
    }

    private fun order(profile: StudentProfile): Comparator<CoachMatch> {
        // De lo que se puede pedir en un profe, los coaches hoy solo declaran los años.
        val experience = "experiencia" in profile.estiloProfe
        return compareByDescending<CoachMatch> { it.score }
            .thenByDescending { if (experience) it.profile.anosExperiencia ?: 0 else 0 }
            .thenByDescending { it.user.estadoVerificacion == VerificationStatus.VERIFICADO }
            .thenBy { it.rateCop }
    }

    private fun passingModality(
        user: User,
        coach: CoachProfile,
        me: User,
        profile: StudentProfile,
        off: Set<Relax>
    ): TrainingModality? {
        fun relaxed(step: Relax) = step in off
        if (!relaxed(Relax.HORARIO) &&
            !MatchingEngine.hasScheduleOverlap(coach.disponibilidadHoraria, profile.horariosDisponibles)
        ) return null
        val top = profile.presupuestoMaxCop?.let { if (relaxed(Relax.PRESUPUESTO)) it * 6 / 5 else it }
        return coach.modalidades.firstOrNull { modality ->
            val virtual = modality == TrainingModality.VIRTUAL
            val wanted = profile.modalidadPreferida == null || modality == profile.modalidadPreferida ||
                (virtual && relaxed(Relax.VIRTUAL))
            val reachable = virtual || me.ubicacionBase.barrio.isBlank() || covers(user, coach, me) ||
                (relaxed(Relax.ZONA) && neighbors(user, coach, me))
            wanted && reachable && (top == null || MatchingEngine.effectiveRateCop(coach, modality) <= top)
        }
    }

    private fun covers(user: User, coach: CoachProfile, me: User): Boolean {
        val zone = me.ubicacionBase.barrio
        return zone.isNotBlank() &&
            (coach.zonasCobertura + user.ubicacionBase.barrio).any { it.isNotBlank() && GymCatalogs.sameZone(it, zone) }
    }

    /** Vecina: los centros de las dos zonas están a [NEIGHBOR_KM] o menos. */
    private fun neighbors(user: User, coach: CoachProfile, me: User): Boolean {
        fun center(name: String) = GymCatalogs.zoneById(GymCatalogs.zoneIdOf(name))
            ?.let { GeoLocation(it.latitud, it.longitud) }
        val mine = center(me.ubicacionBase.barrio) ?: return false
        return (coach.zonasCobertura + user.ubicacionBase.barrio).mapNotNull(::center)
            .any { MatchingEngine.haversineKm(mine, it) <= NEIGHBOR_KM }
    }

    private class Criterion(val weight: Int, val points: Int, val met: Boolean, val phrase: String)

    private fun judge(
        user: User,
        coach: CoachProfile,
        me: User,
        profile: StudentProfile,
        health: HealthData?,
        modality: TrainingModality
    ): CoachMatch {
        val rate = MatchingEngine.effectiveRateCop(coach, modality)
        val teaches = coach.especialidades
        fun name(key: String) = GymCatalogs.especialidadLabel(key).lowercase()
        val criteria = mutableListOf<Criterion>()

        val wanted = profile.especialidadesInteres.ifEmpty { listOf(profile.disciplinaDeseada) }
            .filter { it.isNotBlank() && it != StudentQuestions.NO_SE }
        val strong = wanted.firstOrNull { it in teaches && it in coach.fuertes }
        val discipline = strong ?: wanted.firstOrNull { it in teaches }
        val branches = goalBranches[profile.objetivo]
        val branch = branches?.firstOrNull { it == discipline } ?: branches?.firstOrNull { it in teaches }
        val sore = health != null && (health.molestias.isNotEmpty() || health.nota.isNotBlank())
        val rehab = sore && REHAB in teaches

        if (sore) {
            val zone = health!!.molestias.firstOrNull { it.zona != "otra" }?.zona
                ?.let { key -> StudentQuestions.zonasCuerpo.firstOrNull { it.key == key }?.label?.lowercase() }
            val about = if (zone == null) "" else " de tu $zone"
            criteria += Criterion(15, if (rehab) 15 else 0, rehab, "trabaja rehabilitación y movilidad por lo que nos contaste$about")
        }
        if (wanted.isNotEmpty()) {
            // Fuerte vale 30 de 30; solo enseñarla, 22.
            val phrase = when {
                discipline == null -> ""
                discipline == REHAB && rehab -> ""
                strong != null -> "es fuerte en ${name(strong)}"
                discipline == branch -> "enseña ${name(discipline)}, justo para tu meta"
                else -> "enseña ${name(discipline)} como quieres"
            }
            val points = if (strong != null) 30 else if (discipline != null) 22 else 0
            criteria += Criterion(30, points, discipline != null, phrase)
        }
        if (branches != null) {
            // Si ya se dijo en la disciplina o en las molestias, no se repite.
            val said = branch != null && (branch == discipline || (branch == REHAB && rehab))
            val phrase = if (branch == null || said) "" else "trabaja ${name(branch)} para tu meta"
            criteria += Criterion(25, if (branch != null) 25 else 0, branch != null, phrase)
        }
        if (profile.horariosDisponibles.isNotEmpty()) {
            val slot = profile.horariosDisponibles.firstOrNull { mine ->
                coach.disponibilidadHoraria.any { it.dia.equals(mine.dia, true) && mine.franja in it.franjas }
            }
            criteria += Criterion(10, if (slot != null) 10 else 0, slot != null, slot?.let { "tiene libre ${spoken(it)}, como tú" }.orEmpty())
        }
        val zone = me.ubicacionBase.barrio
        if (zone.isNotBlank() && modality != TrainingModality.VIRTUAL) {
            val inZone = covers(user, coach, me)
            val points = if (inZone) 10 else if (neighbors(user, coach, me)) 5 else 0
            criteria += Criterion(10, points, inZone, if (inZone) "cubre $zone" else "")
        }
        profile.presupuestoMaxCop?.let { budget ->
            val fits = rate <= budget
            val phrase = if (modality == TrainingModality.DOMICILIO) "va a domicilio y cabe en tu presupuesto"
            else "cabe en tu presupuesto"
            criteria += Criterion(10, if (fits) 10 else 0, fits, if (fits) phrase else "")
        }

        val best = criteria.filter { it.points > 0 && it.phrase.isNotBlank() }
            .sortedByDescending { it.points }
            .take(2)
            .map { it.phrase }
        // Ninguna tarjeta sale sin motivo: sin coincidencias, se dice algo que el coach declaró.
        val reason = best.joinToString(" y ").ifBlank {
            teaches.firstOrNull()?.let { "trabaja ${name(it)}" } ?: "ofrece ${modality.label.lowercase()}"
        }
        val total = criteria.sumOf { it.weight }
        return CoachMatch(
            user = user,
            profile = coach,
            rateCop = rate,
            score = if (total == 0) 0.0 else criteria.sumOf { it.points }.toDouble() / total,
            met = criteria.count { it.met },
            asked = criteria.size,
            reason = reason.replaceFirstChar { it.uppercase() } + "."
        )
    }

    private fun spoken(slot: StudentSchedule): String {
        val day = when (slot.dia.uppercase()) {
            "LUN" -> "el lunes"
            "MAR" -> "el martes"
            "MIE" -> "el miércoles"
            "JUE" -> "el jueves"
            "VIE" -> "el viernes"
            "SAB" -> "el sábado"
            else -> "el domingo"
        }
        val hour = slot.franja.take(2).toIntOrNull() ?: 0
        return "$day en la " + if (hour < 12) "mañana" else if (hour < 17) "tarde" else "noche"
    }

    fun selfCheck() {
        fun zoneUser(id: String, zone: String) = User(
            id = id, rol = UserRole.COACH, estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(barrio = zone)
        )
        fun coach(
            id: String,
            zone: String = "Belén",
            slot: String = "17:00-21:00",
            price: Int = 50000,
            vararg specs: String = arrayOf("hipertrofia")
        ) = zoneUser(id, zone) to CoachProfile(
            userId = id, especialidades = specs.toList(), zonasCobertura = listOf(zone),
            disponibilidadHoraria = listOf(DaySchedule("LUN", listOf(slot))),
            tarifas = CoachRates(sesionPresencialCop = price, asesoriaVirtualCop = price)
        )
        val me = User(id = "me", ubicacionBase = GeoLocation(barrio = "Belén"))
        val profile = StudentProfile(
            objetivo = "hipertrofia", especialidadesInteres = listOf("hipertrofia"),
            horariosDisponibles = listOf(StudentSchedule("LUN", "17:00-21:00")),
            presupuestoMaxCop = 50000, modalidadPreferida = TrainingModality.PRESENCIAL
        )
        fun run(vararg c: Pair<User, CoachProfile>, p: StudentProfile = profile) = suggest(c.toList(), me, p, null)

        // Puntaje: 22 de 30 en disciplina y el resto completo.
        val full = run(coach("a")).matches.single()
        check(full.asked == 5 && full.met == 5 && full.score == 77.0 / 85)
        check(full.reason == "Enseña hipertrofia, justo para tu meta y tiene libre el lunes en la noche, como tú.")

        // Si es uno de sus fuertes, la disciplina vale completa y se dice.
        val expert = coach("f").let { (u, p) -> u to p.copy(fuertes = listOf("hipertrofia")) }
        val best = run(expert).matches.single()
        check(best.score == 1.0 && best.reason.startsWith("Es fuerte en hipertrofia"))

        // Lo saltado no resta, y "No sé" cuenta como no respondido.
        val only = StudentProfile(objetivo = "hipertrofia", disciplinaDeseada = StudentQuestions.NO_SE)
        val some = suggest(listOf(coach("a")), User(id = "me", ubicacionBase = GeoLocation(barrio = "")), only, null)
        check(some.matches.single().let { it.asked == 1 && it.score == 1.0 })

        // Sin ninguna coincidencia igual hay motivo.
        val none = evaluate(zoneUser("z", "Bello"), coach("z", "Bello").second, me, StudentProfile(), null)
        check(none.reason == "Trabaja hipertrofia.")

        // Molestias: cuentan solo si el coach declara rehabilitación.
        val sore = HealthData(listOf(Molestia("rodilla", true)))
        val rehab = coach("r", specs = arrayOf("rehabilitacion_fisica"))
        check(evaluate(rehab.first, rehab.second, me, profile, sore).reason.startsWith("Trabaja rehabilitación y movilidad por lo que nos contaste de tu rodilla"))
        check("rodilla" !in evaluate(full.user, full.profile, me, profile, sore).reason)

        // Cada paso al aflojar.
        check(run(coach("a"), coach("b"), coach("c"), coach("d", slot = "06:00-09:00")).let { it.relaxed.isEmpty() && it.matches.size == 3 })
        check(run(coach("a", slot = "06:00-09:00")).let { it.relaxed == listOf(Relax.HORARIO) && it.notice!!.startsWith("No hay nadie") })
        check(run(coach("a", price = 60000)).relaxed == listOf(Relax.PRESUPUESTO))
        check(run(coach("a", price = 61000)).matches.isEmpty())
        check(run(coach("a", zone = "Guayabal")).relaxed == listOf(Relax.ZONA))
        check(run(coach("a", zone = "Bello")).matches.isEmpty())
        val remote = coach("v", zone = "Bello").let { (u, p) -> u to p.copy(modalidades = listOf(TrainingModality.VIRTUAL)) }
        check(run(remote).relaxed == listOf(Relax.VIRTUAL))
        check(run(coach("a", zone = "Guayabal", price = 60000)).relaxed == listOf(Relax.PRESUPUESTO, Relax.ZONA))
        check(suggest(emptyList(), me, profile, null).matches.isEmpty())
        val unreviewed = coach("n").let { (u, p) -> u.copy(estadoVerificacion = VerificationStatus.PENDIENTE) to p }
        check(run(unreviewed, coach("a", price = 60000)).matches.map { it.user.id } == listOf("a", "n"))
        check(suggest(listOf(unreviewed, coach("a")), me, profile, null, limit = 1).matches.single().user.id == "a")
    }
}
