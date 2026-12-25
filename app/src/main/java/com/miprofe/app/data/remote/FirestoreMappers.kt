package com.miprofe.app.data.remote

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.miprofe.app.domain.catalog.GymCatalogs
import com.miprofe.app.domain.catalog.Medida
import com.miprofe.app.domain.catalog.Medidas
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
        const val LINKS = "vinculos"
        const val VERIFICATIONS = "coach_verificaciones"
        const val PRIVATE = "private"
        const val CONSENTS = "consentimientos"
        const val REPORTS = "reportes"
        const val CONFIG = "config"
    }

    /** Documentos de users/{uid}/private. */
    object Private {
        const val CONTACT = "contacto"
        const val BODY = "cuerpo"
        const val LOCATION = "ubicacion"
        const val ONBOARDING = "onboarding"
        const val NOTICES = "avisos"
        const val HEALTH = "salud"
        const val MEASURES = "medidas"
        /** El motivo de un rechazo. Solo lo borra el admin: no entra en [ALL]. */
        const val REVIEW = "revision"
        val ALL = listOf(CONTACT, BODY, LOCATION, ONBOARDING, NOTICES, HEALTH, MEASURES)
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

    private fun avatarToMap(a: AvatarStyle): Map<String, Any> = mapOf(
        "figura" to a.figura, "piel" to a.piel, "pelo" to a.pelo,
        "color_pelo" to a.colorPelo, "ropa" to a.ropa, "atletico" to a.atletico,
        "barba" to a.barba, "prenda" to a.prenda, "diseno" to a.diseno, "inferior" to a.inferior,
        "inferior_color" to a.inferiorColor, "tenis" to a.tenis, "extras" to a.extras
    )

    private fun avatarFrom(data: Map<*, *>?): AvatarStyle? {
        if (data == null) return null
        val base = AvatarStyle()
        fun text(key: String, default: String) = data[key] as? String ?: default
        return AvatarStyle(
            figura = text("figura", base.figura),
            piel = text("piel", base.piel),
            pelo = text("pelo", base.pelo),
            colorPelo = text("color_pelo", base.colorPelo),
            ropa = text("ropa", base.ropa),
            atletico = data["atletico"] as? Boolean ?: base.atletico,
            barba = text("barba", base.barba),
            prenda = text("prenda", base.prenda),
            diseno = text("diseno", base.diseno),
            inferior = text("inferior", base.inferior),
            inferiorColor = text("inferior_color", base.inferiorColor),
            tenis = text("tenis", base.tenis),
            extras = AvatarStyle.extrasFrom(
                (data["extras"] as? List<*>)?.filterIsInstance<String>(), data["accesorio"] as? String
            )
        )
    }

    fun userToMap(user: User): Map<String, Any?> = mapOf(
        "id" to user.id,
        "nombre" to user.nombre,
        "rol" to user.rol.key,
        "estado_verificacion" to user.estadoVerificacion.key,
        "zona_id" to GymCatalogs.zoneIdOf(user.ubicacionBase.barrio).orEmpty(),
        "fecha_registro" to user.fechaRegistro,
        "activo" to user.activo,
        "foto_perfil_uri" to user.fotoPerfilUri,
        "genero_cuerpo" to user.generoCuerpo,
        "perfil_completado" to user.perfilCompletado
    ) +
        listOfNotNull(user.avatar?.let { "avatar" to avatarToMap(it) })

    /**
     * [includeContact] e [includeBody] leen además los campos de antes de separar los datos,
     * para cuentas sin migrar. Solo se escribe en el sitio nuevo.
     */
    fun userFrom(doc: DocumentSnapshot, includeContact: Boolean = false, includeBody: Boolean = false): User? {
        val nombre = doc.getString("nombre") ?: return null
        val old = doc.mapField("ubicacion_base")
        val zone = GymCatalogs.zoneById(doc.getString("zona_id"))
            ?: GymCatalogs.zoneById(old?.string("barrio")?.let { GymCatalogs.zoneIdOf(it) })
        val defaults = GeoLocation()
        var location = GeoLocation(
            latitud = zone?.latitud ?: defaults.latitud,
            longitud = zone?.longitud ?: defaults.longitud,
            barrio = zone?.nombre.orEmpty(),
            ciudad = zone?.ciudad.orEmpty()
        )
        if (includeBody && old != null) {
            location = location.copy(
                latitud = old.double("latitud") ?: location.latitud,
                longitud = old.double("longitud") ?: location.longitud
            )
        }
        return User(
            id = doc.id,
            nombre = nombre,
            email = if (includeContact) doc.getString("email").orEmpty() else "",
            telefonoContacto = if (includeContact) doc.getString("telefono_contacto").orEmpty() else "",
            rol = UserRole.fromKey(doc.getString("rol")),
            estadoVerificacion = VerificationStatus.fromKey(doc.getString("estado_verificacion")),
            ubicacionBase = location,
            fechaRegistro = doc.getLong("fecha_registro") ?: nowSeconds(),
            activo = doc.getBoolean("activo") ?: true,
            fotoPerfilUri = doc.getString("foto_perfil_uri").orEmpty(),
            pesoKg = if (includeBody) doc.getDouble("peso_kg")?.toFloat() else null,
            estaturaCm = if (includeBody) doc.getLong("estatura_cm")?.toInt() else null,
            generoCuerpo = doc.getString("genero_cuerpo") ?: "neutro",
            avatar = avatarFrom(doc.get("avatar") as? Map<*, *>),
            perfilCompletado = doc.getBoolean("perfil_completado") ?: false,
            pausado = doc.getBoolean("pausado") ?: false
        )
    }

    // ---------- users/{uid}/private ----------

    fun contactToMap(user: User): Map<String, Any?> =
        mapOf("email" to user.email, "telefono" to user.telefonoContacto)

    fun User.withContact(data: Map<String, Any?>): User =
        copy(email = data.string("email").orEmpty(), telefonoContacto = data.string("telefono").orEmpty())

    /** Sin año de nacimiento no hay documento: las reglas exigen mayoría de edad. Las medidas omitidas no se escriben. */
    fun bodyToMap(user: User): Map<String, Any>? {
        val year = user.anioNacimiento ?: return null
        return buildMap {
            put("anio_nacimiento", year)
            put("mayor_de_edad", true)
            user.pesoKg?.let { put("peso_kg", it) }
            user.estaturaCm?.let { put("estatura_cm", it) }
            if (user.figuraFija) put("figura_fija", true)
            put("actualizado_en", nowSeconds())
        }
    }

    fun User.withBody(data: Map<String, Any?>): User = copy(
        anioNacimiento = data.int("anio_nacimiento"),
        pesoKg = data.double("peso_kg")?.toFloat(),
        estaturaCm = data.int("estatura_cm"),
        figuraFija = data["figura_fija"] as? Boolean ?: false
    )

    /** true si el punto es solo el centro de la zona: no hay nada privado que guardar. */
    fun isZoneCenter(location: GeoLocation): Boolean {
        val zone = GymCatalogs.zoneById(GymCatalogs.zoneIdOf(location.barrio)) ?: return true
        return zone.latitud == location.latitud && zone.longitud == location.longitud
    }

    fun locationToMap(location: GeoLocation): Map<String, Any?> =
        mapOf("latitud" to location.latitud, "longitud" to location.longitud)

    fun User.withLocation(data: Map<String, Any?>): User = copy(
        ubicacionBase = ubicacionBase.copy(
            latitud = data.double("latitud") ?: ubicacionBase.latitud,
            longitud = data.double("longitud") ?: ubicacionBase.longitud
        )
    )

    // ---------- private/onboarding ----------

    fun setupToMap(rol: UserRole, step: Int, answers: SetupAnswers, finished: Boolean): Map<String, Any> {
        val names = if (rol == UserRole.COACH) listOf("cuerpo", "especialidades", "zona", "horarios", "tarifa", "diagnostica", "vista")
        else listOf("cuerpo", "entrenamiento", "horarios")
        val skipped = listOfNotNull(
            "foto".takeIf { answers.fotoPerfilUri.isBlank() },
            "peso".takeIf { answers.pesoKg == null },
            "estatura".takeIf { answers.estaturaCm == null }
        )
        return buildMap {
            put("version", if (rol == UserRole.COACH) 2 else 1)
            put("rol", rol.key)
            put("paso", step)
            put("completados", if (finished) names else names.take(step))
            put("omitidos", skipped)
            put("actualizado_en", nowSeconds())
            // Al terminar las respuestas ya viven en sus documentos.
            if (!finished) put("respuestas", buildMap<String, Any> {
                put("foto", answers.fotoPerfilUri)
                answers.pesoKg?.let { put("peso_kg", it) }
                answers.estaturaCm?.let { put("estatura_cm", it) }
                put("genero", answers.generoCuerpo)
                answers.avatar?.let { put("avatar", avatarToMap(it)) }
                put("figura_fija", answers.figuraFija)
                put("zona", answers.ubicacion.barrio)
                put("latitud", answers.ubicacion.latitud)
                put("longitud", answers.ubicacion.longitud)
                put("objetivo", answers.objetivo)
                put("especialidades", answers.especialidades)
                put("modalidades", answers.modalidades.map { it.key })
                put("presupuesto", answers.presupuestoCop)
                put("frase", answers.frase)
                put("fuertes", answers.fuertes)
                put("zonas", answers.zonasCobertura)
                answers.virtualCop?.let { put("virtual", it) }
                answers.paqueteCop?.let { put("paquete", it) }
                answers.ofertaInicial?.let { put("oferta_inicial", diagnosticToMap(it)) }
                put("horarios", answers.horarios.map { mapOf("dia" to it.first, "franja" to it.second) })
            })
        }
    }

    fun setupFrom(doc: DocumentSnapshot): SetupProgress? {
        if (!doc.exists()) return null
        // Un avance del coach de antes traía respuestas puestas por la app: quedan foto y personaje.
        val outdated = doc.getString("rol") == UserRole.COACH.key && (doc.getLong("version") ?: 1L) < 2L
        val answers = doc.mapField("respuestas")?.let { stored ->
            val r = if (outdated) stored.filterKeys { it in setOf("foto", "genero", "avatar", "figura_fija") } else stored
            val zone = GymCatalogs.zoneById(GymCatalogs.zoneIdOf(r.string("zona").orEmpty()))
            fun strings(key: String) = (r[key] as? List<*>)?.filterIsInstance<String>().orEmpty()
            SetupAnswers(
                fotoPerfilUri = r.string("foto").orEmpty(),
                pesoKg = r.double("peso_kg")?.toFloat(),
                estaturaCm = r.int("estatura_cm"),
                generoCuerpo = r.string("genero") ?: "neutro",
                avatar = avatarFrom(r["avatar"] as? Map<*, *>),
                figuraFija = r["figura_fija"] as? Boolean ?: false,
                ubicacion = GeoLocation(
                    latitud = r.double("latitud") ?: GeoLocation().latitud,
                    longitud = r.double("longitud") ?: GeoLocation().longitud,
                    barrio = zone?.nombre.orEmpty(),
                    ciudad = zone?.ciudad.orEmpty()
                ),
                objetivo = r.string("objetivo") ?: "hipertrofia",
                especialidades = strings("especialidades"),
                presupuestoCop = r.int("presupuesto") ?: 0,
                horarios = (r["horarios"] as? List<*>).orEmpty().mapNotNull { raw ->
                    val slot = raw as? Map<*, *>
                    val day = slot?.get("dia") as? String
                    val hours = slot?.get("franja") as? String
                    if (day != null && hours != null) day to hours else null
                }.toSet(),
                frase = r.string("frase").orEmpty(),
                fuertes = strings("fuertes"),
                modalidades = strings("modalidades").map { TrainingModality.fromKey(it) },
                zonasCobertura = strings("zonas"),
                virtualCop = r.int("virtual"),
                paqueteCop = r.int("paquete"),
                ofertaInicial = diagnosticFrom(r["oferta_inicial"])
            )
        }
        return SetupProgress(
            paso = if (outdated) 0 else (doc.getLong("paso") ?: 0L).toInt(),
            respuestas = answers,
            pasoId = doc.getString("paso_id").orEmpty(),
            completados = doc.stringListField("completados").toSet(),
            omitidos = doc.stringListField("omitidos").toSet()
        )
    }

    private fun diagnosticToMap(offer: DiagnosticClass) =
        mapOf("duracion_min" to offer.duracionMin, "precio_cop" to offer.precioCop)

    private fun diagnosticFrom(raw: Any?): DiagnosticClass? {
        val map = raw as? Map<*, *> ?: return null
        val minutes = (map["duracion_min"] as? Number)?.toInt()?.takeIf { it in DiagnosticClass.DURATIONS } ?: return null
        val price = (map["precio_cop"] as? Number)?.toInt()?.takeIf { it >= 0 } ?: return null
        return DiagnosticClass(minutes, price)
    }

    // ---------- coach_profiles ----------

    /** Para guardar con merge: lo que quedó sin responder se borra del documento. */
    fun coachProfileMerge(profile: CoachProfile): Map<String, Any?> =
        mapOf("anos_experiencia" to FieldValue.delete(), "oferta_inicial" to FieldValue.delete()) + coachProfileToMap(profile)

    /**
     * No incluye valoracion_promedio ni total_resenas: esos campos solo los debe
     * escribir el backend (las reglas lo impiden desde la app). Se guarda con merge
     * para no borrarlos.
     */
    fun coachProfileToMap(profile: CoachProfile): Map<String, Any?> = listOfNotNull(
        profile.anosExperiencia?.let { "anos_experiencia" to it },
        profile.ofertaInicial?.let { "oferta_inicial" to diagnosticToMap(it) }
    ).toMap() + mapOf(
        "user_id" to profile.userId,
        "especialidades" to profile.especialidades,
        "nivel_trayectoria" to profile.nivelTrayectoria.key,
        "estudios" to profile.estudios.map {
            mapOf(
                "institucion" to it.institucion,
                "titulo" to it.titulo,
                "ano" to it.ano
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
        "zonas_cobertura" to profile.zonasCobertura,
        "frase" to profile.frase,
        "estado_publicacion" to if (profile.borrador) "borrador" else "publicado",
        "fuertes" to profile.fuertes,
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
        // Sin el campo es presencial; una lista vacía es que aún no responde.
        val modalities = if (doc.get("modalidades") == null) listOf(TrainingModality.PRESENCIAL)
        else doc.stringListField("modalidades").map { TrainingModality.fromKey(it) }.distinct()
        val specialties = doc.stringListField("especialidades")
        return CoachProfile(
            userId = doc.getString("user_id") ?: doc.id,
            especialidades = specialties,
            frase = doc.getString("frase").orEmpty().take(90),
            // Sin el campo es una cuenta anterior: vale como publicada.
            borrador = doc.getString("estado_publicacion") == "borrador",
            fuertes = doc.stringListField("fuertes").filter { it in specialties }.take(3),
            anosExperiencia = doc.getLong("anos_experiencia")?.toInt(),
            ofertaInicial = diagnosticFrom(doc.get("oferta_inicial")),
            nivelTrayectoria = CoachTrajectory.fromKey(doc.getString("nivel_trayectoria")),
            estudios = doc.mapListField("estudios").map {
                CoachStudy(
                    institucion = it.string("institucion").orEmpty(),
                    titulo = it.string("titulo").orEmpty(),
                    // El sello no se lee de aquí (el coach puede escribirlo): sale de coach_verificaciones.
                    ano = it.int("ano") ?: 2020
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
            zonasCobertura = doc.stringListField("zonas_cobertura"),
            modalidades = modalities,
            disponibilidadHoraria = doc.mapListField("disponibilidad_horaria").map { day ->
                DaySchedule(
                    dia = day.string("dia") ?: "LUN",
                    franjas = (day["franjas"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                )
            },
            tarifas = CoachRates.stored(
                tarifas?.int("sesion_presencial_cop"),
                tarifas?.int("paquete_mensual_cop"),
                tarifas?.int("asesoria_virtual_cop"),
                virtualOnly = modalities == listOf(TrainingModality.VIRTUAL)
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

    // ---------- coach_verificaciones ----------

    /** Copia de los títulos que revisó el admin. */
    fun reviewedStudiesFrom(doc: DocumentSnapshot): List<CoachStudy> =
        doc.mapListField("estudios_verificados").map {
            CoachStudy(it.string("institucion").orEmpty(), it.string("titulo").orEmpty(), it.int("ano") ?: 2020)
        }

    // ---------- student_profiles ----------

    fun studentProfileToMap(profile: StudentProfile): Map<String, Any?> = mapOf(
        "user_id" to profile.userId,
        "objetivo" to profile.objetivo,
        "especialidades_interes" to profile.especialidadesInteres,
        "nivel_experiencia" to profile.nivelExperiencia?.key,
        "zonas_preferidas" to profile.zonasPreferidas,
        "horarios_disponibles" to profile.horariosDisponibles.map {
            mapOf("dia" to it.dia, "franja" to it.franja)
        },
        "presupuesto_max_cop" to profile.presupuestoMaxCop,
        "modalidad_preferida" to profile.modalidadPreferida?.key,
        "tiene_coach_activo" to profile.tieneCoachActivo,
        "antiguedad" to profile.antiguedad,
        "lugar" to profile.lugar,
        "disciplina_actual" to profile.disciplinaActual,
        "disciplina_deseada" to profile.disciplinaDeseada,
        "estilo_profe" to profile.estiloProfe,
        "ciudad" to profile.ciudad
    )

    fun studentProfileFrom(doc: DocumentSnapshot): StudentProfile = StudentProfile(
        userId = doc.getString("user_id") ?: doc.id,
        objetivo = doc.getString("objetivo").orEmpty(),
        especialidadesInteres = doc.stringListField("especialidades_interes"),
        nivelExperiencia = doc.getString("nivel_experiencia")?.let(StudentLevel::fromKey),
        zonasPreferidas = doc.stringListField("zonas_preferidas"),
        horariosDisponibles = doc.mapListField("horarios_disponibles").map {
            StudentSchedule(
                dia = it.string("dia") ?: "LUN",
                franja = it.string("franja") ?: "18:00-20:00"
            )
        },
        presupuestoMaxCop = doc.getLong("presupuesto_max_cop")?.toInt(),
        modalidadPreferida = doc.getString("modalidad_preferida")?.let(TrainingModality::fromKey),
        tieneCoachActivo = doc.getBoolean("tiene_coach_activo") ?: false,
        antiguedad = doc.getString("antiguedad").orEmpty(),
        lugar = doc.getString("lugar").orEmpty(),
        disciplinaActual = doc.getString("disciplina_actual").orEmpty(),
        disciplinaDeseada = doc.getString("disciplina_deseada").orEmpty(),
        estiloProfe = doc.stringListField("estilo_profe"),
        ciudad = doc.getString("ciudad").orEmpty()
    )

    // ---------- private/salud y avance del cuestionario ----------

    fun healthToMap(data: HealthData): Map<String, Any> = mapOf(
        "molestias" to data.molestias.map {
            mapOf("zona" to it.zona, "momento" to if (it.actual) "actual" else "pasada")
        },
        "nota" to data.nota
    )

    fun healthFrom(doc: DocumentSnapshot): HealthData? = if (!doc.exists()) null else HealthData(
        molestias = doc.mapListField("molestias").map {
            Molestia(it.string("zona").orEmpty(), it.string("momento") == "actual")
        },
        nota = doc.getString("nota").orEmpty()
    )

    fun measuresToMap(data: Medidas): Map<String, Any> = data.entries.associate { it.key.key to it.value }

    fun measuresFrom(doc: DocumentSnapshot): Medidas? = if (!doc.exists()) null else Medida.entries.mapNotNull { medida ->
        val history = doc.mapField(medida.key).orEmpty()
            .mapNotNull { (date, cm) -> (cm as? Number)?.let { date to it.toInt() } }.toMap()
        if (history.isEmpty()) null else medida to history
    }.toMap()

    fun studentSetupToMap(progress: SetupProgress, finished: Boolean): Map<String, Any?> = mapOf(
        "version" to 2,
        "rol" to UserRole.ALUMNO.key,
        "paso_id" to progress.pasoId,
        "completados" to progress.completados.toList(),
        "omitidos" to progress.omitidos.toList(),
        "terminado" to finished,
        "actualizado_en" to FieldValue.serverTimestamp()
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
        "fecha_creacion" to prop.fechaCreacion,
        "turno_de" to prop.decideId,
        "contraofertaron" to prop.contraofertaron
    ) + listOfNotNull(prop.claseDiagnostica?.let { "clase_diagnostica" to diagnosticToMap(it) })

    /** Las claves son las que aceptan las reglas al crear. */
    fun reportToMap(report: AdminReport): Map<String, Any> = mapOf(
        "tipo" to report.tipo,
        "motivo" to report.motivo,
        "detalle" to report.detalle,
        "reportado_por" to report.reportadoPorId,
        "zona_id" to report.zonaId,
        "estado" to report.estado,
        "creado_en" to FieldValue.serverTimestamp()
    ) + if (report.tipo == "coach") mapOf("coach_id" to report.coachId, "propuesta_id" to report.propuestaId)
    else mapOf("pantalla" to report.pantalla, "version" to report.version)

    fun reportFrom(doc: DocumentSnapshot): AdminReport? {
        return AdminReport(
            id = doc.id,
            tipo = doc.getString("tipo") ?: return null,
            motivo = doc.getString("motivo").orEmpty(),
            detalle = doc.getString("detalle").orEmpty(),
            reportadoPorId = doc.getString("reportado_por").orEmpty(),
            zonaId = doc.getString("zona_id").orEmpty(),
            estado = doc.getString("estado") ?: "abierto",
            creadoEn = doc.getTimestamp("creado_en")?.seconds ?: (System.currentTimeMillis() / 1000L),
            coachId = doc.getString("coach_id").orEmpty(),
            propuestaId = doc.getString("propuesta_id").orEmpty(),
            pantalla = doc.getString("pantalla").orEmpty(),
            version = doc.getString("version").orEmpty(),
            resueltoEn = doc.getTimestamp("resuelto_en")?.seconds
        )
    }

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
            fechaCreacion = doc.getLong("fecha_creacion") ?: 0L,
            turnoDe = doc.getString("turno_de").orEmpty(),
            contraofertaron = (doc.get("contraofertaron") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            precioAnterior = doc.getLong("precio_anterior")?.toInt(),
            horarioAnterior = doc.getString("horario_anterior"),
            terminadaPor = doc.getString("terminada_por").orEmpty(),
            terminadaEn = doc.getTimestamp("terminada_en")?.seconds,
            claseDiagnostica = diagnosticFrom(doc.get("clase_diagnostica"))
        )
    }
}
