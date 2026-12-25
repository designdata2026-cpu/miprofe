package com.miprofe.app.domain.model

import androidx.compose.runtime.Immutable

enum class UserRole(val key: String, val label: String) {
    ALUMNO("alumno", "Alumno"),
    COACH("coach", "Coach"),
    ADMIN("admin", "Administrador");

    companion object {
        fun fromKey(key: String?): UserRole =
            entries.firstOrNull { it.key == key } ?: ALUMNO
    }
}

enum class VerificationStatus(val key: String, val label: String) {
    PENDIENTE("pendiente", "Pendiente"),
    VERIFICADO("verificado", "Verificado"),
    RECHAZADO("rechazado", "Rechazado");

    companion object {
        fun fromKey(key: String?): VerificationStatus =
            entries.firstOrNull { it.key == key } ?: PENDIENTE
    }
}

enum class CoachTrajectory(val key: String, val label: String) {
    EMERGENTE("emergente", "Emergente"),
    EXPERIMENTADO("experimentado", "Experimentado");

    companion object {
        fun fromKey(key: String?): CoachTrajectory =
            entries.firstOrNull { it.key == key } ?: EMERGENTE
    }
}

enum class StudentLevel(val key: String, val label: String) {
    PRINCIPIANTE("principiante", "Principiante"),
    INTERMEDIO("intermedio", "Intermedio"),
    AVANZADO("avanzado", "Avanzado");

    companion object {
        fun fromKey(key: String?): StudentLevel =
            entries.firstOrNull { it.key == key } ?: PRINCIPIANTE
    }
}

enum class TrainingModality(val key: String, val label: String) {
    PRESENCIAL("presencial", "Presencial en gimnasio"),
    DOMICILIO("domicilio", "A domicilio"),
    VIRTUAL("virtual", "Asesoría virtual");

    companion object {
        fun fromKey(key: String?): TrainingModality =
            entries.firstOrNull { it.key == key } ?: PRESENCIAL
    }
}

enum class DiscountType(val key: String, val label: String) {
    PORCENTAJE("porcentaje", "Porcentaje (%)"),
    MONTO_FIJO("monto_fijo", "Monto fijo (COP)");

    companion object {
        fun fromKey(key: String?): DiscountType =
            entries.firstOrNull { it.key == key } ?: PORCENTAJE
    }
}

enum class OpenRequestStatus(val key: String, val label: String) {
    ABIERTA("abierta", "Abierta"),
    CERRADA("cerrada", "Cerrada");

    companion object {
        fun fromKey(key: String?): OpenRequestStatus =
            entries.firstOrNull { it.key == key } ?: ABIERTA
    }
}

enum class ProposalType(val key: String, val label: String) {
    ALUMNO_A_COACH("alumno_a_coach", "Alumno → Coach"),
    COACH_A_ALUMNO("coach_a_alumno", "Coach → Alumno");

    companion object {
        fun fromKey(key: String?): ProposalType =
            entries.firstOrNull { it.key == key } ?: COACH_A_ALUMNO
    }
}

enum class ProposalStatus(val key: String, val label: String) {
    PENDIENTE("pendiente", "Pendiente"),
    ACEPTADA("aceptada", "Aceptada"),
    RECHAZADA("rechazada", "Rechazada");

    companion object {
        fun fromKey(key: String?): ProposalStatus =
            entries.firstOrNull { it.key == key } ?: PENDIENTE
    }
}

data class GeoLocation(
    val latitud: Double = 6.2089,
    val longitud: Double = -75.5678,
    val barrio: String = "El Poblado",
    val ciudad: String = "Medellín"
) : java.io.Serializable

