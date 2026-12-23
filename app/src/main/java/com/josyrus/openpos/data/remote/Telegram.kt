package com.josyrus.openpos.data.remote

import android.content.Context
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.i18n.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Avisos al administrador por Telegram, con su propio bot. El token va aparte de la base, en un archivo que no se respalda. */
class Telegram(context: Context, private val settings: SettingsRepository, private val strings: AppStrings) {
    private val secrets = context.getSharedPreferences("secretos", Context.MODE_PRIVATE) // excluido en res/xml/*backup*
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var token: String
        get() = secrets.getString("telegram_token", "").orEmpty()
        set(v) = secrets.edit().putString("telegram_token", v.trim()).apply()
    var chatId: String
        get() = settings.get("telegram_chat")
        set(v) = settings.set("telegram_chat", v.trim())
    var enabled: Boolean
        get() = settings.get("telegram") == "1"
        set(v) = settings.set("telegram", if (v) "1" else "0")

    /** Avisa sin esperar. shortcut: sin internet el aviso se pierde (queda en Registros); guardar una cola si hace falta reenviarlos. */
    fun notify(title: String, vararg lines: String) {
        if (enabled) scope.launch { send(title, *lines) }
    }

    /** null si llegó; si no, el motivo. Nunca incluye la URL: lleva el token. */
    suspend fun send(title: String, vararg lines: String): String? = withContext(Dispatchers.IO) {
        if (!Regex("^\\d+:[A-Za-z0-9_-]+$").matches(token) || chatId.isEmpty()) return@withContext strings(R.string.telegram_missing)
        val html = (listOf("<b>${escape(title)}</b>") + lines.map(::escape)).joinToString("\n")
        val body = JSONObject().put("chat_id", chatId).put("text", html).put("parse_mode", "HTML").toString().toByteArray()
        try {
            val c = URL("https://api.telegram.org/bot$token/sendMessage").openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.connectTimeout = 15_000; c.readTimeout = 15_000; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body) }
                when (c.responseCode) {
                    200 -> null
                    401, 404 -> strings(R.string.telegram_bad_token)
                    400, 403 -> strings(R.string.telegram_bad_chat)
                    else -> strings(R.string.telegram_failed, c.responseCode)
                }
            } finally { c.disconnect() }
        } catch (e: java.io.IOException) { strings(R.string.telegram_no_internet) }
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
