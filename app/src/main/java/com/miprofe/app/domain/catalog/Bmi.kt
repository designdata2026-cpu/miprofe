package com.miprofe.app.domain.catalog

import java.time.Year
import kotlin.math.floor

/** Lectura del IMC en palabras. Solo la ve el dueño de las medidas. */
object Bmi {
    const val NOTE = "El IMC no distingue músculo de grasa y no es un diagnóstico."

    private const val BELOW =
        "Por debajo del rango de referencia. Tu profe puede ayudarte a ganar fuerza con calma, y un médico o nutricionista te orienta mejor sobre el peso."
    private const val INSIDE = "Dentro del rango de referencia para adultos."
    private const val ABOVE =
        "Por encima del rango de referencia. Si tienes buena masa muscular, este número se queda corto."
    private const val WELL_ABOVE =
        "Por encima del rango de referencia. Es solo un punto de partida, y puedes consultarlo con un profesional de la salud."
    private const val ASK_FIRST = "Antes de buscar perder grasa, habla primero con un médico o nutricionista."

    /** [text] es null cuando solo se muestra el número. */
    data class Reading(val value: Double, val text: String?)

    fun read(pesoKg: Float?, estaturaCm: Int?, birthYear: Int?, goal: String, year: Int = Year.now().value): Reading? {
        if (pesoKg == null || estaturaCm == null || estaturaCm <= 0) return null
        // El margen evita que un límite exacto quede abajo por el redondeo binario.
        val raw = pesoKg.toDouble() * 10_000 / (estaturaCm * estaturaCm) + 1e-9
        val text = when {
            raw < 18.5 && goal == "perdida_grasa" -> ASK_FIRST
            // Solo se guarda el año: con 20 de diferencia todavía puede tener 19.
            birthYear == null || year - birthYear < 21 -> null
            raw < 18.5 -> BELOW
            raw < 25 -> INSIDE
            raw < 30 -> ABOVE
            else -> WELL_ABOVE
        }
        // Se recorta, no se redondea: así el número nunca cae en otro rango que la lectura.
        return Reading(floor(raw * 10) / 10, text)
    }

    fun selfCheck() {
        // Con 200 cm, el IMC es el peso entre 4.
        fun at(peso: Float, age: Int, goal: String = "") = read(peso, 200, 2026 - age, goal, 2026)!!
        check(at(73.9f, 30).text == BELOW && at(74f, 30).text == INSIDE)
        check(at(99.9f, 30).text == INSIDE && at(100f, 30).text == ABOVE)
        check(at(119.9f, 30).text == ABOVE && at(120f, 30).text == WELL_ABOVE)
        check(at(99.84f, 30).value == 24.9 && at(73.96f, 30).value == 18.4)
        check(listOf(18, 19, 20).all { at(80f, it).text == null } && at(80f, 21).text == INSIDE)
        check(read(80f, 200, null, "", 2026)!!.text == null)
        check(at(70f, 30, "perdida_grasa").text == ASK_FIRST && at(70f, 19, "perdida_grasa").text == ASK_FIRST)
        check(read(null, 170, 1990, "") == null && read(70f, null, 1990, "") == null)
    }
}
