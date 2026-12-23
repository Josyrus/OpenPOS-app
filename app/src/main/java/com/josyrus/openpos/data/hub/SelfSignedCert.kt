package com.josyrus.openpos.data.hub

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Certificado X.509 autofirmado (EC P-256) para el servidor del teléfono central. Android no trae API pública para
 * crearlo, así que se arma el DER a mano: los otros teléfonos no confían en el nombre sino en la huella (ver PosLink).
 */
object SelfSignedCert {
    fun keyPair(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), SecureRandom()) }.generateKeyPair()

    /** DER del certificado de [keys], válido desde ayer hasta 2049 (último año de UTCTime). */
    fun der(keys: KeyPair, name: String = "OpenPOS"): ByteArray {
        val ecdsaSha256 = seq(oid(byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x04, 0x03, 0x02))) // 1.2.840.10045.4.3.2
        val cn = seq(set(seq(oid(byteArrayOf(0x55, 0x04, 0x03)), tlv(0x0C, name.toByteArray()))))           // CN=name
        val utc = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val validity = seq(tlv(0x17, utc.format(Date(System.currentTimeMillis() - 86_400_000)).toByteArray()), tlv(0x17, "491231235959Z".toByteArray()))
        val serial = tlv(0x02, BigInteger(63, SecureRandom()).add(BigInteger.ONE).toByteArray())
        val version3 = tlv(0xA0, tlv(0x02, byteArrayOf(2)))
        val tbs = seq(version3, serial, ecdsaSha256, cn, validity, cn, keys.public.encoded) // public.encoded ya es SubjectPublicKeyInfo
        val sig = Signature.getInstance("SHA256withECDSA").apply { initSign(keys.private); update(tbs) }.sign()
        return seq(tbs, ecdsaSha256, tlv(0x03, byteArrayOf(0) + sig))
    }

    private fun tlv(tag: Int, value: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val n = value.size
        when {
            n < 0x80 -> out.write(n)
            n < 0x100 -> { out.write(0x81); out.write(n) }
            else -> { out.write(0x82); out.write(n shr 8); out.write(n and 0xFF) }
        }
        out.write(value)
        return out.toByteArray()
    }
    private fun seq(vararg parts: ByteArray) = tlv(0x30, parts.fold(ByteArray(0)) { a, b -> a + b })
    private fun set(vararg parts: ByteArray) = tlv(0x31, parts.fold(ByteArray(0)) { a, b -> a + b })
    private fun oid(encoded: ByteArray) = tlv(0x06, encoded)
}
