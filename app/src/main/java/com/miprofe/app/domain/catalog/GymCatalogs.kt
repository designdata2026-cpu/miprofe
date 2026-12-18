package com.miprofe.app.domain.catalog

import com.miprofe.app.domain.model.*

/**
 * Catálogos maestros acotados exclusivamente al vertical de Gimnasio
 * y al Valle de Aburrá (Medellín, Envigado, Itagüí, Sabaneta, Bello).
 */
object GymCatalogs {

    val objetivosGimnasio: List<CatalogItem> = listOf(
        CatalogItem("perdida_grasa", "Pérdida de grasa"),
        CatalogItem("hipertrofia", "Hipertrofia muscular"),
        CatalogItem("fuerza_maxima", "Fuerza máxima"),
        CatalogItem("acondicionamiento_funcional", "Acondicionamiento funcional"),
        CatalogItem("recomposicion_corporal", "Recomposición corporal"),
        CatalogItem("rehabilitacion_fisica", "Rehabilitación física"),
        CatalogItem("iniciacion_principiantes", "Iniciación para principiantes")
    )

    val especialidadesGimnasio: List<CatalogItem> = listOf(
        CatalogItem("hipertrofia", "Hipertrofia"),
        CatalogItem("fuerza", "Fuerza"),
        CatalogItem("perdida_grasa", "Pérdida de grasa"),
        CatalogItem("funcional", "Acondicionamiento funcional"),
        CatalogItem("recomposicion_corporal", "Recomposición corporal"),
        CatalogItem("rehabilitacion_fisica", "Rehabilitación física y movilidad"),
        CatalogItem("preparacion_fisica", "Preparación física")
    )

    val diasSemana: List<String> = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB")

    val franjasHorarias: List<String> = listOf(
        "06:00-09:00",
        "09:00-12:00",
        "14:00-17:00",
        "17:00-21:00"
    )

    val zonasValleAburra: List<AburraZone> = listOf(
        AburraZone("El Poblado", "Medellín", 6.2089, -75.5678),
        AburraZone("Laureles", "Medellín", 6.2442, -75.5955),
        AburraZone("Belén", "Medellín", 6.2308, -75.6033),
        AburraZone("Conquistadores", "Medellín", 6.2395, -75.5812),
        AburraZone("Ciudad del Río", "Medellín", 6.2244, -75.5747),
        AburraZone("Envigado", "Envigado", 6.1759, -75.5917),
        AburraZone("Sabaneta", "Sabaneta", 6.1515, -75.6166),
        AburraZone("Itagüí", "Itagüí", 6.1846, -75.5991),
        AburraZone("Bello", "Bello", 6.3373, -75.5579)
    )

    fun objetivoLabel(key: String): String =
        objetivosGimnasio.firstOrNull { it.key == key }?.label ?: key

    fun especialidadLabel(key: String): String =
        especialidadesGimnasio.firstOrNull { it.key == key }?.label ?: key

    fun zoneByName(name: String): AburraZone =
        zonasValleAburra.firstOrNull { it.nombre.equals(name, ignoreCase = true) }
            ?: zonasValleAburra.first()
}

/**
 * Población de datos semilla fidedignos del Valle de Aburrá (Sección 5 del documento).
 */
object SeedData {

