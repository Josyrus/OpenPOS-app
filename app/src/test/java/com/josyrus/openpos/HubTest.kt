package com.josyrus.openpos

import com.josyrus.openpos.data.hub.HubApi
import com.josyrus.openpos.data.hub.HubIdentity
import com.josyrus.openpos.data.hub.HubServer
import com.josyrus.openpos.data.hub.HubStore
import com.josyrus.openpos.data.remote.PosLink
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Role
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.waiter.KitchenItem
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.URL
import java.nio.file.Files
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

/** Teléfono central: TLS con huella fijada y los permisos de las rutas (los mismos que PhoneApi.cpp). */
class HubTest {
    @Test fun certificadoFijadoYEstable() {
        val dir = Files.createTempDirectory("central").toFile()
        val id = HubIdentity(dir)
        val again = HubIdentity(dir)
        assertEquals(id.fingerprint, again.fingerprint) // los teléfonos ya guardaron la huella: no debe cambiar
        assertEquals(id.key, again.key)
        assertTrue(PosLink.isFingerprint(id.fingerprint))

        val port = ServerSocket(0).use { it.localPort }
        val server = HubServer(id.sslContext(), port) { _, path, q, _ -> HubApi.message(200, "ECHO", "Hola %1", path + q["k"]) }
        server.start()
        try {
            fun get(fp: String) = (URL("https://127.0.0.1:$port/x?k=a%20b").openConnection() as HttpsURLConnection).apply {
                sslSocketFactory = PosLink.pinnedSocketFactory(fp)
                hostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }
            }
            val ok = get(id.fingerprint)
            assertEquals(200, ok.responseCode)
            assertEquals("key=ECHO&arg=%2Fxa%20b", ok.getHeaderField("X-Msg"))
            assertEquals("Hola /xa b", ok.inputStream.readBytes().toString(Charsets.UTF_8))
            val other = get("0".repeat(64))
            assertTrue(runCatching { other.responseCode }.exceptionOrNull() is SSLException) // otro equipo: se rechaza
        } finally { server.stop() }
    }

    @Test fun siCambiaDeIpLoBuscaYReintenta() = kotlinx.coroutines.runBlocking {
        val id = HubIdentity(Files.createTempDirectory("central").toFile())
        val port = ServerSocket(0).use { it.localPort }
        val closed = ServerSocket(0).use { it.localPort } // "la IP de antes": ya no contesta nadie
        val server = HubServer(id.sslContext(), port) { _, _, _, _ -> HubApi.message(200, "ECHO", "hola") }
        server.start()
        try {
            var searches = 0
            val old = com.josyrus.openpos.data.remote.PosConfig("127.0.0.1", closed.toString(), "k1", id.fingerprint)
            val client = com.josyrus.openpos.data.remote.PosHttpClient(TestStrings, {}) { c -> searches++; c.copy(port = port.toString()) }
            val url = PosLink.url(old, "/x", emptyMap())
            assertEquals(200, client.call(old, url).status)
            assertEquals(200, client.call(old, url).status) // ya sabe dónde está: no vuelve a buscar
            assertEquals(1, searches)
        } finally { server.stop() }
    }

    /** Cabeceras sin fin llenarían la memoria: se corta la conexión y el servidor sigue atendiendo. */
    @Test fun cortaCabecerasSinFin() {
        val port = java.net.ServerSocket(0).use { it.localPort }
        val server = HubServer(null, port) { _, _, _, _ -> com.josyrus.openpos.data.hub.HubReply(200, "hola") }
        server.start()
        fun ask(headers: Int) = java.net.Socket("127.0.0.1", port).use { s ->
            runCatching {
                s.getOutputStream().write(("GET / HTTP/1.1\r\n" + "a: b\r\n".repeat(headers) + "\r\n").toByteArray())
                s.getInputStream().bufferedReader().readText()
            }.getOrDefault("")
        }
        try {
            assertEquals("", ask(200))
            assertTrue(ask(5).endsWith("hola"))
        } finally { server.stop() }
    }

    private class FakeStore : HubStore {
        val users = listOf(LocalUser(1, "ana", "Ana", Role(2, "Mesero", Perm.TABLES), true), LocalUser(2, "beto", "Beto", Role(2, "Mesero", Perm.TABLES), true),
            LocalUser(3, "coco", "Coco", Role(3, "Cocinero", Perm.KITCHEN), true), LocalUser(4, "gaby", "Gaby", Role.of(1, "Gerente", "ventas,mesas,productos,usuarios"), true))
        val products = listOf(LocalProduct(10, "TACO", "Taco", priceCents = 2500), LocalProduct(11, "QUESO", "Queso", byWeight = true))
        val added = mutableListOf<TableLine>()
        val done = mutableSetOf<Long>()
        override var restaurant = true
        override fun login(username: String, password: String) = users.firstOrNull { it.username == username && password == "x" }
        override fun activeUser(id: Long) = users.firstOrNull { it.id == id }
        var password = "x"
        override fun passwordHash(id: Long) = password
        override fun tables() = listOf(LocalTable(1, "Mesa 1", 4, sessionId = 7, status = "ocupada", waiter = "Ana", waiterId = 1, guests = 2),
            LocalTable(2, "Mesa 2", 4))
        override fun menu() = products.filter { !it.byWeight }
        override fun thumb(productId: Long) = ""
        override fun product(code: String) = products.firstOrNull { it.barcode == code }
        override fun open(tableId: Long, waiter: LocalUser, guests: Int) = true
        override fun items(sessionId: Long) = added.toList()
        override fun kitchenItems(sessionId: Long) = listOf(KitchenItem(5, "Taco", 2, "", 5L in done))
        override fun addItems(sessionId: Long, lines: List<TableLine>) = added.addAll(lines)
        override fun requestBill(sessionId: Long) = true
        override fun markDone(sessionId: Long, itemId: Long) = itemId == 5L && done.add(5)
        override fun code(productId: Long) = products.first { it.id == productId }.barcode
        val asked = mutableListOf(com.josyrus.openpos.domain.model.TableRequest(20, "extras", "servilletas", emptyList(), ""))
        override fun requests(sessionId: Long) = if (sessionId == 7L) asked.toList() else emptyList()
        override fun confirmPreorder(sessionId: Long, requestId: Long): List<TableLine>? = null
        override fun resolveRequest(sessionId: Long, requestId: Long) = asked.removeIf { it.id == requestId }
        override fun setPreorder(sessionId: Long, requestId: Long, json: String) = false
        override fun setCustomer(sessionId: Long, customerId: Long, diner: String) = true
        override fun printKitchen(table: LocalTable, lines: List<TableLine>): Boolean? = null
    }

    private val store = FakeStore()
    private val api = HubApi(store, "k1")
    private fun login(user: String) = JSONObject(api.handle("POST", "/login", mapOf("k" to "k1"), "user=$user&pass=x").body).getString("token")
    private fun call(token: String, method: String, path: String, vararg q: Pair<String, String>, body: String = "") =
        api.handle(method, path, mapOf("k" to "k1", "t" to token) + q, body)
    private fun key(r: com.josyrus.openpos.data.hub.HubReply) = r.msg?.substringAfter("key=")?.substringBefore('&')

    @Test fun permisosComoEnLaPc() {
        assertEquals("WRONG_PAIRING_KEY", key(api.handle("GET", "/mesas", mapOf("k" to "otra"), "")))
        assertEquals("LOGIN_REQUIRED", key(api.handle("GET", "/mesas", mapOf("k" to "k1", "t" to "nada"), "")))
        val ana = login("ana"); val beto = login("beto"); val coco = login("coco"); val gaby = login("gaby")

        assertTrue(JSONObject(call(coco, "GET", "/session").body).getBoolean("cook"))
        assertEquals("COOK_KITCHEN_ONLY", key(call(coco, "POST", "/mesa/pedido", "id" to "1", body = """[{"code":"TACO","qty":1}]""")))
        assertEquals("KITCHEN_ONLY", key(call(ana, "POST", "/cocina/listo", "id" to "1", "item" to "5")))
        assertEquals("TABLE_OTHER_WAITER", key(call(beto, "POST", "/mesa/pedido", "id" to "1", body = """[{"code":"TACO","qty":1}]""")))
        assertEquals("TABLE_TAKEN", key(call(beto, "POST", "/mesa/abrir", "id" to "1", "guests" to "2")))
        assertEquals("TABLE_ASSIGNED", key(call(beto, "POST", "/mesa/abrir", "id" to "2", "guests" to "2")))
        assertEquals("GUESTS_RANGE", key(call(beto, "POST", "/mesa/abrir", "id" to "2", "guests" to "9")))
        assertEquals("ORDER_SENT", key(call(gaby, "POST", "/mesa/pedido", "id" to "1", body = """[{"code":"TACO","qty":1}]"""))) // gerente sí

        assertEquals("ITEM_DONE", key(call(coco, "POST", "/cocina/listo", "id" to "1", "item" to "5")))
        assertEquals("ITEM_ALREADY_DONE", key(call(coco, "POST", "/cocina/listo", "id" to "1", "item" to "5")))
        assertTrue(JSONObject(call(coco, "GET", "/cocina", "id" to "1").body).getJSONArray("items").getJSONObject(0).getBoolean("done"))
        assertEquals("TABLE_FREE", key(call(coco, "GET", "/cocina", "id" to "2")))
        assertFalse(JSONObject(call(ana, "GET", "/session").body).getBoolean("cook"))
        assertTrue(call(ana, "GET", "/mesas").body.contains("\"mine\":true"))
    }

    @Test fun pedidoValidadoComoEnLaPc() {
        val ana = login("ana")
        fun order(body: String) = key(call(ana, "POST", "/mesa/pedido", "id" to "1", body = body))
        assertEquals("ORDER_SIZE", order("no es json"))
        assertEquals("ORDER_SIZE", order("[]"))
        assertEquals("INVALID_PRODUCT_CODE", order("""[{"code":"a b","qty":1}]"""))
        assertEquals("PRODUCT_UNAVAILABLE", order("""[{"code":"NADA","qty":1}]"""))
        assertEquals("SOLD_BY_WEIGHT", order("""[{"code":"QUESO","qty":1}]"""))
        assertEquals("INVALID_QUANTITY_FOR", order("""[{"code":"TACO","qty":100}]"""))
        assertEquals("NOTE_TOO_LONG", order("""[{"code":"TACO","qty":1,"note":"${"x".repeat(101)}"}]"""))
        assertTrue(store.added.isEmpty()) // nada a medias
        assertEquals("ORDER_SENT", order("""[{"code":"TACO","qty":2,"note":"  sin   cebolla "}]"""))
        assertEquals(TableLine(0, 10, "Taco", 2, 2500, "sin cebolla"), store.added.single())
    }

    @Test fun cambiarLaContrasenaCierraLaSesion() {
        val ana = login("ana")
        assertEquals(200, call(ana, "GET", "/mesas").status)
        store.password = "nueva"
        assertEquals("LOGIN_REQUIRED", key(call(ana, "GET", "/mesas")))
    }

    @Test fun bloqueoTrasCincoIntentos() {
        repeat(5) { assertEquals("WRONG_LOGIN", key(api.handle("POST", "/login", mapOf("k" to "k1"), "user=ana&pass=mal"))) }
        assertEquals("TOO_MANY_ATTEMPTS", key(api.handle("POST", "/login", mapOf("k" to "k1"), "user=ana&pass=x")))
    }
}
