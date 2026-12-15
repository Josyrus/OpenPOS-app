package com.example.escanerpos

import com.example.escanerpos.data.remote.PosConfig
import com.example.escanerpos.data.remote.PosLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PosLinkTest {
    private val fp = "d63809cd31b110994fd0aa68a9823716a7dd15b058fc08efbc297c6bd6772305"
    private val pos = PosConfig("192.168.1.50", "8765", "abc12", fp)

    @Test fun armaLaUrl() = assertEquals(
        "https://192.168.1.50:8765/scan?k=abc12&code=7501000000011",
        PosLink.scanUrl(pos, "7501000000011"))

    @Test fun ignoraEspacios() = assertEquals(
        "https://10.0.0.7:8765/scan?k=x9&code=ABC-1",
        PosLink.scanUrl(PosConfig(" 10.0.0.7 ", " 8765", "x9 "), "ABC-1"))

    @Test fun codificaCodigoYClave() = assertEquals(
        "https://10.0.0.7:8765/scan?k=a%26b&code=a%26k%3Dotra",
        PosLink.scanUrl(PosConfig("10.0.0.7", "8765", "a&b"), "a&k=otra"))

    @Test fun rechazaDatosIncompletosOInvalidos() {
        assertNull(PosLink.scanUrl(pos.copy(key = ""), "1"))
        assertNull(PosLink.scanUrl(pos.copy(ip = ""), "1"))
        assertNull(PosLink.scanUrl(pos.copy(ip = "https://192.168.1.50"), "1"))
        assertNull(PosLink.scanUrl(pos.copy(port = "abc"), "1"))
        assertNull(PosLink.scanUrl(pos.copy(port = "70000"), "1"))
    }

    @Test fun otrasRutasConEspacios() = assertEquals(
        "https://192.168.1.50:8765/return?k=abc12&code=750&qty=2.0&reason=caja%20rota%20%C3%B1",
        PosLink.url(pos, "/return", mapOf("code" to "750", "qty" to "2.0", "reason" to "caja rota ñ")))

    @Test fun leeElQrDelPos() {
        val qr = "openpos://escaner?ip=192.168.1.50&port=8765&k=a1b2%2Bc&fp=" + fp.uppercase()
        assertEquals(PosConfig("192.168.1.50", "8765", "a1b2+c", fp), PosLink.fromQr(qr))
    }

    @Test fun rechazaQrAjenoOIncompleto() {
        assertNull(PosLink.fromQr("https://example.com/?ip=1.2.3.4&port=1&k=x&fp=$fp"))
        assertNull(PosLink.fromQr("openpos://escaner?ip=192.168.1.50&port=8765&k=abc"))      // sin huella
        assertNull(PosLink.fromQr("openpos://escaner?ip=192.168.1.50&port=8765&k=abc&fp=123")) // huella corta
        assertNull(PosLink.fromQr("no es un qr de openpos"))
    }

    @Test fun huellaComoLaCalculaElPos() {
        // SHA-256 de "abc", el mismo valor que da QCryptographicHash.
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", PosLink.fingerprintOf("abc".toByteArray()))
        assertEquals(fp, PosLink.normalizeFingerprint(fp.uppercase().chunked(2).joinToString(":")))
    }
}