    val users: List<User> = listOf(
        User(
            id = "seed_c01",
            nombre = "Carlos Restrepo",
            email = "carlos.restrepo@miprofe.co",
            telefonoContacto = "+57 300 412 8891",
            rol = UserRole.COACH,
            estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(6.2089, -75.5678, "El Poblado", "Medellín"),
            fechaRegistro = 1704672000L,
            activo = true
        ),
        User(
            id = "seed_c02",
            nombre = "Valentina Gómez",
            email = "valentina.gomez@miprofe.co",
            telefonoContacto = "+57 311 785 2044",
            rol = UserRole.COACH,
            estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(6.1759, -75.5917, "Envigado", "Envigado"),
            fechaRegistro = 1704758400L,
            activo = true
        ),
        User(
            id = "seed_c03",
            nombre = "Andrés Felipe Montoya",
            email = "andres.montoya@miprofe.co",
            telefonoContacto = "+57 301 649 3310",
            rol = UserRole.COACH,
            estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(6.2308, -75.6033, "Belén", "Medellín"),
            fechaRegistro = 1704844800L,
            activo = true
        ),
        User(
            id = "seed_c04",
            nombre = "Camila Ospina",
            email = "camila.ospina@miprofe.co",
            telefonoContacto = "+57 314 902 5571",
            rol = UserRole.COACH,
            estadoVerificacion = VerificationStatus.PENDIENTE,
            ubicacionBase = GeoLocation(6.2442, -75.5955, "Laureles", "Medellín"),
            fechaRegistro = 1704931200L,
            activo = true
        ),
        User(
            id = "seed_s01",
            nombre = "Mateo Mejía",
            email = "mateo.mejia@miprofe.co",
            telefonoContacto = "+57 318 551 7742",
            rol = UserRole.ALUMNO,
            estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(6.1515, -75.6166, "Sabaneta", "Sabaneta"),
            fechaRegistro = 1705017600L,
            activo = true
        ),
        User(
            id = "seed_s02",
            nombre = "Laura Vélez",
            email = "laura.velez@miprofe.co",
            telefonoContacto = "+57 305 223 9018",
            rol = UserRole.ALUMNO,
            estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(6.2089, -75.5678, "El Poblado", "Medellín"),
            fechaRegistro = 1705104000L,
            activo = true
        ),
        User(
            id = "seed_admin",
            nombre = "Equipo Mi Profe Admin",
            email = "admin@miprofe.co",
            telefonoContacto = "+57 604 555 0100",
            rol = UserRole.ADMIN,
            estadoVerificacion = VerificationStatus.VERIFICADO,
            ubicacionBase = GeoLocation(6.2089, -75.5678, "El Poblado", "Medellín"),
            fechaRegistro = 1704600000L,
            activo = true
        )
    )