data class User(
    val id: String = "",
    val nombre: String = "",
    /** Correo y teléfono solo llegan para uno mismo, para quien tiene vínculo y para el admin. */
    val email: String = "",
    val telefonoContacto: String = "",
    val rol: UserRole = UserRole.ALUMNO,
    val estadoVerificacion: VerificationStatus = VerificationStatus.PENDIENTE,
    /** De los demás solo se conoce la zona (su centro); el punto exacto es privado. */
    val ubicacionBase: GeoLocation = GeoLocation(),
    val fechaRegistro: Long = System.currentTimeMillis() / 1000L,
    val activo: Boolean = true,
    val fotoPerfilUri: String = "",
    val pesoKg: Float? = null,
    val estaturaCm: Int? = null,
    val anioNacimiento: Int? = null,
    val generoCuerpo: String = "neutro", // masculino | femenino | neutro
    /** null en cuentas anteriores: se dibujan según [generoCuerpo]. */
    val avatar: AvatarStyle? = null,
    /** Privada: el dibujo propio ignora las medidas. */
    val figuraFija: Boolean = false,
    val perfilCompletado: Boolean = true,
    /** Lo pone el equipo; la app solo lo lee. */
    val pausado: Boolean = false
) {
    /** En pausa o rechazado: no propone ni le proponen. El pendiente sí. */
    val sinPropuestas: Boolean get() = pausado || estadoVerificacion == VerificationStatus.RECHAZADO
    val edad: Int? get() = anioNacimiento?.let { java.time.Year.now().value - it }
}

/** Cómo se ve el personaje. Es público: no lleva peso, estatura ni nada derivado de ellos. */
// Inmutable para que Compose no redibuje las caras que no cambiaron.
@Immutable
data class AvatarStyle(
    val figura: String = "neutro", // masculino | femenino | neutro
    val piel: String = "media",
    val pelo: String = "corto",
    /** Vacío en cuentas anteriores: el color sigue la edad. */
    val colorPelo: String = "negro",
    val ropa: String = "azul",
    val atletico: Boolean = false,
    val barba: String = "ninguna",
    val prenda: String = "camiseta",
    val diseno: String = "lisa",
    val inferior: String = "short",
    /** Clave de color, o "juego" para que siga a la prenda de arriba. */
    val inferiorColor: String = "negro",
    val tenis: String = "negro",
    val extras: List<String> = emptyList()
) : java.io.Serializable {
    /** Poner o quitar un extra; los que chocan se reemplazan. */
    fun toggleExtra(extra: String): AvatarStyle {
        if (extra in extras) return copy(extras = extras - extra)
        val clash = EXTRA_CLASHES.firstOrNull { extra in it }.orEmpty()
        return copy(extras = extras.filterNot { it in clash } + extra)
    }

    /** Peinado y colores distintos para cada persona, siempre iguales para la misma. */
    fun variedFor(id: String): AvatarStyle {
        var h = id.hashCode()
        h = (h xor (h ushr 16)) * 0x45d9f3b
        h = h xor (h ushr 16)
        val hair = if (figura == "femenino") listOf("largo", "cola", "recogido", "melena", "medio", "rizado")
        else listOf("corto", "degradado", "lado", "copete", "rapado", "crespo")
        val colors = listOf("negro", "castaño", "rubio", "cobrizo")
        val shirts = listOf("azul", "morado", "naranja", "gris", "rojo", "turquesa", "negro")
        fun <T> List<T>.pick(shift: Int) = this[(h ushr shift and 0xff) % size]
        return copy(pelo = hair.pick(0), colorPelo = colors.pick(8), ropa = shirts.pick(16))
    }

    companion object {
        private val EXTRA_CLASHES = listOf(listOf("gorra", "atras", "gorro", "cinta"), listOf("gafas", "sol"))

        /** Las cuentas de antes guardaban un solo accesorio. */
        fun extrasFrom(extras: List<String>?, accesorio: String?): List<String> =
            extras ?: listOfNotNull(accesorio?.takeIf { it.isNotBlank() })

        fun selfCheck() {
            val s = AvatarStyle().toggleExtra("gorra").toggleExtra("gafas").toggleExtra("audifonos")
            check(s.toggleExtra("gorro").extras == listOf("gafas", "audifonos", "gorro"))
            check(s.toggleExtra("sol").extras == listOf("gorra", "audifonos", "sol"))
            check(s.toggleExtra("gorra").extras == listOf("gafas", "audifonos"))
            check(extrasFrom(null, "gorra") == listOf("gorra") && extrasFrom(null, "").isEmpty())
            check(extrasFrom(emptyList(), "gorra").isEmpty())
            val a = AvatarStyle(figura = "femenino", piel = "canela").variedFor("uid-1")
            check(a == AvatarStyle(figura = "femenino", piel = "canela").variedFor("uid-1"))
            check(a.figura == "femenino" && a.piel == "canela")
            check((1..40).map { AvatarStyle().variedFor("u$it") }.distinct().size > 20)
        }
    }
}

