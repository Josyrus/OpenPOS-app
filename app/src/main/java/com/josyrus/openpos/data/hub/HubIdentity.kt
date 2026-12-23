package com.josyrus.openpos.data.hub

import com.josyrus.openpos.data.remote.PosLink
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

/**
 * Identidad del teléfono central: su llave y certificado (se crean la primera vez y no cambian: los otros teléfonos
 * guardaron su huella) y la clave de conexión que va en el QR. [dir]: noBackupFilesDir, para que no salga en respaldos.
 */
class HubIdentity(dir: File) {
    private val file = File(dir, "central.p12")
    private val keyFile = File(dir, "central.key")
    private val pass = "openpos".toCharArray() // fija: la protección es el directorio privado de la app

    private val store: KeyStore = KeyStore.getInstance("PKCS12").apply {
        if (file.exists()) file.inputStream().use { load(it, pass) }
        else {
            load(null, pass)
            val keys = SelfSignedCert.keyPair()
            val cert = CertificateFactory.getInstance("X.509").generateCertificate(SelfSignedCert.der(keys).inputStream())
            setKeyEntry("central", keys.private, pass, arrayOf(cert))
            dir.mkdirs()
            file.outputStream().use { store(it, pass) }
        }
    }

    val certificate get() = store.getCertificate("central") as X509Certificate
    val fingerprint get() = PosLink.fingerprintOf(certificate.encoded)

    /** Clave de conexión (k=): sin ella el servidor no contesta nada. */
    val key: String = keyFile.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.length == 32 }
        ?: ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }.also { keyFile.writeText(it) }

    fun sslContext(): SSLContext = SSLContext.getInstance("TLS").apply {
        init(KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(store, pass) }.keyManagers, null, null)
    }
}
