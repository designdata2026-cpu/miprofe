package com.miprofe.app.domain.catalog

import com.miprofe.app.domain.model.CoachProfile

/** Textos que rotan mientras llegan los coaches. */
object Pills {
    /** Se usan si config/pildoras no carga o viene vacío. */
    val fallback = listOf(
        "Tu teléfono solo se comparte cuando los dos aceptan.",
        "La primera clase es para conocerse. Pregunta por su método.",
        "Puedes comparar profes antes de escribirles.",
        "Si nadie te cuadra, publica tu solicitud en el Tablón.",
        "Los coaches solo ven tu zona."
    )

    /** Qué se está haciendo, solo con cifras que ya se conocen. */
    fun process(zone: String, profiles: Collection<CoachProfile>, published: Int): String {
        fun coaches(n: Int) = if (n == 1) "1 entrenador" else "$n entrenadores"
        val covering = if (zone.isBlank()) 0 else
            profiles.count { p -> p.zonasCobertura.any { GymCatalogs.sameZone(it, zone) } }
        return when {
            covering > 0 -> "Revisando ${coaches(covering)} que ${if (covering == 1) "cubre" else "cubren"} $zone."
            profiles.isEmpty() && published > 0 -> "Revisando ${coaches(published)}."
            zone.isBlank() -> "Buscando entrenadores para ti."
            else -> "Buscando entrenadores que cubran $zone."
        }
    }

    fun selfCheck() {
        val here = CoachProfile(userId = "a", zonasCobertura = listOf("Belén"))
        check(process("Belén", listOf(here, here), 0) == "Revisando 2 entrenadores que cubren Belén.")
        check(process("Belén", listOf(here), 0) == "Revisando 1 entrenador que cubre Belén.")
        check(process("Belén", emptyList(), 3) == "Revisando 3 entrenadores.")
        check(process("Belén", emptyList(), 0) == "Buscando entrenadores que cubran Belén.")
        check(process("", listOf(here), 1) == "Buscando entrenadores para ti.")
        check(fallback.size == 5)
    }
}