enum class AgeStatus { UNKNOWN, NEEDED, OK, UNDERAGE }

/** Respuestas de "Tu perfil": lo que se guarda al avanzar de paso y al terminar. */
data class SetupAnswers(
    val fotoPerfilUri: String,
    val pesoKg: Float?,
    val estaturaCm: Int?,
    val generoCuerpo: String,
    val avatar: AvatarStyle? = null,
    val figuraFija: Boolean = false,
    val ubicacion: GeoLocation,
    val objetivo: String,
    val especialidades: List<String>,
    /** En el registro del coach, su tarifa habitual; 0 es sin responder. */
    val presupuestoCop: Int,
    val horarios: Set<Pair<String, String>>,
    val frase: String = "",
    val fuertes: List<String> = emptyList(),
    val modalidades: List<TrainingModality> = emptyList(),
    val zonasCobertura: List<String> = emptyList(),
    val virtualCop: Int? = null,
    val paqueteCop: Int? = null,
    val ofertaInicial: DiagnosticClass? = null
) : java.io.Serializable

/** La clase diagnóstica que ofrece un coach; precio 0 es gratis. */
data class DiagnosticClass(val duracionMin: Int, val precioCop: Int) : java.io.Serializable {
    companion object {
        val DURATIONS = listOf(30, 45, 60)

        /** Lo elegido en el formulario, o null mientras esté incompleto. */
        fun of(paid: Boolean?, minutes: Int?, price: String): DiagnosticClass? {
            if (paid == null || minutes == null) return null
            val cop = if (paid) price.toIntOrNull()?.takeIf { it > 0 } ?: return null else 0
            return DiagnosticClass(minutes, cop)
        }
    }
}

data class SetupProgress(
    val paso: Int = 0,
    val respuestas: SetupAnswers? = null,
    // Cuestionario del alumno: paso por nombre, porque las ramas cambian el orden.
    val pasoId: String = "",
    val completados: Set<String> = emptySet(),
    val omitidos: Set<String> = emptySet()
)

data class CoachStudy(
    val institucion: String = "",
    val titulo: String = "",
    val ano: Int = 2020,
    val verificado: Boolean = false
)

data class SuccessCase(
    val descripcion: String = "",
    val duracionMeses: Int = 3
)

data class MediaItem(
    val tipo: String = "imagen",
    val url: String = ""
)

data class DaySchedule(
    val dia: String = "LUN",
    val franjas: List<String> = emptyList()
)

