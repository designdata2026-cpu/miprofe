package com.miprofe.app.domain.matching

import com.miprofe.app.domain.model.*

/** Las respuestas del coach convertidas en su cuenta, y lo que falta para publicarla. */
object Publication {
    /** [step] es el paso del registro donde se arregla. */
    data class Missing(val text: String, val step: Int)

    fun missing(coach: CoachProfile, zone: String, verified: Boolean): List<Missing> = buildList {
        val modes = coach.modalidades
        if (coach.especialidades.isEmpty()) add(Missing("Elige al menos una especialidad", 1))
        if (modes.isEmpty()) add(Missing("Elige dónde das clase", 2))
        if (modes.any { it != TrainingModality.VIRTUAL } && zone.isBlank()) add(Missing("Elige tu zona base", 2))
        if (TrainingModality.DOMICILIO in modes && coach.zonasCobertura.isEmpty()) {
            add(Missing("Elige a qué zonas vas a domicilio", 2))
        }
        if (!verified && modes == listOf(TrainingModality.DOMICILIO)) add(Missing("Suma gimnasio o virtual para publicar ya.", 2))
        if (coach.mainRateCop <= 0) add(Missing("Pon tu tarifa por sesión", 4))
    }

    fun user(before: User, answers: SetupAnswers): User = before.copy(
        fotoPerfilUri = answers.fotoPerfilUri,
        generoCuerpo = answers.generoCuerpo,
        avatar = answers.avatar,
        figuraFija = answers.figuraFija,
        // Solo virtual no tiene zona.
        ubicacionBase = if (answers.modalidades == listOf(TrainingModality.VIRTUAL)) GeoLocation(barrio = "", ciudad = "")
        else answers.ubicacion,
        perfilCompletado = true
    )

    fun coach(before: CoachProfile, answers: SetupAnswers): CoachProfile {
        val modes = answers.modalidades
        val virtualOnly = modes == listOf(TrainingModality.VIRTUAL)
        val coverage = answers.zonasCobertura.takeIf { TrainingModality.DOMICILIO in modes }.orEmpty()
        return before.copy(
            especialidades = answers.especialidades,
            fuertes = answers.fuertes.filter { it in answers.especialidades }.take(3),
            frase = answers.frase.trim().take(90),
            ofertaInicial = answers.ofertaInicial,
            modalidades = modes,
            zonasCobertura = if (virtualOnly) emptyList()
            else (coverage + answers.ubicacion.barrio).filter { it.isNotBlank() }.distinct(),
            disponibilidadHoraria = answers.horarios.groupBy { it.first }
                .map { (day, slots) -> DaySchedule(day, slots.map { it.second }) },
            tarifas = CoachRates(
                sesionPresencialCop = answers.presupuestoCop,
                paqueteMensualCop = answers.paqueteCop,
                asesoriaVirtualCop = answers.virtualCop.takeIf { !virtualOnly && TrainingModality.VIRTUAL in modes }
            )
        )
    }

    /** Lo ya guardado, como si lo acabara de responder. */
    fun answers(user: User, coach: CoachProfile) = SetupAnswers(
        fotoPerfilUri = user.fotoPerfilUri,
        pesoKg = user.pesoKg,
        estaturaCm = user.estaturaCm,
        generoCuerpo = user.generoCuerpo,
        avatar = user.avatar,
        figuraFija = user.figuraFija,
        ubicacion = user.ubicacionBase,
        objetivo = "hipertrofia",
        especialidades = coach.especialidades,
        presupuestoCop = coach.mainRateCop,
        horarios = coach.disponibilidadHoraria.flatMap { day -> day.franjas.map { day.dia to it } }.toSet(),
        frase = coach.frase,
        fuertes = coach.fuertes,
        modalidades = coach.modalidades,
        zonasCobertura = coach.zonasCobertura,
        virtualCop = coach.tarifas.asesoriaVirtualCop.takeIf { coach.modalidades != listOf(TrainingModality.VIRTUAL) },
        paqueteCop = coach.tarifas.paqueteMensualCop,
        ofertaInicial = coach.ofertaInicial
    )

    fun selfCheck() {
        val home = listOf(TrainingModality.DOMICILIO)
        val ready = CoachProfile(
            especialidades = listOf("fuerza"),
            modalidades = listOf(TrainingModality.PRESENCIAL),
            tarifas = CoachRates(sesionPresencialCop = 50000)
        )
        fun steps(coach: CoachProfile, zone: String = "Belén", verified: Boolean = false) =
            missing(coach, zone, verified).map { it.step }

        check(steps(ready).isEmpty())
        check(steps(CoachProfile(modalidades = emptyList())) == listOf(1, 2, 4))
        check(steps(ready, zone = "") == listOf(2))
        check(steps(ready.copy(modalidades = listOf(TrainingModality.VIRTUAL)), zone = "").isEmpty())
        check(steps(ready.copy(modalidades = home, zonasCobertura = listOf("Belén"))) == listOf(2))
        check(steps(ready.copy(modalidades = home, zonasCobertura = listOf("Belén")), verified = true).isEmpty())
        check(steps(ready.copy(modalidades = home), verified = true) == listOf(2))
        check(steps(ready.copy(tarifas = CoachRates())) == listOf(4))

        // Ida y vuelta: publicar sin cambiar nada no altera lo que respondió.
        val zone = User(id = "c", ubicacionBase = GeoLocation(barrio = "Belén"))
        val full = ready.copy(zonasCobertura = listOf("Belén"), frase = "Hola", ofertaInicial = DiagnosticClass(45, 20000))
        check(coach(full, answers(zone, full)) == full)

        // La clase diagnóstica solo existe completa; gratis ignora el precio escrito.
        check(DiagnosticClass.of(false, 45, "20000") == DiagnosticClass(45, 0))
        check(DiagnosticClass.of(true, 30, "20000") == DiagnosticClass(30, 20000))
        check(DiagnosticClass.of(true, 30, "") == null && DiagnosticClass.of(false, null, "") == null)
    }
}
