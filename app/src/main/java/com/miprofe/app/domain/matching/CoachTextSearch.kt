package com.miprofe.app.domain.matching

import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.model.*
import java.text.Normalizer

/** El buscador de Explorar: nombre, especialidad, barrio y zonas que cubre. */
object CoachTextSearch {
    private val marks = Regex("\\p{M}+")
    private val spaces = Regex("\\s+")

    // Una especialidad creada por el administrador se muestra con su clave, que une las palabras con _.
    private fun plain(text: String) =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(marks, "").replace('_', ' ')

    /** Sin importar tildes ni mayúsculas; con varias palabras deben estar todas. */
    fun matches(user: User, coach: CoachProfile, query: String): Boolean {
        val fields = plain(
            (listOf(user.nombre, user.ubicacionBase.barrio) +
                coach.especialidades.map(GymCatalogs::especialidadLabel) +
                coach.zonasCobertura).joinToString(" ")
        )
        return plain(query).split(spaces).all { it in fields }
    }

    fun selfCheck() {
        val user = User(nombre = "Simón Peña", ubicacionBase = GeoLocation(barrio = "Belén"))
        val coach = CoachProfile(especialidades = listOf("perdida_grasa", "yoga_suave"), zonasCobertura = listOf("Laureles"))
        fun found(query: String) = matches(user, coach, query)

        check(found("") && found("   "))
        check(found("simon") && found("SIMÓN") && found("belen") && found("Belén"))
        check(found("perdida de grasa") && found("yoga suave") && found("laureles"))
        check(found("  simon   laureles "))
        check(!found("simon envigado"))
        check(!found("fuerza"))
    }
}