data class CoachRates(
    /** La tarifa habitual por sesión; 0 es sin responder. */
    val sesionPresencialCop: Int = 0,
    val paqueteMensualCop: Int? = null,
    /** Sin precio virtual se cobra la habitual. */
    val asesoriaVirtualCop: Int? = null
) : java.io.Serializable {
    companion object {
        /** Lo guardado. 550.000 y 40.000 juntos los puso la app, no el coach. */
        fun stored(sesion: Int?, paquete: Int?, virtual: Int?, virtualOnly: Boolean): CoachRates =
            if (paquete == 550_000 && virtual == 40_000) {
                // A quien solo da virtual, esos 40.000 son lo que venía mostrando como su tarifa.
                CoachRates(if (virtualOnly) virtual else sesion ?: 0)
            } else CoachRates(sesion ?: 0, paquete, virtual)

        fun selfCheck() {
            check(stored(60_000, 550_000, 40_000, false) == CoachRates(60_000))
            check(stored(60_000, 550_000, 40_000, true) == CoachRates(40_000))
            check(stored(60_000, 550_000, 45_000, false) == CoachRates(60_000, 550_000, 45_000))
            check(stored(60_000, 500_000, 40_000, false) == CoachRates(60_000, 500_000, 40_000))
            check(stored(null, null, null, false) == CoachRates())
        }
    }
}

data class ActiveDiscount(
    val habilitado: Boolean = false,
    val tipo: DiscountType = DiscountType.PORCENTAJE,
    val valor: Double = 0.0,
    val condiciones: String = "",
    val vigenciaFin: Long = 0L
)

data class CoachProfile(
    val userId: String = "",
    val especialidades: List<String> = emptyList(),
    /** null: sin responder. */
    val anosExperiencia: Int? = null,
    val nivelTrayectoria: CoachTrajectory = CoachTrajectory.EMERGENTE,
    val estudios: List<CoachStudy> = emptyList(),
    val casosExito: List<SuccessCase> = emptyList(),
    val mediaPortafolio: List<MediaItem> = emptyList(),
    val metodologia: String = "",
    val direccionReferencia: String = "",
    val zonasCobertura: List<String> = emptyList(),
    val modalidades: List<TrainingModality> = listOf(TrainingModality.PRESENCIAL),
    val disponibilidadHoraria: List<DaySchedule> = emptyList(),
    val tarifas: CoachRates = CoachRates(),
    val descuentoActivo: ActiveDiscount = ActiveDiscount(),
    val valoracionPromedio: Double = 0.0,
    val totalResenas: Int = 0,
    /** Cómo se presenta, hasta 90 caracteres. */
    val frase: String = "",
    /** Hasta tres de sus especialidades. */
    val fuertes: List<String> = emptyList(),
    /** Guardado sin publicar: ningún alumno lo ve. */
    val borrador: Boolean = false,
    val ofertaInicial: DiagnosticClass? = null
)

/** La tarifa con la que se presenta: la virtual solo si no da clase en persona. */
val CoachProfile.mainRateCop: Int
    get() = if (modalidades == listOf(TrainingModality.VIRTUAL)) tarifas.asesoriaVirtualCop ?: tarifas.sesionPresencialCop
    else tarifas.sesionPresencialCop

val CoachProfile.experienceLabel: String?
    get() = anosExperiencia?.let { if (it == 1) "1 año" else "$it años" }

/** Texto de valoración para la UI: un coach sin reseñas se muestra como "Nuevo". */
val CoachProfile.ratingLabel: String
    get() = if (totalResenas <= 0) "Nuevo" else "${"%.1f".format(valoracionPromedio)} ($totalResenas)"

data class StudentSchedule(
    val dia: String = "LUN",
    val franja: String = "18:00-20:00"
)

data class StudentProfile(
    val userId: String = "",
    // Sin respuesta queda vacío o null: nunca se inventa.
    val objetivo: String = "",
    val especialidadesInteres: List<String> = emptyList(),
    val nivelExperiencia: StudentLevel? = null,
    val zonasPreferidas: List<String> = emptyList(),
    val horariosDisponibles: List<StudentSchedule> = emptyList(),
    val presupuestoMaxCop: Int? = null,
    val modalidadPreferida: TrainingModality? = null,
    val tieneCoachActivo: Boolean = false,
    val antiguedad: String = "",
    val lugar: String = "",
    val disciplinaActual: String = "",
    val disciplinaDeseada: String = "",
    val estiloProfe: List<String> = emptyList(),
    /** Solo entrenamiento virtual: ciudad, sin zona. */
    val ciudad: String = ""
)