    val coachProfiles: List<CoachProfile> = listOf(
        CoachProfile(
            userId = "seed_c01",
            especialidades = listOf("hipertrofia", "fuerza"),
            anosExperiencia = 6,
            nivelTrayectoria = CoachTrajectory.EXPERIMENTADO,
            estudios = listOf(
                CoachStudy("Universidad de Antioquia", "Licenciado en Educación Física", 2018, true),
                CoachStudy("NSCA", "Especialista en Fuerza y Acondicionamiento", 2021, true)
            ),
            casosExito = listOf(
                SuccessCase("Aumento de +6 kg de masa magra y técnica avanzada en sentadilla y peso muerto", 6)
            ),
            mediaPortafolio = listOf(
                MediaItem("imagen", "Portafolio: Rutina Push/Pull/Legs hipertrofia"),
                MediaItem("video", "Corrección biomecánica en press de banca")
            ),
            metodologia = "Periodización ondulante enfocada en hipertrofia mecánica, sobrecarga progresiva y técnica estricta.",
            direccionReferencia = "Calle 10 # 43E, El Poblado, Medellín",
            zonasCobertura = listOf("El Poblado", "Envigado", "Ciudad del Río"),
            modalidades = listOf(TrainingModality.PRESENCIAL, TrainingModality.DOMICILIO, TrainingModality.VIRTUAL),
            disponibilidadHoraria = listOf(
                DaySchedule("LUN", listOf("06:00-09:00", "17:00-21:00")),
                DaySchedule("MIE", listOf("06:00-09:00", "17:00-21:00")),
                DaySchedule("VIE", listOf("06:00-09:00", "17:00-21:00"))
            ),
            tarifas = CoachRates(sesionPresencialCop = 65000, paqueteMensualCop = 680000, asesoriaVirtualCop = 45000),
            descuentoActivo = ActiveDiscount(
                habilitado = true,
                tipo = DiscountType.PORCENTAJE,
                valor = 15.0,
                condiciones = "15% en primera sesión diagnóstica o paquete trimestral",
                vigenciaFin = 1800000000L
            ),
            valoracionPromedio = 4.9,
            totalResenas = 34
        ),
        CoachProfile(
            userId = "seed_c02",
            especialidades = listOf("funcional", "perdida_grasa"),
            anosExperiencia = 4,
            nivelTrayectoria = CoachTrajectory.EXPERIMENTADO,
            estudios = listOf(
                CoachStudy("Politécnico Jaime Isaza Cadavid", "Profesional en Deporte", 2020, true)
            ),
            casosExito = listOf(
                SuccessCase("Reducción de 11% de grasa corporal manteniendo fuerza funcional", 5)
            ),
            mediaPortafolio = listOf(
                MediaItem("imagen", "Circuito metabólico con kettlebells y mancuernas")
            ),
            metodologia = "Entrenamiento de fuerza combinado con bloques metabólicos de alta eficiencia y control de fatiga.",
            direccionReferencia = "Carrera 43A # 30 Sur, Envigado",
            zonasCobertura = listOf("Envigado", "Sabaneta", "El Poblado"),
            modalidades = listOf(TrainingModality.PRESENCIAL, TrainingModality.DOMICILIO),
            disponibilidadHoraria = listOf(
                DaySchedule("LUN", listOf("06:00-09:00", "17:00-21:00")),
                DaySchedule("MAR", listOf("06:00-09:00", "14:00-17:00")),
                DaySchedule("JUE", listOf("06:00-09:00", "17:00-21:00"))
            ),
            tarifas = CoachRates(sesionPresencialCop = 50000, paqueteMensualCop = 520000, asesoriaVirtualCop = 38000),
            descuentoActivo = ActiveDiscount(
                habilitado = true,
                tipo = DiscountType.MONTO_FIJO,
                valor = 10000.0,
                condiciones = "$10.000 COP de descuento en sesión de valoración inicial",
                vigenciaFin = 1800000000L
            ),
            valoracionPromedio = 4.8,
            totalResenas = 21
        ),
        CoachProfile(
            userId = "seed_c03",
            especialidades = listOf("rehabilitacion_fisica", "funcional"),
            anosExperiencia = 7,
            nivelTrayectoria = CoachTrajectory.EXPERIMENTADO,
            estudios = listOf(
                CoachStudy("Universidad CES", "Fisioterapeuta y Entrenador de Fuerza", 2017, true)
            ),
            casosExito = listOf(
                SuccessCase("Reacondicionamiento post-ligamento cruzado e hipertrofia funcional", 8)
            ),
            mediaPortafolio = listOf(
                MediaItem("video", "Progresión de estabilidad de rodilla y cadera en gimnasio")
            ),
            metodologia = "Evaluación biomecánica inicial, control motor y fortalecimiento progresivo libre de dolor.",
            direccionReferencia = "Calle 30 # 76-20, Belén, Medellín",
            zonasCobertura = listOf("Belén", "Laureles", "Conquistadores"),
            modalidades = listOf(TrainingModality.PRESENCIAL, TrainingModality.DOMICILIO, TrainingModality.VIRTUAL),
            disponibilidadHoraria = listOf(
                DaySchedule("MAR", listOf("09:00-12:00", "17:00-21:00")),
                DaySchedule("MIE", listOf("06:00-09:00", "17:00-21:00")),
                DaySchedule("SAB", listOf("09:00-12:00"))
            ),
            tarifas = CoachRates(sesionPresencialCop = 58000, paqueteMensualCop = 600000, asesoriaVirtualCop = 42000),
            descuentoActivo = ActiveDiscount(habilitado = false),
            valoracionPromedio = 5.0,
            totalResenas = 19
        ),
        CoachProfile(
            userId = "seed_c04",
            especialidades = listOf("recomposicion_corporal", "preparacion_fisica"),
            anosExperiencia = 3,
            nivelTrayectoria = CoachTrajectory.EMERGENTE,
            estudios = listOf(
                CoachStudy("SENA", "Tecnólogo en Entrenamiento Deportivo", 2022, false)
            ),
            casosExito = listOf(
                SuccessCase("Recomposición corporal integral en 16 semanas con seguimiento semanal", 4)
            ),
            mediaPortafolio = listOf(
                MediaItem("imagen", "Plan de fuerza y recomposición para principiantes e intermedios")
            ),
            metodologia = "Rutinas estructuradas por RPE, control de volumen semanal y educación técnica en sala de pesas.",
            direccionReferencia = "Circular 74 # 39-15, Laureles, Medellín",
            zonasCobertura = listOf("Laureles", "Conquistadores", "Belén"),
            modalidades = listOf(TrainingModality.PRESENCIAL, TrainingModality.VIRTUAL),
            disponibilidadHoraria = listOf(
                DaySchedule("LUN", listOf("14:00-17:00", "17:00-21:00")),
                DaySchedule("MIE", listOf("14:00-17:00", "17:00-21:00")),
                DaySchedule("VIE", listOf("14:00-17:00", "17:00-21:00"))
            ),
            tarifas = CoachRates(sesionPresencialCop = 48000, paqueteMensualCop = 480000, asesoriaVirtualCop = 35000),
            descuentoActivo = ActiveDiscount(
                habilitado = true,
                tipo = DiscountType.PORCENTAJE,
                valor = 10.0,
                condiciones = "10% de descuento en tu primer mes",
                vigenciaFin = 1800000000L
            ),
            valoracionPromedio = 4.7,
            totalResenas = 9
        )
    )

