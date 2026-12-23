package com.josyrus.openpos.domain

import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Contraseñas con PBKDF2 y sal propia; nunca se guarda la contraseña. */
object Passwords {
    private const val ITERATIONS = 120_000
    // Hex y no Base64: java.util.Base64 no existe en Android 7.
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun derive(alg: String, password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance(alg).generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, 256)).encoded

    fun hash(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        // SHA256 llegó en Android 8; en 7 queda SHA1, que en PBKDF2 sigue siendo seguro.
        val alg = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256"); "PBKDF2WithHmacSHA256" }
                  catch (e: NoSuchAlgorithmException) { "PBKDF2WithHmacSHA1" }
        return "$alg$$ITERATIONS$${hex(salt)}$${hex(derive(alg, password, salt, ITERATIONS))}"
    }

    fun verify(password: String, stored: String): Boolean {
        val p = stored.split('$')
        if (p.size != 4) return false
        val actual = runCatching { derive(p[0], password, unhex(p[2]), p[1].toInt()) }.getOrNull() ?: return false
        return MessageDigest.isEqual(actual, runCatching { unhex(p[3]) }.getOrDefault(ByteArray(0)))
    }
}

/** Tras 5 fallos seguidos, 30 s sin intentos. */
class LoginLock(private val now: () -> Long = System::currentTimeMillis) {
    private var failures = 0
    private var until = 0L
    @get:Synchronized val locked get() = now() < until
    @Synchronized fun record(ok: Boolean) {
        failures = if (ok) 0 else failures + 1
        if (failures >= 5) { failures = 0; until = now() + 30_000 }
    }
}