/** Dato de salud: vive en private/salud y solo lo lee el alumno. */
data class Molestia(val zona: String, val actual: Boolean)

data class HealthData(val molestias: List<Molestia> = emptyList(), val nota: String = "")

data class OpenRequest(
    val id: String = "",
    val alumnoId: String = "",
    val alumnoNombre: String = "",
    val objetivo: String = "",
    val especialidad: String = "",
    val zona: String = "",
    val horario: String = "",
    val presupuestoCop: Int = 60000,
    val modalidad: TrainingModality = TrainingModality.PRESENCIAL,
    val descripcion: String = "",
    val estado: OpenRequestStatus = OpenRequestStatus.ABIERTA,
    val fechaCreacion: Long = System.currentTimeMillis() / 1000L
)

data class ConnectionProposal(
    val id: String = "",
    val emisorId: String = "",
    val emisorNombre: String = "",
    val receptorId: String = "",
    val receptorNombre: String = "",
    val tipo: ProposalType = ProposalType.COACH_A_ALUMNO,
    val solicitudOrigenId: String? = null,
    val mensaje: String = "",
    val ofertaTarifaCop: Int = 55000,
    val descuentoOfrecido: String = "",
    val horarioPropuesto: String = "",
    val estado: ProposalStatus = ProposalStatus.PENDIENTE,
    val fechaCreacion: Long = System.currentTimeMillis() / 1000L,
    /** Vacío en las propuestas sin contraoferta: decide el receptor. */
    val turnoDe: String = "",
    val contraofertaron: List<String> = emptyList(),
    val precioAnterior: Int? = null,
    val horarioAnterior: String? = null,
    /** Quien dijo "Ya no entrenamos" en una aceptada, y cuándo (segundos). */
    val terminadaPor: String = "",
    val terminadaEn: Long? = null,
    /** Copia de la que ofrecía el coach al enviar. */
    val claseDiagnostica: DiagnosticClass? = null
) {
    val terminada: Boolean get() = terminadaPor.isNotEmpty()

    /** Aceptada y vigente. */
    val activa: Boolean get() = estado == ProposalStatus.ACEPTADA && !terminada

    val decideId: String get() = turnoDe.ifEmpty { receptorId }

    fun otherId(me: String): String = if (emisorId == me) receptorId else emisorId

    fun otherName(me: String): String = if (emisorId == me) receptorNombre else emisorNombre

    fun awaits(me: String): Boolean = estado == ProposalStatus.PENDIENTE && decideId == me

    fun sameTerms(other: ConnectionProposal): Boolean =
        ofertaTarifaCop == other.ofertaTarifaCop && horarioPropuesto == other.horarioPropuesto
}

data class AburraZone(
    val id: String,
    val nombre: String,
    val ciudad: String,
    val latitud: Double,
    val longitud: Double
)

data class CatalogItem(
    val key: String,
    val label: String
)

data class AdminReport(
    val id: String = "",
    val tipo: String = "app",
    val motivo: String = "",
    val detalle: String = "",
    val reportadoPorId: String = "",
    /** El id de su barrio, nunca su punto. */
    val zonaId: String = "",
    val estado: String = "abierto",
    val creadoEn: Long = System.currentTimeMillis() / 1000L,
    /** Solo en los reportes sobre un entrenador. */
    val coachId: String = "",
    val propuestaId: String = "",
    /** Solo en los problemas de la app. */
    val pantalla: String = "",
    val version: String = "",
    val resueltoEn: Long? = null
)

data class CoachSearchResult(
    val user: User,
    val profile: CoachProfile,
    val distanciaKm: Double,
    val cubreZona: Boolean,
    val coincideHorario: Boolean,
    val tarifaEfectivaCop: Int
)

data class StudentSuggestion(
    val user: User,
    val profile: StudentProfile,
    val especialidadesComunes: List<String>,
    val coincideZona: Boolean,
    val coincideHorario: Boolean
)
