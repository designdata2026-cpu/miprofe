package com.miprofe.app.domain.catalog

/** Medidas con cinta, opcionales. Solo las ve su dueño. */
enum class Medida(val key: String, val label: String, val tip: String) {
    BRAZO("brazo", "Brazo", "Relajado, por la parte más ancha."),
    PECHO("pecho", "Pecho", "A la altura de los pectorales, sin apretar."),
    CINTURA("cintura", "Cintura", "En la parte más angosta, encima del ombligo."),
    ABDOMEN("abdomen", "Abdomen", "A la altura del ombligo, sin meter la barriga."),
    PIERNA("pierna", "Pierna", "El muslo, por la parte más ancha.")
}

/** De cada medida, los centímetros por fecha (yyyy-MM-dd). */
typealias Medidas = Map<Medida, Map<String, Int>>

object BodyMeasures {
    val RANGO = 10..250

    fun agregar(antes: Medidas, nuevas: Map<Medida, Int>, fecha: String): Medidas =
        antes + nuevas.mapValues { (medida, cm) -> antes[medida].orEmpty() + (fecha to cm) }

    fun ultima(historia: Map<String, Int>?): Int? = historia?.maxByOrNull { it.key }?.value

    /** La última de cada mes (yyyy-MM), los últimos seis. */
    fun porMes(historia: Map<String, Int>): List<Pair<String, Int>> =
        historia.toSortedMap().entries.associate { it.key.take(7) to it.value }.toList().takeLast(6)

    fun selfCheck() {
        val uno = agregar(emptyMap(), mapOf(Medida.BRAZO to 34), "2026-10-30")
        val dos = agregar(uno, mapOf(Medida.BRAZO to 35, Medida.PECHO to 90), "2026-11-02")
        val tres = agregar(dos, mapOf(Medida.BRAZO to 36), "2026-11-02")
        check(tres[Medida.BRAZO] == mapOf("2026-10-30" to 34, "2026-11-02" to 36))
        check(ultima(tres[Medida.BRAZO]) == 36 && ultima(tres[Medida.PIERNA]) == null)
        check(porMes(tres.getValue(Medida.BRAZO)) == listOf("2026-10" to 34, "2026-11" to 36))
    }
}
