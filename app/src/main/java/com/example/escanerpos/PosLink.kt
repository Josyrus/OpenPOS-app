package com.example.escanerpos

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/** Dónde está el POS: los datos de su Configuración de tienda → Escáner de teléfono (o su código QR). */
data class PosConfig(val ip: String, val port: String, val key: String, val fingerprint: String = "") {
    val isComplete get() = ip.isNotBlank() && port.isNotBlank() && key.isNotBlank() && PosLink.isFingerprint(fingerprint)
}

object PosLink {
    private val host = Regex("^[A-Za-z0-9.-]{1,253}$") // IP o nombre de equipo, sin http:// ni /

    /** URL de [path] en el POS con la clave y [params], o null si la IP, el puerto o la clave no son válidos. */
    fun url(config: PosConfig, path: String, params: Map<String, String>): String? {
        val ip = config.ip.trim()
        val port = config.port.trim().toIntOrNull()
        val key = config.key.trim()
        if (!host.matches(ip) || port == null || port !in 1..65535 || key.isEmpty()) return null
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        val query = (mapOf("k" to key) + params).entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        return "https://$ip:$port$path?$query"
    }

    /** URL para mandar [code] al ticket abierto en Ventas. */
    fun scanUrl(config: PosConfig, code: String) = url(config, "/scan", mapOf("code" to code))

    /** La huella como la muestra el POS: 64 caracteres hex; se aceptan mayúsculas, ":" y espacios. */
    fun normalizeFingerprint(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    fun isFingerprint(s: String) = Regex("^[0-9a-f]{64}$").matches(s)

    /** SHA-256 del certificado en hex: lo mismo que calcula el POS (TlsIdentity::fingerprint). */
    fun fingerprintOf(der: ByteArray) = MessageDigest.getInstance("SHA-256").digest(der).joinToString("") { "%02x".format(it) }

    /** Datos del QR de Configuración de tienda: openpos://escaner?ip=..&port=..&k=..&fp=..; null si no es de OpenPOS. */
    fun fromQr(text: String): PosConfig? {
        val uri = runCatching { URI(text.trim()) }.getOrNull() ?: return null
        if (uri.scheme != "openpos" || uri.host != "escaner") return null
        val q = uri.rawQuery.orEmpty().split("&").mapNotNull {
            val (k, v) = it.split("=", limit = 2).takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            k to URLDecoder.decode(v, "UTF-8")
        }.toMap()
        val config = PosConfig(q["ip"].orEmpty(), q["port"].orEmpty(), q["k"].orEmpty(), normalizeFingerprint(q["fp"].orEmpty()))
        return config.takeIf { it.isComplete && url(it, "/", emptyMap()) != null }
    }

    /**
     * Conexión que solo acepta el certificado del POS con [fingerprint]: es autofirmado (no hay autoridad que
     * pagar), así que la confianza viene de la huella del QR. Otro equipo en el wifi no puede hacerse pasar por el POS.
     */
    fun pinnedSocketFactory(fingerprint: String): SSLSocketFactory {
        val trust = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = throw CertificateException()
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                val actual = chain.firstOrNull()?.encoded?.let(::fingerprintOf) ?: throw CertificateException("Sin certificado")
                if (!MessageDigest.isEqual(actual.toByteArray(), fingerprint.toByteArray()))
                    throw CertificateException("La huella del POS no coincide")
            }
            override fun getAcceptedIssuers() = arrayOf<X509Certificate>()
        }
        return SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }.socketFactory
    }
}
