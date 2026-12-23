package com.josyrus.openpos.data.remote

import com.josyrus.openpos.domain.waiter.DraftLine
import java.net.URLEncoder

/** Las rutas del POS de escritorio, con la sesión del teléfono ([token]; vacío antes de iniciar sesión). */
class PosApi(private val client: PosHttpClient, val config: PosConfig, private val token: String = "") {
    private val form = "application/x-www-form-urlencoded"
    private val json = "application/json"
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun call(path: String, params: Map<String, String> = emptyMap(), method: String = "GET",
                             body: ByteArray? = null, contentType: String = "image/jpeg"): PosReply {
        val session = if (token.isEmpty()) emptyMap() else mapOf("t" to token)
        return client.call(config, PosLink.url(config, path, session + params), method, body, contentType)
    }

    // --- Sesión
    /** En el cuerpo y no en la URL, para que la contraseña no quede en registros. */
    suspend fun login(user: String, pass: String) = call("/login", method = "POST",
        body = "user=${enc(user.trim())}&pass=${enc(pass)}".toByteArray(), contentType = form)
    suspend fun logout() = call("/logout", method = "POST")
    suspend fun session() = call("/session")

    // --- Escáner (comercio)
    suspend fun ticket() = call("/ticket")
    suspend fun search(query: String) = call("/search", mapOf("q" to query))
    suspend fun scan(code: String) = call("/scan", mapOf("code" to code))
    suspend fun product(code: String) = call("/product", mapOf("code" to code))
    suspend fun photo(code: String, jpeg: ByteArray) = call("/photo", mapOf("code" to code), "POST", jpeg)
    suspend fun edit(code: String, title: String, price: Double, category: String, active: Boolean) =
        call("/edit", mapOf("code" to code), "POST",
            "title=${enc(title.trim())}&price=$price&category=${enc(category.trim())}&active=${if (active) 1 else 0}".toByteArray(), form)
    suspend fun addStock(code: String, qty: String) = call("/stock", mapOf("code" to code, "qty" to qty), "POST")
    suspend fun refund(code: String, qty: String, reason: String, sale: String) =
        call("/return", mapOf("code" to code, "qty" to qty, "reason" to reason, "sale" to sale), "POST")

    // --- Mesero (restaurante)
    suspend fun menu() = call("/menu", contentType = json)
    suspend fun tables() = call("/mesas", contentType = json)
    suspend fun table(id: Int) = call("/mesa", mapOf("id" to id.toString()), contentType = json)
    suspend fun openTable(id: Int, guests: String) = call("/mesa/abrir", mapOf("id" to id.toString(), "guests" to guests), "POST", contentType = json)
    suspend fun sendOrder(id: Int, lines: List<DraftLine>) =
        call("/mesa/pedido", mapOf("id" to id.toString()), "POST", PosJson.order(lines).toByteArray(), json)
    suspend fun requestBill(id: Int) = call("/mesa/cuenta", mapOf("id" to id.toString()), "POST", contentType = json)
    suspend fun attend(id: Int, request: Int, ok: Boolean) =
        call("/mesa/atender", mapOf("id" to id.toString(), "req" to request.toString(), "ok" to if (ok) "1" else "0"), "POST", contentType = json)
    /** [of]: cuántos renglones se veían; si la preorden cambió, el POS no quita el equivocado. */
    suspend fun removeRequestLine(id: Int, request: Int, line: Int, of: Int) = call("/mesa/quitar",
        mapOf("id" to id.toString(), "req" to request.toString(), "linea" to line.toString(), "de" to of.toString()), "POST", contentType = json)
    // --- Cocinero (restaurante)
    suspend fun kitchen(id: Int) = call("/cocina", mapOf("id" to id.toString()), contentType = json)
    suspend fun markDone(id: Int, item: Int) = call("/cocina/listo", mapOf("id" to id.toString(), "item" to item.toString()), "POST", contentType = json)

    suspend fun setRequestNote(id: Int, request: Int, line: Int, of: Int, note: String) = call("/mesa/nota",
        mapOf("id" to id.toString(), "req" to request.toString(), "linea" to line.toString(), "de" to of.toString(), "nota" to note), "POST",
        contentType = json)
}
