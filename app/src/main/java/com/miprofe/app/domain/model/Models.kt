package com.miprofe.app.domain.model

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
)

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
    val perfilCompletado: Boolean = true
) {
    val edad: Int? get() = anioNacimiento?.let { java.time.Year.now().value - it }
}

/** Cómo se ve el personaje. Es público: no lleva peso, estatura ni nada derivado de ellos. */
data class AvatarStyle(
    val figura: String = "neutro", // masculino | femenino | neutro
    val piel: String = "media",
    val pelo: String = "corto", // rapado | corto | crespo | recogido | largo
    /** Vacío en cuentas anteriores: el color sigue la edad. */
    val colorPelo: String = "negro",
    val ropa: String = "azul",
    val atletico: Boolean = false,
    val barba: String = "ninguna", // ninguna | corta | tupida
    /** Vacío, gafas, gorra, audifonos o cinta. */
    val accesorio: String = ""
)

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
    val modalidad: TrainingModality,
    val presupuestoCop: Int,
    val horarios: Set<Pair<String, String>>
)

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
    val sesionPresencialCop: Int = 60000,
    val paqueteMensualCop: Int = 550000,
    val asesoriaVirtualCop: Int = 40000
)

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
    val anosExperiencia: Int = 1,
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
    val totalResenas: Int = 0
)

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
    val terminadaEn: Long? = null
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
    val reportadoPorId: String = "",
    val usuarioReportadoId: String = "",
    val usuarioReportadoNombre: String = "",
    val motivo: String = "",
    val estado: String = "abierto",
    val fecha: Long = System.currentTimeMillis() / 1000L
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
