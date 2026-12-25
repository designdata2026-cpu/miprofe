package com.miprofe.app.domain.matching

import com.miprofe.app.domain.model.mainRateCop
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import kotlin.math.*

/**
 * Motor de búsqueda, cálculo geoespacial (Haversine) y recomendaciones de Mi Profe V1 Beta.
 */
object MatchingEngine {

    private const val EARTH_RADIUS_KM = 6371.0

    /**
     * Fórmula de Haversine:
     * d = 2r * arcsin(sqrt(sin²(Δφ/2) + cos(φ1) * cos(φ2) * sin²(Δλ/2)))
     */
    fun haversineKm(a: GeoLocation, b: GeoLocation): Double {
        val lat1 = Math.toRadians(a.latitud)
        val lat2 = Math.toRadians(b.latitud)
        val dLat = Math.toRadians(b.latitud - a.latitud)
        val dLon = Math.toRadians(b.longitud - a.longitud)

        val h = sin(dLat / 2).pow(2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(min(1.0, sqrt(h)))
    }

    /**
     * Valida cobertura geoespacial según modalidad (Sección 4.2):
     * - En domicilio: pertenencia del barrio del alumno dentro de zonas_cobertura del coach.
     * - En presencial: distancia lineal <= maxDistanceKm O pertenencia en zonas_cobertura.
     * - En virtual: cobertura total.
     */
    fun checksCoverage(
        coachUser: User,
        coachProfile: CoachProfile,
        studentLocation: GeoLocation,
        modality: TrainingModality,
        maxDistanceKm: Double
    ): Pair<Boolean, Double> {
        val distance = haversineKm(coachUser.ubicacionBase, studentLocation)
        val inZones = coachProfile.zonasCobertura.any {
            GymCatalogs.sameZone(it, studentLocation.barrio) || GymCatalogs.sameZone(it, studentLocation.ciudad)
        }
        val covers = when (modality) {
            TrainingModality.VIRTUAL -> true
            TrainingModality.DOMICILIO -> inZones || distance <= maxDistanceKm
            TrainingModality.PRESENCIAL -> distance <= maxDistanceKm || inZones
        }
        return covers to distance
    }

    fun effectiveRateCop(profile: CoachProfile, modality: TrainingModality): Int {
        val base = when (modality) {
            TrainingModality.PRESENCIAL -> profile.tarifas.sesionPresencialCop
            TrainingModality.DOMICILIO -> profile.tarifas.sesionPresencialCop
            TrainingModality.VIRTUAL -> profile.tarifas.asesoriaVirtualCop ?: profile.tarifas.sesionPresencialCop
        }
        val discount = profile.descuentoActivo
        if (!discount.habilitado || discount.valor <= 0.0) return base
        return when (discount.tipo) {
            DiscountType.PORCENTAJE -> (base * (1.0 - discount.valor / 100.0)).toInt().coerceAtLeast(0)
            DiscountType.MONTO_FIJO -> (base - discount.valor.toInt()).coerceAtLeast(0)
        }
    }

    /** Lo que se cobra en [zone]; con menos de tres coaches no se dice: sería el precio de alguien. */
    fun zoneRates(coaches: Collection<CoachProfile>, zone: String, modality: TrainingModality): Pair<Int, Int>? {
        val rates = coaches
            .filter { coach -> !coach.borrador && modality in coach.modalidades && coach.zonasCobertura.any { GymCatalogs.sameZone(it, zone) } }
            .map { effectiveRateCop(it, modality) }
            .filter { it > 0 }
        return if (zone.isNotBlank() && rates.size >= 3) rates.min() to rates.max() else null
    }

    /** El precio de antes, si [effective] trae descuento; si no, null. */
    fun usualRateCop(profile: CoachProfile, effective: Int): Int? = profile.modalidades
        .ifEmpty { listOf(TrainingModality.PRESENCIAL) }
        .firstOrNull { effectiveRateCop(profile, it) == effective }
        ?.let { effectiveRateCop(profile.copy(descuentoActivo = ActiveDiscount()), it) }
        ?.takeIf { it > effective }

    fun selfCheck() {
        val rates = CoachRates(sesionPresencialCop = 30000)
        val virtual = CoachProfile(modalidades = listOf(TrainingModality.VIRTUAL), tarifas = rates)
        check(virtual.mainRateCop == 30000 && effectiveRateCop(virtual, TrainingModality.VIRTUAL) == 30000)
        check(virtual.copy(tarifas = rates.copy(asesoriaVirtualCop = 20000)).mainRateCop == 20000)
        val near = listOf(40000, 70000, 55000).map {
            CoachProfile(zonasCobertura = listOf("Sabaneta"), tarifas = CoachRates(sesionPresencialCop = it))
        }
        check(zoneRates(near.take(2), "Sabaneta", TrainingModality.PRESENCIAL) == null)
        check(zoneRates(near, "Sabaneta", TrainingModality.PRESENCIAL) == (40000 to 70000))
        check(zoneRates(near, "Sabaneta", TrainingModality.VIRTUAL) == null)
        val coach = CoachProfile(
            modalidades = listOf(TrainingModality.PRESENCIAL),
            tarifas = CoachRates(sesionPresencialCop = 50000),
            descuentoActivo = ActiveDiscount(habilitado = true, tipo = DiscountType.MONTO_FIJO, valor = 10000.0)
        )
        check(usualRateCop(coach, 40000) == 50000)
        check(usualRateCop(coach.copy(descuentoActivo = ActiveDiscount()), 50000) == null)
    }

    fun hasScheduleOverlap(
        coachSchedules: List<DaySchedule>,
        studentSchedules: List<StudentSchedule>
    ): Boolean {
        if (studentSchedules.isEmpty()) return true
        return studentSchedules.any { st ->
            coachSchedules.any { cs ->
                cs.dia.equals(st.dia, ignoreCase = true) &&
                    cs.franjas.any { it.equals(st.franja, ignoreCase = true) }
            }
        }
    }

    /**
     * Explorador y motor de búsqueda cruzada para el Panel del Alumno.
     */
    fun searchCoaches(
        coaches: List<Pair<User, CoachProfile>>,
        studentLocation: GeoLocation,
        studentSchedules: List<StudentSchedule>,
        specialtyFilter: String?,
        modality: TrainingModality?,
        maxBudgetCop: Int,
        minExperienceYears: Int,
        maxDistanceKm: Double
    ): List<CoachSearchResult> {
        return coaches
            .filter { (user, _) ->
                user.activo &&
                    user.rol == UserRole.COACH &&
                    user.estadoVerificacion != VerificationStatus.RECHAZADO
            }
            .mapNotNull { (user, profile) ->
                if (!specialtyFilter.isNullOrBlank() && !profile.especialidades.contains(specialtyFilter)) {
                    return@mapNotNull null
                }
                if ((profile.anosExperiencia ?: 0) < minExperienceYears) return@mapNotNull null

                // Sin modalidad elegida vale cualquiera de las que ofrece el coach.
                val (rate, distance) = profile.modalidades
                    .filter { modality == null || it == modality }
                    .firstNotNullOfOrNull { offered ->
                        val rate = effectiveRateCop(profile, offered)
                        val (covers, distance) = checksCoverage(user, profile, studentLocation, offered, maxDistanceKm)
                        (rate to distance).takeIf { rate <= maxBudgetCop && covers }
                    } ?: return@mapNotNull null

                val scheduleMatch = hasScheduleOverlap(profile.disponibilidadHoraria, studentSchedules)
                CoachSearchResult(
                    user = user,
                    profile = profile,
                    distanciaKm = distance,
                    cubreZona = true,
                    coincideHorario = scheduleMatch,
                    tarifaEfectivaCop = rate
                )
            }
            .sortedWith(
                compareBy<CoachSearchResult, User>(CoachVisibility.order(modality == TrainingModality.VIRTUAL)) { it.user }
                    .thenByDescending { it.coincideHorario }
                    .thenBy { if (modality == TrainingModality.VIRTUAL) 0.0 else it.distanciaKm }
                    .thenBy { it.tarifaEfectivaCop }
            )
    }

    /**
     * Algoritmo de recomendación para coaches (Sección 4.2):
     * Sugerible = ¬(tiene_coach_activo) ∧ (especialidades_interes ∩ especialidades_coach ≠ ∅) ∧ (zona ∨ horario_compatible = true)
     */
    fun suggestStudentsForCoach(
        coachUser: User,
        coachProfile: CoachProfile,
        students: List<Pair<User, StudentProfile>>
    ): List<StudentSuggestion> {
        return students
            .filter { (user, profile) ->
                user.activo &&
                    user.rol == UserRole.ALUMNO &&
                    !profile.tieneCoachActivo
            }
            .mapNotNull { (user, profile) ->
                // Con "No sé, sugiéreme" no hay disciplina: se usa la meta.
                val interests = profile.especialidadesInteres
                    .ifEmpty { Suggestions.goalBranches[profile.objetivo].orEmpty() }
                val commonSpecialties = interests.intersect(coachProfile.especialidades.toSet()).toList()
                if (commonSpecialties.isEmpty()) return@mapNotNull null

                val zoneMatch = profile.zonasPreferidas.any { z ->
                    coachProfile.zonasCobertura.any { GymCatalogs.sameZone(it, z) }
                } || coachProfile.zonasCobertura.any { GymCatalogs.sameZone(it, user.ubicacionBase.barrio) }

                // Por horas y no por texto, como la semana del Resumen.
                val theirs = CoachWeek.studentSlots(profile.horariosDisponibles)
                val scheduleMatch = theirs.isEmpty() ||
                    CoachWeek.overlaps(CoachWeek.coachSlots(coachProfile.disponibilidadHoraria), theirs)

                if (!zoneMatch && !scheduleMatch) return@mapNotNull null

                StudentSuggestion(
                    user = user,
                    profile = profile,
                    especialidadesComunes = commonSpecialties,
                    coincideZona = zoneMatch,
                    coincideHorario = scheduleMatch
                )
            }
    }
}
