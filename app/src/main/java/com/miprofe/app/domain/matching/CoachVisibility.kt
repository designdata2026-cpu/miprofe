package com.miprofe.app.domain.matching

import com.miprofe.app.domain.model.*

/** Qué coaches ve un alumno y en qué orden. */
object CoachVisibility {
    /** Verificados primero y, dentro de cada grupo, quien tiene zona, salvo que se busque virtual. */
    fun order(seeksVirtual: Boolean): Comparator<User> =
        compareByDescending<User> { it.estadoVerificacion == VerificationStatus.VERIFICADO }
            .thenByDescending { seeksVirtual || it.ubicacionBase.barrio.isNotBlank() }

    /** En pausa, rechazado o con el perfil de coach sin publicar no se envían propuestas. */
    fun canSendProposals(user: User, coach: CoachProfile?): Boolean = !user.sinPropuestas && coach?.borrador != true

    /** Sin verificar no se ofrece domicilio; si era lo único que daba, no sale. */
    fun visibleCoaches(users: List<User>, profiles: Map<String, CoachProfile>): List<Pair<User, CoachProfile>> =
        users.mapNotNull { user ->
            if (user.rol != UserRole.COACH || !user.activo || !user.perfilCompletado || user.pausado ||
                user.estadoVerificacion == VerificationStatus.RECHAZADO
            ) return@mapNotNull null
            val profile = profiles[user.id]?.takeUnless { it.borrador } ?: return@mapNotNull null
            if (user.estadoVerificacion == VerificationStatus.VERIFICADO) return@mapNotNull user to profile
            val open = profile.modalidades - TrainingModality.DOMICILIO
            if (open.isEmpty()) null else user to profile.copy(modalidades = open)
        }

    fun selfCheck() {
        val verified = User(id = "v", rol = UserRole.COACH, estadoVerificacion = VerificationStatus.VERIFICADO)
        val pending = verified.copy(id = "p", estadoVerificacion = VerificationStatus.PENDIENTE)
        val home = listOf(TrainingModality.DOMICILIO)
        val both = CoachProfile(modalidades = home + TrainingModality.PRESENCIAL)
        fun seen(user: User, profile: CoachProfile = both) =
            visibleCoaches(listOf(user), mapOf(user.id to profile)).singleOrNull()?.second?.modalidades

        check(seen(verified) == both.modalidades)
        check(seen(verified, both.copy(borrador = true)) == null)
        check(seen(pending) == listOf(TrainingModality.PRESENCIAL))
        check(seen(pending, CoachProfile(modalidades = home)) == null)
        check(seen(verified, CoachProfile(modalidades = home)) == home)
        check(seen(verified.copy(pausado = true)) == null)
        check(seen(verified.copy(activo = false)) == null)
        check(seen(verified.copy(perfilCompletado = false)) == null)
        check(seen(verified.copy(estadoVerificacion = VerificationStatus.RECHAZADO)) == null)
        check(seen(verified.copy(rol = UserRole.ALUMNO)) == null)
        check(canSendProposals(verified, both) && canSendProposals(pending, both))
        check(!canSendProposals(verified, both.copy(borrador = true)))
        check(!canSendProposals(verified.copy(pausado = true), both))
        check(!canSendProposals(verified.copy(estadoVerificacion = VerificationStatus.RECHAZADO), null))
        check(canSendProposals(verified.copy(rol = UserRole.ALUMNO), null))
        val noZone = verified.copy(id = "s", ubicacionBase = GeoLocation(barrio = ""))
        check(listOf(pending, noZone, verified).sortedWith(order(false)).map { it.id } == listOf("v", "s", "p"))
        check(listOf(noZone, verified).sortedWith(order(true)).map { it.id } == listOf("s", "v"))
    }
}
