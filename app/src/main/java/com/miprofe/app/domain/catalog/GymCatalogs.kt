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

    val diasSemana: List<String> = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB", "DOM")

    val franjasHorarias: List<String> = listOf(
        "06:00-09:00",
        "09:00-12:00",
        "14:00-17:00",
        "17:00-21:00"
    )

    /** Comunas, corregimientos y municipios. El id se guarda en Firestore: no cambiarlo. Coordenadas aproximadas del centro. */
    val zonasValleAburra: List<AburraZone> = listOf(
        AburraZone("med-popular", "Popular", "Medellín", 6.299, -75.548),
        AburraZone("med-santa-cruz", "Santa Cruz", "Medellín", 6.297, -75.557),
        AburraZone("med-manrique", "Manrique", "Medellín", 6.273, -75.548),
        AburraZone("med-aranjuez", "Aranjuez", "Medellín", 6.283, -75.562),
        AburraZone("med-castilla", "Castilla", "Medellín", 6.295, -75.575),
        AburraZone("med-doce-de-octubre", "Doce de Octubre", "Medellín", 6.304, -75.582),
        AburraZone("med-robledo", "Robledo", "Medellín", 6.278, -75.594),
        AburraZone("med-villa-hermosa", "Villa Hermosa", "Medellín", 6.254, -75.547),
        AburraZone("med-buenos-aires", "Buenos Aires", "Medellín", 6.235, -75.552),
        AburraZone("med-la-candelaria", "La Candelaria", "Medellín", 6.249, -75.568),
        AburraZone("med-laureles-estadio", "Laureles-Estadio", "Medellín", 6.2442, -75.5955),
        AburraZone("med-la-america", "La América", "Medellín", 6.254, -75.605),
        AburraZone("med-san-javier", "San Javier", "Medellín", 6.255, -75.62),
        AburraZone("med-el-poblado", "El Poblado", "Medellín", 6.2089, -75.5678),
        AburraZone("med-guayabal", "Guayabal", "Medellín", 6.213, -75.587),
        AburraZone("med-belen", "Belén", "Medellín", 6.2308, -75.6033),
        AburraZone("med-palmitas", "San Sebastián de Palmitas", "Medellín", 6.343, -75.69),
        AburraZone("med-san-cristobal", "San Cristóbal", "Medellín", 6.28, -75.635),
        AburraZone("med-altavista", "Altavista", "Medellín", 6.222, -75.628),
        AburraZone("med-san-antonio-de-prado", "San Antonio de Prado", "Medellín", 6.185, -75.655),
        AburraZone("med-santa-elena", "Santa Elena", "Medellín", 6.21, -75.498),
        AburraZone("barbosa", "Barbosa", "Barbosa", 6.439, -75.332),
        AburraZone("girardota", "Girardota", "Girardota", 6.378, -75.447),
        AburraZone("copacabana", "Copacabana", "Copacabana", 6.348, -75.509),
        AburraZone("bello", "Bello", "Bello", 6.3373, -75.5579),
        AburraZone("itagui", "Itagüí", "Itagüí", 6.1846, -75.5991),
        AburraZone("sabaneta", "Sabaneta", "Sabaneta", 6.1515, -75.6166),
        AburraZone("envigado", "Envigado", "Envigado", 6.1759, -75.5917),
        AburraZone("la-estrella", "La Estrella", "La Estrella", 6.1577, -75.6432),
        AburraZone("caldas", "Caldas", "Caldas", 6.091, -75.6357)
    )

    // Nombres que la app guardaba antes de que la lista tuviera id.
    private val zonasAntiguas = mapOf(
        "Laureles" to "med-laureles-estadio",
        "Conquistadores" to "med-laureles-estadio",
        "Ciudad del Río" to "med-el-poblado"
    )

    fun zoneById(id: String?): AburraZone? = zonasValleAburra.firstOrNull { it.id == id }

    /** Id de la zona a partir de su nombre actual o antiguo; null si no está en la lista. */
    fun zoneIdOf(name: String): String? =
        zonasValleAburra.firstOrNull { it.nombre.equals(name, ignoreCase = true) }?.id
            ?: zonasAntiguas.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    fun sameZone(a: String, b: String): Boolean =
        a.equals(b, ignoreCase = true) || zoneIdOf(a).let { it != null && it == zoneIdOf(b) }

    fun objetivoLabel(key: String): String =
        objetivosGimnasio.firstOrNull { it.key == key }?.label ?: key

    fun especialidadLabel(key: String): String =
        especialidadesGimnasio.firstOrNull { it.key == key }?.label ?: key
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
                condiciones = "15% de descuento en todas las sesiones",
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
                condiciones = "$10.000 COP de descuento en todas las sesiones",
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
                condiciones = "10% de descuento en todas las sesiones",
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
            descuentoOfrecido = "15% de descuento en todas las sesiones",
            horarioPropuesto = "LUN y MIE 18:00-19:30",
            estado = ProposalStatus.PENDIENTE
        )
    )

    private fun daysAgo(days: Int) = System.currentTimeMillis() / 1000L - days * 86_400L

    private fun coachReport(id: String, coach: String, motivo: String, by: String, zone: String, days: Int, detail: String = "") =
        AdminReport(id = id, tipo = "coach", motivo = motivo, detalle = detail, reportadoPorId = by, zonaId = zone, coachId = coach, creadoEn = daysAgo(days))

    private fun appReport(id: String, motivo: String, screen: String, by: String, days: Int, detail: String = "", estado: String = "abierto") =
        AdminReport(id = id, motivo = motivo, detalle = detail, reportadoPorId = by, pantalla = screen, version = "1.0.0-beta", estado = estado, creadoEn = daysAgo(days))

    val reports: List<AdminReport> = listOf(
        coachReport("rep_001", "seed_c04", "perfil_falso", "seed_s02", "med-el-poblado", 6, "Verificación de certificado SENA pendiente de revisión documental."),
        coachReport("rep_002", "seed_c02", "no_llego", "seed_s01", "med-laureles-estadio", 10),
        coachReport("rep_003", "seed_c02", "cobro_distinto", "seed_s02", "med-belen", 5),
        coachReport("rep_004", "seed_c02", "no_llego", "seed_s03", "med-laureles-estadio", 1, "Esperé media hora en el gimnasio."),
        appReport("rep_101", "se_cerro", "Explorar", "seed_s01", 4),
        appReport("rep_102", "se_cerro", "Explorar", "seed_s02", 1, "Toqué Usar mi ubicación y la app se salió."),
        appReport("rep_103", "no_carga", "Perfil", "seed_s03", 3, "La foto del perfil no carga.", "en_arreglo"),
        appReport("rep_104", "otra", "", "seed_s01", 2, "El teclado tapa el mensaje de la propuesta."),
        appReport("rep_105", "no_carga", "Bandeja", "seed_s02", 8, estado = "resuelto").copy(resueltoEn = daysAgo(7))
    )
}
