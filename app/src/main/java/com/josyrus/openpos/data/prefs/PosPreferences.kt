package com.josyrus.openpos.data.prefs

import android.content.Context
import com.josyrus.openpos.data.remote.PosConfig

/** Lo que el modo "extensión de una PC" guarda en el teléfono (SharedPreferences "pos"). */
class PosPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("pos", Context.MODE_PRIVATE)
    private fun str(key: String, default: String = "") = prefs.getString(key, default) ?: default
    private fun put(vararg pairs: Pair<String, String>) = prefs.edit().apply { pairs.forEach { (k, v) -> putString(k, v) } }.apply()

    /** "local", "pc" o "" (aún no se elige). */
    var appMode: String
        get() = str("appMode")
        set(v) = put("appMode" to v)

    /** Último tema que mandó el POS ("#43a047 0"); null si nunca llegó. */
    var posTheme: String?
        get() = prefs.getString("theme", null)
        set(v) = put("theme" to v.orEmpty())

    var config: PosConfig
        get() = PosConfig(str("ip"), str("port", "8765"), str("key"), str("fp"))
        set(c) = put("ip" to c.ip, "port" to c.port, "key" to c.key, "fp" to c.fingerprint)

    /** Sesión del teléfono: el token que dio el POS al iniciar sesión con usuario y contraseña. */
    val token get() = str("token")
    val user get() = str("user")
    fun setSession(token: String, user: String) = put("token" to token, "user" to user)

    /** Idioma elegido en la app; "" = el del teléfono. */
    var language: String
        get() = str("language")
        set(v) = put("language" to v)

    /** La carta del mesero: cuadros ("grid") o lista. */
    var waiterGrid: Boolean
        get() = str("waiterView") == "grid"
        set(v) = put("waiterView" to if (v) "grid" else "list")
}
