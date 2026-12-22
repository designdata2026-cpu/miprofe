package com.miprofe.app.domain.catalog

import com.miprofe.app.domain.model.*

/** Pasos, opciones y ramas del cuestionario del alumno. */
object StudentQuestions {
    const val NOMBRE = "nombre"
    const val ANTIGUEDAD = "antiguedad"
    const val LUGAR = "lugar"
    const val META = "meta"
    const val DISCIPLINA = "disciplina"
    const val PROFE = "profe"
    const val MOLESTIAS = "molestias"
    const val HORARIOS = "horarios"
    const val ZONA = "zona"

    const val NO_SE = "sugiere"
    const val MAX_ESTILOS = 3
    private const val REHAB = "rehabilitacion_fisica"

    val tramos = listOf("Empecemos por ti", "Ya sabemos qué buscas", "Esto es opcional y solo tuyo", "Ya casi armamos tu match")

    val antiguedad = listOf(
        CatalogItem("nunca", "Nunca he entrenado"),
        CatalogItem("menos_6m", "Menos de 6 meses"),
        CatalogItem("6m_2a", "6 meses a 2 años"),
        CatalogItem("mas_2a", "Más de 2 años"),
        CatalogItem("pausa", "Vuelvo tras una pausa")
    )
    val lugares = listOf(
        CatalogItem("gimnasio", "Gimnasio"),
        CatalogItem("casa", "En casa o en la unidad"),
        CatalogItem("aire_libre", "Al aire libre"),
        CatalogItem("virtual", "Virtual"),
        CatalogItem("no_se", "Aún no sé")
    )
    val estilos = listOf(
        CatalogItem("paciencia", "Me explica con paciencia"),
        CatalogItem("exige", "Me exige"),
        CatalogItem("tecnica", "Cuida la técnica"),
        CatalogItem("seguimiento", "Me hace seguimiento"),
        CatalogItem("experiencia", "Tiene experiencia")
    )
    val zonasCuerpo = listOf(
        CatalogItem("cuello", "Cuello"),
        CatalogItem("hombro", "Hombro"),
        CatalogItem("espalda", "Espalda"),
        CatalogItem("cadera", "Cadera"),
        CatalogItem("rodilla", "Rodilla"),
        CatalogItem("tobillo", "Tobillo"),
        CatalogItem("otra", "Otra")
    )

    /** Con meta de rehabilitación, las molestias se preguntan justo después. */
    fun steps(meta: String): List<String> {
        val base = listOf(NOMBRE, ANTIGUEDAD, LUGAR, META, DISCIPLINA, PROFE, MOLESTIAS, HORARIOS, ZONA)
        if (meta != REHAB) return base
        return (base - MOLESTIAS).flatMap { if (it == META) listOf(META, MOLESTIAS) else listOf(it) }
    }

    fun tramoOf(step: String, meta: String): Int = when (step) {
        NOMBRE, ANTIGUEDAD, LUGAR -> 0
        META, DISCIPLINA, PROFE -> 1
        MOLESTIAS -> if (meta == REHAB) 1 else 2
        else -> 3
    }

    fun levelFor(antiguedad: String): StudentLevel? = when (antiguedad) {
        "nunca", "menos_6m", "pausa" -> StudentLevel.PRINCIPIANTE
        "6m_2a" -> StudentLevel.INTERMEDIO
        "mas_2a" -> StudentLevel.AVANZADO
        else -> null
    }

    fun modalityFor(lugar: String): TrainingModality? = when (lugar) {
        "gimnasio", "aire_libre" -> TrainingModality.PRESENCIAL
        "casa" -> TrainingModality.DOMICILIO
        "virtual" -> TrainingModality.VIRTUAL
        else -> null
    }

    fun estilosFor(antiguedad: String): List<CatalogItem> =
        if (antiguedad != "mas_2a") estilos
        else estilos.sortedByDescending { it.key == "exige" || it.key == "tecnica" }

    /** Pasos sin responder, para la tarjeta "Completa tu perfil". */
    fun missing(profile: StudentProfile, health: HealthData?, zone: String): List<String> = listOfNotNull(
        ANTIGUEDAD.takeIf { profile.antiguedad.isBlank() },
        LUGAR.takeIf { profile.lugar.isBlank() },
        META.takeIf { profile.objetivo.isBlank() },
        DISCIPLINA.takeIf { profile.disciplinaDeseada.isBlank() },
        PROFE.takeIf { profile.estiloProfe.isEmpty() || profile.presupuestoMaxCop == null },
        MOLESTIAS.takeIf { health == null },
        HORARIOS.takeIf { profile.horariosDisponibles.isEmpty() },
        ZONA.takeIf { zone.isBlank() && profile.ciudad.isBlank() }
    )

    fun selfCheck() {
        check(steps("hipertrofia").indexOf(MOLESTIAS) == steps("hipertrofia").indexOf(PROFE) + 1)
        check(steps(REHAB).indexOf(MOLESTIAS) == steps(REHAB).indexOf(META) + 1)
        check(steps(REHAB).size == steps("").size && tramoOf(MOLESTIAS, REHAB) == 1)
        check(levelFor("pausa") == StudentLevel.PRINCIPIANTE && levelFor("6m_2a") == StudentLevel.INTERMEDIO)
        check(levelFor("mas_2a") == StudentLevel.AVANZADO && levelFor("") == null)
        check(modalityFor("casa") == TrainingModality.DOMICILIO && modalityFor("no_se") == null)
        check(estilosFor("mas_2a").take(2).map { it.key } == listOf("exige", "tecnica"))
        check(missing(StudentProfile(), null, "").size == 8 && ZONA !in missing(StudentProfile(), null, "Belén"))
    }
}
