package com.josyrus.openpos.data.remote

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

/** Respuesta del POS; [text] ya viene en el idioma de la app para mostrarlo. [status] 0 = sin conexión. */
data class PosReply(val status: Int, val text: String) {
    val ok get() = status == 200
}

/**
 * HTTPS al POS con su certificado fijado por huella. Solo transporte: no sabe qué significa cada ruta (eso es [PosApi]).
 * [onThemeHeader]: cada respuesta trae "X-Pos-Theme" (el admin pudo cambiar el tema).
 * Los avisos del POS se traducen por su clave ([PosMessages]); el JSON no se toca.
 */
class PosHttpClient(private val strings: AppStrings, private val onThemeHeader: (String?) -> Unit) {
    /** Corre fuera del hilo de la UI. [url] null = datos de conexión inválidos. */
    suspend fun call(config: PosConfig, url: String?, method: String = "GET", body: ByteArray? = null,
                     contentType: String = "image/jpeg"): PosReply = withContext(Dispatchers.IO) {
        if (url == null) return@withContext PosReply(0, strings(R.string.net_check_connection_settings))
        try {
            val conn = URL(url).openConnection() as HttpsURLConnection
            conn.sslSocketFactory = PosLink.pinnedSocketFactory(config.fingerprint)
            conn.hostnameVerifier = HostnameVerifier { _, _ -> true } // la identidad la da la huella, no el nombre del equipo
            conn.connectTimeout = 5000 // wifi con señal débil o el teléfono saliendo de ahorro de energía tardan en conectar
            conn.readTimeout = 10000
            conn.requestMethod = method
            try {
                if (method == "POST") {
                    val bytes = body ?: ByteArray(0)
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", contentType)
                    conn.setFixedLengthStreamingMode(bytes.size)
                    conn.outputStream.use { it.write(bytes) }
                }
                val status = conn.responseCode
                onThemeHeader(conn.getHeaderField("X-Pos-Theme")) // se nota en la siguiente consulta
                val text = (if (status < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }?.trim().orEmpty()
                PosReply(status, if (text.isEmpty()) strings(R.string.net_pos_replied, status)
                    else PosMessages.translate(conn.getHeaderField("X-Msg"), strings) ?: text)
            } finally {
                conn.disconnect()
            }
        } catch (e: SSLException) {
            PosReply(0, strings(R.string.net_wrong_fingerprint))
        } catch (e: Exception) {
            PosReply(0, strings(R.string.net_no_connection))
        }
    }
}
