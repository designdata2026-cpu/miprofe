package com.miprofe.app.data.local

import android.content.Context
import com.miprofe.app.domain.model.AvatarStyle

/** Lo que "Hola otra vez" necesita. Nunca la clave ni las medidas. */
data class Greeting(val nombre: String, val correo: String, val avatar: AvatarStyle)

/** Preferencias de la entrada: solo en este celular (ver data_extraction_rules.xml). */
class DevicePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("entrada", Context.MODE_PRIVATE)

    var tourSeen: Boolean
        get() = prefs.getBoolean("recorrido", false)
        set(value) = prefs.edit().putBoolean("recorrido", value).apply()

    /** A quién le toca entrenar en la próxima carga. */
    var turno: Int
        get() = prefs.getInt("turno", 0)
        set(value) = prefs.edit().putInt("turno", value).apply()

    fun greeting(): Greeting? {
        val correo = prefs.getString("correo", null) ?: return null
        fun read(key: String, default: String) = prefs.getString(key, default) ?: default
        return Greeting(
            nombre = read("nombre", ""),
            correo = correo,
            avatar = AvatarStyle(
                figura = read("figura", "masculino"),
                piel = read("piel", "media"),
                pelo = read("pelo", "corto"),
                colorPelo = read("color_pelo", "negro"),
                ropa = read("ropa", "azul"),
                atletico = prefs.getBoolean("atletico", false),
                barba = read("barba", "ninguna"),
                prenda = read("prenda", "camiseta"),
                diseno = read("diseno", "lisa"),
                inferior = read("inferior", "short"),
                inferiorColor = read("inferior_color", "negro"),
                tenis = read("tenis", "negro"),
                extras = AvatarStyle.extrasFrom(
                    prefs.getString("extras", null)?.split(",")?.filter { it.isNotBlank() },
                    prefs.getString("accesorio", null)
                )
            )
        )
    }

    fun save(greeting: Greeting) = prefs.edit()
        .putString("nombre", greeting.nombre)
        .putString("correo", greeting.correo)
        .putString("figura", greeting.avatar.figura)
        .putString("piel", greeting.avatar.piel)
        .putString("pelo", greeting.avatar.pelo)
        .putString("color_pelo", greeting.avatar.colorPelo)
        .putString("ropa", greeting.avatar.ropa)
        .putBoolean("atletico", greeting.avatar.atletico)
        .putString("barba", greeting.avatar.barba)
        .putString("prenda", greeting.avatar.prenda)
        .putString("diseno", greeting.avatar.diseno)
        .putString("inferior", greeting.avatar.inferior)
        .putString("inferior_color", greeting.avatar.inferiorColor)
        .putString("tenis", greeting.avatar.tenis)
        .putString("extras", greeting.avatar.extras.joinToString(","))
        .apply()

    fun forget() {
        val seen = tourSeen
        val next = turno
        prefs.edit().clear().putBoolean("recorrido", seen).putInt("turno", next).apply()
    }
}