    val studentProfiles: List<StudentProfile> = listOf(
        StudentProfile(
            userId = "seed_s01",
            objetivo = "hipertrofia",
            especialidadesInteres = listOf("hipertrofia", "fuerza"),
            nivelExperiencia = StudentLevel.INTERMEDIO,
            zonasPreferidas = listOf("Sabaneta", "Envigado", "El Poblado"),
            horariosDisponibles = listOf(
                StudentSchedule("LUN", "17:00-21:00"),
                StudentSchedule("MIE", "17:00-21:00")
            ),
            presupuestoMaxCop = 70000,
            modalidadPreferida = TrainingModality.PRESENCIAL,
            tieneCoachActivo = false
        ),
        StudentProfile(
            userId = "seed_s02",
            objetivo = "perdida_grasa",
            especialidadesInteres = listOf("perdida_grasa", "funcional"),
            nivelExperiencia = StudentLevel.PRINCIPIANTE,
            zonasPreferidas = listOf("El Poblado", "Envigado"),
            horariosDisponibles = listOf(
                StudentSchedule("LUN", "06:00-09:00"),
                StudentSchedule("JUE", "06:00-09:00")
            ),
            presupuestoMaxCop = 50000,
            modalidadPreferida = TrainingModality.PRESENCIAL,
            tieneCoachActivo = false
        )
    )

    val openRequests: List<OpenRequest> = listOf(
        OpenRequest(
            id = "req_pub_8831",
            alumnoId = "seed_s01",
            alumnoNombre = "Mateo Mejía",
            objetivo = "hipertrofia",
            especialidad = "hipertrofia",
            zona = "Sabaneta",
            horario = "LUN y MIE 17:00-21:00",
            presupuestoCop = 70000,
            modalidad = TrainingModality.PRESENCIAL,
            descripcion = "Busco coach de gimnasio para mejorar técnica en sentadilla libre, press de banca y ganar masa muscular.",
            estado = OpenRequestStatus.ABIERTA
        ),
        OpenRequest(
            id = "req_pub_8832",
            alumnoId = "seed_s02",
            alumnoNombre = "Laura Vélez",
            objetivo = "perdida_grasa",
            especialidad = "funcional",
            zona = "El Poblado",
            horario = "LUN y JUE 06:00-09:00",
            presupuestoCop = 50000,
            modalidad = TrainingModality.PRESENCIAL,
            descripcion = "Quiero iniciar entrenamiento de fuerza y funcional en las mañanas para pérdida de grasa.",
            estado = OpenRequestStatus.ABIERTA
        )
    )

    val connectionProposals: List<ConnectionProposal> = listOf(
        ConnectionProposal(
            id = "prop_99120",
            emisorId = "seed_c01",
            emisorNombre = "Carlos Restrepo",
            receptorId = "seed_s01",
            receptorNombre = "Mateo Mejía",
            tipo = ProposalType.COACH_A_ALUMNO,
            solicitudOrigenId = "req_pub_8831",
            mensaje = "Hola Mateo, tengo disponibilidad en tu franja exacta (17:00-21:00) para entrenar hipertrofia y técnica de básicos.",
            ofertaTarifaCop = 55250,
            descuentoOfrecido = "15% aplicado por primera sesión diagnóstica",
            horarioPropuesto = "LUN y MIE 18:00-19:30",
            estado = ProposalStatus.PENDIENTE
        )
    )

    val reports: List<AdminReport> = listOf(
        AdminReport(
            id = "rep_001",
            reportadoPorId = "seed_s02",
            usuarioReportadoId = "seed_c04",
            usuarioReportadoNombre = "Camila Ospina",
            motivo = "Verificación de certificado SENA pendiente de revisión documental.",
            estado = "abierto"
        )
    )
}
