package com.miprofe.app.data.remote

import com.google.firebase.firestore.DocumentSnapshot
import com.miprofe.app.domain.model.*

/**
 * Conversión entre los modelos de dominio y los documentos de Firestore.
 *
 * Cada colección tiene su par toMap / from. Mantener aquí todos los nombres de campo
 * evita que un campo se guarde pero no se lea (o al revés), que fue lo que pasaba con
 * horarios, credenciales, foto y fechas.
 */
object FirestoreMappers {

    object Collections {
        const val USERS = "users"
        const val COACH_PROFILES = "coach_profiles"
        const val STUDENT_PROFILES = "student_profiles"
        const val OPEN_REQUESTS = "open_requests"
        const val PROPOSALS = "connection_proposals"
    }

    // ---------- Helpers de lectura ----------

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.mapField(name: String): Map<String, Any?>? =
        get(name) as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.mapListField(name: String): List<Map<String, Any?>> =
        (get(name) as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun DocumentSnapshot.stringListField(name: String): List<String> =
        (get(name) as? List<*>)?.mapNotNull { it as? String }.orEmpty()

    private fun Map<String, Any?>.string(key: String): String? = this[key] as? String
    private fun Map<String, Any?>.int(key: String): Int? = (this[key] as? Number)?.toInt()
    private fun Map<String, Any?>.long(key: String): Long? = (this[key] as? Number)?.toLong()
    private fun Map<String, Any?>.double(key: String): Double? = (this[key] as? Number)?.toDouble()
    private fun Map<String, Any?>.bool(key: String): Boolean? = this[key] as? Boolean

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L

    // ---------- users ----------

    fun userToMap(user: User): Map<String, Any?> = mapOf(
        "id" to user.id,
        "nombre" to user.nombre,
        "email" to user.email,
        "telefono_contacto" to user.telefonoContacto,
        "rol" to user.rol.key,
        "estado_verificacion" to user.estadoVerificacion.key,
        "ubicacion_base" to mapOf(
            "latitud" to user.ubicacionBase.latitud,
            "longitud" to user.ubicacionBase.longitud,
            "barrio" to user.ubicacionBase.barrio,
            "ciudad" to user.ubicacionBase.ciudad
        ),
        "fecha_registro" to user.fechaRegistro,
        "activo" to user.activo,
        "foto_perfil_uri" to user.fotoPerfilUri,
        "peso_kg" to user.pesoKg,
        "estatura_cm" to user.estaturaCm,
        "edad" to user.edad,
        "genero_cuerpo" to user.generoCuerpo,
        "perfil_completado" to user.perfilCompletado
    )

    fun userFrom(doc: DocumentSnapshot): User? {
        val nombre = doc.getString("nombre") ?: return null
        val email = doc.getString("email") ?: return null
        val loc = doc.mapField("ubicacion_base")
        val defaults = GeoLocation()
        return User(
            id = doc.getString("id") ?: doc.id,
            nombre = nombre,
            email = email,
            telefonoContacto = doc.getString("telefono_contacto").orEmpty(),
            rol = UserRole.fromKey(doc.getString("rol")),
            estadoVerificacion = VerificationStatus.fromKey(doc.getString("estado_verificacion")),
            ubicacionBase = GeoLocation(
                latitud = loc?.double("latitud") ?: defaults.latitud,
                longitud = loc?.double("longitud") ?: defaults.longitud,
                barrio = loc?.string("barrio") ?: defaults.barrio,
                ciudad = loc?.string("ciudad") ?: defaults.ciudad
            ),
            fechaRegistro = doc.getLong("fecha_registro") ?: nowSeconds(),
            activo = doc.getBoolean("activo") ?: true,
            fotoPerfilUri = doc.getString("foto_perfil_uri").orEmpty(),
            pesoKg = (doc.getDouble("peso_kg") ?: 70.0).toFloat(),
            estaturaCm = (doc.getLong("estatura_cm") ?: 170L).toInt(),
            edad = (doc.getLong("edad") ?: 25L).toInt(),
            generoCuerpo = doc.getString("genero_cuerpo") ?: "neutro",
            perfilCompletado = doc.getBoolean("perfil_completado") ?: false
        )
    }

    // ---------- coach_profiles ----------

    /**
     * No incluye valoracion_promedio ni total_resenas: esos campos solo los debe
     * escribir el backend (las reglas lo impiden desde la app). Se guarda con merge
     * para no borrarlos.
     */
    fun coachProfileToMap(profile: CoachProfile): Map<String, Any?> = mapOf(
        "user_id" to profile.userId,
        "especialidades" to profile.especialidades,
        "anos_experiencia" to profile.anosExperiencia,
        "nivel_trayectoria" to profile.nivelTrayectoria.key,
        "estudios" to profile.estudios.map {
            mapOf(
                "institucion" to it.institucion,
                "titulo" to it.titulo,
                "ano" to it.ano,
                "verificado" to it.verificado
            )
        },
        "casos_exito" to profile.casosExito.map {
            mapOf(
                "descripcion" to it.descripcion,
                "duracion_meses" to it.duracionMeses
            )
        },
        "media_portafolio" to profile.mediaPortafolio.map {
            mapOf("tipo" to it.tipo, "url" to it.url)
        },
        "metodologia" to profile.metodologia,
        "direccion_referencia" to profile.direccionReferencia,
        "zonas_cobertura" to profile.zonasCobertura,
        "modalidades" to profile.modalidades.map { it.key },
        "disponibilidad_horaria" to profile.disponibilidadHoraria.map {
            mapOf("dia" to it.dia, "franjas" to it.franjas)
        },
        "tarifas" to mapOf(
            "sesion_presencial_cop" to profile.tarifas.sesionPresencialCop,
            "paquete_mensual_cop" to profile.tarifas.paqueteMensualCop,
            "asesoria_virtual_cop" to profile.tarifas.asesoriaVirtualCop
        ),
        "descuento_activo" to mapOf(
            "habilitado" to profile.descuentoActivo.habilitado,
            "tipo" to profile.descuentoActivo.tipo.key,
            "valor" to profile.descuentoActivo.valor,
            "condiciones" to profile.descuentoActivo.condiciones,
            "vigencia_fin" to profile.descuentoActivo.vigenciaFin
        )
    )

    fun coachProfileFrom(doc: DocumentSnapshot): CoachProfile {
        val tarifas = doc.mapField("tarifas")
        val desc = doc.mapField("descuento_activo")
        val defaultsRates = CoachRates()
        return CoachProfile(
            userId = doc.getString("user_id") ?: doc.id,
            especialidades = doc.stringListField("especialidades"),
            anosExperiencia = (doc.getLong("anos_experiencia") ?: 1L).toInt(),
            nivelTrayectoria = CoachTrajectory.fromKey(doc.getString("nivel_trayectoria")),
            estudios = doc.mapListField("estudios").map {
                CoachStudy(
                    institucion = it.string("institucion").orEmpty(),
                    titulo = it.string("titulo").orEmpty(),
                    ano = it.int("ano") ?: 2020,
                    verificado = it.bool("verificado") ?: false
                )
            },
            casosExito = doc.mapListField("casos_exito").map {
                SuccessCase(
                    descripcion = it.string("descripcion").orEmpty(),
                    duracionMeses = it.int("duracion_meses") ?: 3
                )
            },
            mediaPortafolio = doc.mapListField("media_portafolio").map {
                MediaItem(tipo = it.string("tipo") ?: "imagen", url = it.string("url").orEmpty())
            },
            metodologia = doc.getString("metodologia").orEmpty(),
            direccionReferencia = doc.getString("direccion_referencia").orEmpty(),
            zonasCobertura = doc.stringListField("zonas_cobertura"),
            modalidades = doc.stringListField("modalidades")
                .map { TrainingModality.fromKey(it) }
                .distinct()
                .ifEmpty { listOf(TrainingModality.PRESENCIAL) },
            disponibilidadHoraria = doc.mapListField("disponibilidad_horaria").map { day ->
                DaySchedule(
                    dia = day.string("dia") ?: "LUN",
                    franjas = (day["franjas"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                )
            },
            tarifas = CoachRates(
                sesionPresencialCop = tarifas?.int("sesion_presencial_cop") ?: defaultsRates.sesionPresencialCop,
                paqueteMensualCop = tarifas?.int("paquete_mensual_cop") ?: defaultsRates.paqueteMensualCop,
                asesoriaVirtualCop = tarifas?.int("asesoria_virtual_cop") ?: defaultsRates.asesoriaVirtualCop
            ),
            descuentoActivo = ActiveDiscount(
                habilitado = desc?.bool("habilitado") ?: false,
                tipo = DiscountType.fromKey(desc?.string("tipo")),
                valor = desc?.double("valor") ?: 0.0,
                condiciones = desc?.string("condiciones").orEmpty(),
                vigenciaFin = desc?.long("vigencia_fin") ?: 0L
            ),
            valoracionPromedio = doc.getDouble("valoracion_promedio") ?: 0.0,
            totalResenas = (doc.getLong("total_resenas") ?: 0L).toInt()
        )
    }

    // ---------- student_profiles ----------

    fun studentProfileToMap(profile: StudentProfile): Map<String, Any?> = mapOf(
        "user_id" to profile.userId,
        "objetivo" to profile.objetivo,
        "especialidades_interes" to profile.especialidadesInteres,
        "nivel_experiencia" to profile.nivelExperiencia.key,
        "zonas_preferidas" to profile.zonasPreferidas,
        "horarios_disponibles" to profile.horariosDisponibles.map {
            mapOf("dia" to it.dia, "franja" to it.franja)
        },
        "presupuesto_max_cop" to profile.presupuestoMaxCop,
        "modalidad_preferida" to profile.modalidadPreferida.key,
        "tiene_coach_activo" to profile.tieneCoachActivo
    )

    fun studentProfileFrom(doc: DocumentSnapshot): StudentProfile = StudentProfile(
        userId = doc.getString("user_id") ?: doc.id,
        objetivo = doc.getString("objetivo") ?: "hipertrofia",
        especialidadesInteres = doc.stringListField("especialidades_interes"),
        nivelExperiencia = StudentLevel.fromKey(doc.getString("nivel_experiencia")),
        zonasPreferidas = doc.stringListField("zonas_preferidas"),
        horariosDisponibles = doc.mapListField("horarios_disponibles").map {
            StudentSchedule(
                dia = it.string("dia") ?: "LUN",
                franja = it.string("franja") ?: "18:00-20:00"
            )
        },
        presupuestoMaxCop = (doc.getLong("presupuesto_max_cop") ?: 60000L).toInt(),
        modalidadPreferida = TrainingModality.fromKey(doc.getString("modalidad_preferida")),
        tieneCoachActivo = doc.getBoolean("tiene_coach_activo") ?: false
    )

    // ---------- open_requests ----------

    fun openRequestToMap(req: OpenRequest): Map<String, Any?> = mapOf(
        "id" to req.id,
        "alumno_id" to req.alumnoId,
        "alumno_nombre" to req.alumnoNombre,
        "objetivo" to req.objetivo,
        "especialidad" to req.especialidad,
        "zona" to req.zona,
        "horario" to req.horario,
        "presupuesto_cop" to req.presupuestoCop,
        "modalidad" to req.modalidad.key,
        "descripcion" to req.descripcion,
        "estado" to req.estado.key,
        "fecha_creacion" to req.fechaCreacion
    )

    fun openRequestFrom(doc: DocumentSnapshot): OpenRequest? {
        val alumnoId = doc.getString("alumno_id") ?: return null
        return OpenRequest(
            id = doc.getString("id") ?: doc.id,
            alumnoId = alumnoId,
            alumnoNombre = doc.getString("alumno_nombre").orEmpty(),
            objetivo = doc.getString("objetivo") ?: "hipertrofia",
            especialidad = doc.getString("especialidad") ?: "hipertrofia",
            zona = doc.getString("zona").orEmpty(),
            horario = doc.getString("horario").orEmpty(),
            presupuestoCop = (doc.getLong("presupuesto_cop") ?: 0L).toInt(),
            modalidad = TrainingModality.fromKey(doc.getString("modalidad")),
            descripcion = doc.getString("descripcion").orEmpty(),
            estado = OpenRequestStatus.fromKey(doc.getString("estado")),
            fechaCreacion = doc.getLong("fecha_creacion") ?: 0L
        )
    }

    // ---------- connection_proposals ----------

    fun proposalToMap(prop: ConnectionProposal): Map<String, Any?> = mapOf(
        "id" to prop.id,
        "emisor_id" to prop.emisorId,
        "emisor_nombre" to prop.emisorNombre,
        "receptor_id" to prop.receptorId,
        "receptor_nombre" to prop.receptorNombre,
        "tipo" to prop.tipo.key,
        "solicitud_origen_id" to prop.solicitudOrigenId,
        "mensaje" to prop.mensaje,
        "oferta_tarifa_cop" to prop.ofertaTarifaCop,
        "descuento_ofrecido" to prop.descuentoOfrecido,
        "horario_propuesto" to prop.horarioPropuesto,
        "estado" to prop.estado.key,
        "fecha_creacion" to prop.fechaCreacion
    )

    fun proposalFrom(doc: DocumentSnapshot): ConnectionProposal? {
        val emisorId = doc.getString("emisor_id") ?: return null
        val receptorId = doc.getString("receptor_id") ?: return null
        return ConnectionProposal(
            id = doc.getString("id") ?: doc.id,
            emisorId = emisorId,
            emisorNombre = doc.getString("emisor_nombre").orEmpty(),
            receptorId = receptorId,
            receptorNombre = doc.getString("receptor_nombre").orEmpty(),
            tipo = ProposalType.fromKey(doc.getString("tipo")),
            solicitudOrigenId = doc.getString("solicitud_origen_id"),
            mensaje = doc.getString("mensaje").orEmpty(),
            ofertaTarifaCop = (doc.getLong("oferta_tarifa_cop") ?: 0L).toInt(),
            descuentoOfrecido = doc.getString("descuento_ofrecido").orEmpty(),
            horarioPropuesto = doc.getString("horario_propuesto").orEmpty(),
            estado = ProposalStatus.fromKey(doc.getString("estado")),
            fechaCreacion = doc.getLong("fecha_creacion") ?: 0L
        )
    }
}
