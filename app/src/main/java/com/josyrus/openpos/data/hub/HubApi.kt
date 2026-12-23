package com.josyrus.openpos.data.hub

import com.josyrus.openpos.domain.LoginLock
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.TableRequest
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Las rutas de restaurante de PhoneApi.cpp, servidas por el teléfono central con su propia base: mismas rutas, mismo
 * JSON y mismas claves de aviso, así la app del mesero y la de cocina funcionan igual que con la PC.
 * Todas llevan k=<clave del QR>; todas salvo /login llevan t=<token>.
 */
class HubApi(private val store: HubStore, private val key: String, now: () -> Long = System::currentTimeMillis) {
    private val sessions = ConcurrentHashMap<String, Pair<Long, String>>() // token → usuario y su contraseña cifrada de entonces; solo en memoria, como en el POS
    private val lock = LoginLock(now)

    // Sin candado general: imprimir una comanda no debe frenar a los demás teléfonos. La base cuida cada escritura.
    fun handle(method: String, path: String, query: Map<String, String>, body: String): HubReply {
        if (!MessageDigest.isEqual(query["k"].orEmpty().toByteArray(), key.toByteArray()))
            return message(403, "WRONG_PAIRING_KEY", "Código de conexión incorrecto")
        if (path == "/login") return if (method == "POST") login(body) else message(405, "POST_REQUIRED", "Usa POST para cambiar datos")
        if (path == "/logout") { sessions.remove(query["t"]); return message(200, "LOGGED_OUT", "Sesión cerrada") }
        val me = sessions[query["t"]]?.let { (id, hash) -> store.activeUser(id)?.takeIf { store.passwordHash(id) == hash } } // al cambiar la contraseña, a entrar otra vez
            ?: return message(401, "LOGIN_REQUIRED", "Inicia sesión en la app con tu usuario del POS")
        if (!store.restaurant) return message(404, "NOT_RESTAURANT", "La tienda no está en modo restaurante")
        return tables(method, path, query, body, me)
    }

    @Synchronized private fun login(body: String): HubReply {
        if (lock.locked) return message(429, "TOO_MANY_ATTEMPTS", "Demasiados intentos fallidos. Espera 30 segundos.")
        val form = HubServer.query(body)
        val user = store.login(form["user"].orEmpty().trim(), form["pass"].orEmpty())
        lock.record(user != null)
        if (user == null) return message(401, "WRONG_LOGIN", "Usuario o contraseña incorrectos, o usuario deshabilitado")
        if (user.role.isCook && !store.restaurant)
            return message(403, "COOK_ROLE_UNSUPPORTED", "El cocinero solo usa la app cuando la tienda es restaurante")
        val token = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        sessions[token] = user.id to store.passwordHash(user.id)
        return json(JSONObject().put("token", token).put("user", user.fullName))
    }

    private fun tableJson(t: LocalTable, me: LocalUser) = JSONObject().put("id", t.id).put("name", t.name).put("seats", t.seats)
        .put("status", t.status).put("waiter", t.waiter).put("guests", t.guests).put("total", t.totalCents / 100.0).put("pendingTotal", t.pendingCents / 100.0)
        .put("mine", t.sessionId != 0L && t.waiterId == me.id).put("joinedTo", if (t.joinedToId > 0) t.joinedToId else -1).put("joinedToName", t.joinedToName).put("requests", t.requests)
        .put("waiting", t.waiting).put("requestsVersion", t.requestsVersion).put("kitchenPending", t.kitchenPending)

    private fun tables(method: String, path: String, query: Map<String, String>, body: String, me: LocalUser): HubReply {
        val cook = me.role.isCook
        when (path) {
            "/session" -> return json(JSONObject().put("user", me.fullName).put("canManageProducts", freely(me, Perm.PRODUCTS))
                .put("restaurant", true).put("cook", cook))
            "/mesas" -> return json(JSONArray(store.tables().map { tableJson(it, me) }))
            "/menu" -> return json(JSONArray(store.menu().map {
                JSONObject().put("code", it.barcode).put("title", it.title).put("price", it.priceCents / 100.0).put("category", it.category)
                    .put("description", it.description).put("thumb", store.thumb(it.id))
            }))
        }
        // Una mesa juntada a otra se atiende con la cuenta de esa otra.
        val table = store.tables().let { all -> all.firstOrNull { it.id == query["id"]?.toLongOrNull() }
            ?.let { t -> if (t.joinedToId > 0) all.firstOrNull { it.id == t.joinedToId } else t } }
            ?: return message(404, "TABLE_NOT_FOUND", "No existe esa mesa")

        if (path.startsWith("/cocina")) { // pantalla del cocinero; un gerente o admin también puede marcar
            if (!me.role.has(Perm.KITCHEN) && !freely(me, Perm.TABLES_ADMIN)) return message(403, "KITCHEN_ONLY", "Solo cocina marca platillos listos")
            if (table.sessionId == 0L) return message(409, "TABLE_FREE", "%1 está libre: ábrela primero con sus comensales", table.name)
            if (path == "/cocina") return json(tableJson(table, me).put("items", JSONArray(store.kitchenItems(table.sessionId).map {
                JSONObject().put("id", it.id).put("title", it.title).put("qty", it.qty).put("note", it.note).put("done", it.done)
            })))
            if (path != "/cocina/listo") return message(404, "UNKNOWN_ROUTE", "Ruta desconocida")
            if (method != "POST") return message(405, "POST_REQUIRED", "Usa POST para cambiar datos")
            if (!store.markDone(table.sessionId, query["item"]?.toLongOrNull() ?: 0))
                return message(409, "ITEM_ALREADY_DONE", "Ese platillo ya estaba listo o ya no está en la mesa")
            return message(200, "ITEM_DONE", "Platillo listo en %1", table.name)
        }
        if (cook) return message(403, "COOK_KITCHEN_ONLY", "El cocinero solo ve los pedidos y marca platillos listos")
        if (path == "/mesa") return json(tableJson(table, me).put("requests", JSONArray(store.requests(table.sessionId).map(::requestJson))).put("items", JSONArray(store.items(table.sessionId).map {
            JSONObject().put("title", it.title).put("qty", it.qty).put("price", it.priceCents / 100.0).put("note", it.note)
        })))
        if (method != "POST") return message(405, "POST_REQUIRED", "Usa POST para cambiar datos")

        if (path == "/mesa/abrir") {
            val guests = query["guests"]?.toIntOrNull()
            if (guests == null || guests < 1 || guests > table.seats) return message(400, "GUESTS_RANGE", "Comensales: de 1 a %1", table.seats.toString())
            if (table.sessionId != 0L || !store.open(table.id, me, guests))
                return message(409, "TABLE_TAKEN", "%1 ya está ocupada (la atiende %2)", table.name, table.waiter)
            return message(200, "TABLE_ASSIGNED", "%1 queda a tu cargo", table.name)
        }
        if (table.sessionId == 0L) return message(409, "TABLE_FREE", "%1 está libre: ábrela primero con sus comensales", table.name)
        if (table.waiterId != me.id && !freely(me, Perm.TABLES_ADMIN)) return message(403, "TABLE_OTHER_WAITER", "%1 la atiende %2", table.name, table.waiter)

        when (path) {
            "/mesa/pedido" -> {
                val lines = OrderParser.parse(body, store::product).getOrElse { return OrderParser.problem(it) }
                if (!store.addItems(table.sessionId, lines)) return message(500, "ORDER_SAVE_FAILED", "No se pudo guardar el pedido")
                return if (store.printKitchen(table, lines) == false) message(200, "ORDER_NOT_PRINTED", "Pedido de %1 guardado, pero NO se imprimió: avisa a cocina", table.name)
                       else message(200, "ORDER_SENT", "Pedido de %1 enviado a cocina", table.name)
            }
            "/mesa/atender" -> return attend(table, query)
            "/mesa/quitar", "/mesa/nota" -> return changePreorder(table, path, query)
            "/mesa/cuenta" -> return if (store.requestBill(table.sessionId)) message(200, "BILL_REQUESTED", "%1 pidió la cuenta", table.name)
                                     else message(409, "BILL_ALREADY_REQUESTED", "La cuenta ya se había pedido")
        }
        return message(404, "UNKNOWN_ROUTE", "Ruta desconocida")
    }

    /** En el teléfono no hay quién autorice: un permiso con candado cuenta como no tenerlo (se hace en la caja). */
    private fun freely(u: LocalUser, perm: Long) = u.role.has(perm) && !u.role.needsAuthorization(perm)

    private fun requestJson(r: TableRequest) = JSONObject().put("id", r.id).put("kind", r.kind).put("note", r.note).put("lines", JSONArray(r.lines.map {
        JSONObject().put("title", it.title).put("qty", it.qty).put("price", it.priceCents / 100.0).put("note", it.note).put("code", store.code(it.productId))
    }))

    /** Lo que pidió el cliente desde el menú web. ok=1: la preorden se confirmó con él y va a cocina; ok=0: se descarta. */
    private fun attend(table: LocalTable, query: Map<String, String>): HubReply {
        val r = store.requests(table.sessionId).firstOrNull { it.id == query["req"]?.toLongOrNull() }
            ?: return message(404, "REQUEST_ALREADY_HANDLED", "Ya la había atendido alguien")
        val ok = query["ok"] == "1"
        if (r.kind == "cliente") { // se identificó sin mesero: queda en la cuenta solo si el mesero lo confirma con él
            val c = JSONObject(r.raw)
            if (ok && !store.setCustomer(table.sessionId, c.optLong("id"), c.optString("diner")))
                return message(500, "CUSTOMER_CONFIRM_FAILED", "No se pudo registrar al cliente; vuelve a intentar")
            store.resolveRequest(table.sessionId, r.id)
            return if (ok) message(200, "CUSTOMER_CONFIRMED", "Cliente registrado en la cuenta de %1", table.name) else message(200, "REQUEST_HANDLED", "Atendido")
        }
        if (r.kind != "preorden" || !ok) { store.resolveRequest(table.sessionId, r.id); return message(200, "REQUEST_HANDLED", "Atendido") }
        val lines = store.confirmPreorder(table.sessionId, r.id) ?: return message(404, "REQUEST_ALREADY_HANDLED", "Ya la había atendido alguien")
        if (lines.isEmpty()) return message(409, "PREORDER_UNAVAILABLE", "Los productos de esa preorden ya no están disponibles: descártala")
        return if (store.printKitchen(table, lines) == false) message(200, "PREORDER_NOT_PRINTED", "Preorden de %1 guardada, pero NO se imprimió: avisa a cocina", table.name)
               else message(200, "PREORDER_SENT", "Preorden de %1 enviada a cocina", table.name)
    }

    /** Un platillo de una preorden: quitarlo o cambiar su nota; "de" = renglones que veía el mesero. */
    @Synchronized private fun changePreorder(table: LocalTable, path: String, query: Map<String, String>): HubReply {
        val gone = message(404, "PREORDER_GONE", "Esa preorden ya se atendió")
        val r = store.requests(table.sessionId).firstOrNull { it.id == query["req"]?.toLongOrNull() && it.kind == "preorden" } ?: return gone
        val lines = OrderParser.objects(r.raw)
        val line = query["linea"]?.toIntOrNull() ?: 0
        if (query["de"]?.toIntOrNull() != lines.size || line !in lines.indices) // no tocar el equivocado
            return message(409, "PREORDER_CHANGED", "La preorden cambió: revísala y vuelve a intentar")
        if (path == "/mesa/nota") {
            val note = OrderParser.simplified(query["nota"].orEmpty())
            if (note.length > 100) return message(400, "NOTE_TOO_LONG", "La nota es muy larga (máximo 100 letras)")
            lines[line].put("note", note)
            if (!store.setPreorder(table.sessionId, r.id, JSONArray(lines).toString())) return gone
            return if (note.isEmpty()) message(200, "NOTE_REMOVED", "Nota quitada") else message(200, "NOTE_SAVED", "Nota guardada")
        }
        val left = lines.filterIndexed { i, _ -> i != line }
        if (!store.setPreorder(table.sessionId, r.id, JSONArray(left).toString())) return gone
        return if (left.isEmpty()) message(200, "PREORDER_DISCARDED", "Era el último platillo: preorden descartada")
               else message(200, "PREORDER_ITEM_REMOVED", "Platillo quitado de la preorden")
    }

    private fun json(o: Any) = HubReply(200, o.toString(), json = true)

    companion object {
        /** Aviso con clave para que la app lo traduzca, como ScannerServer::message. */
        fun message(status: Int, key: String, spanish: String, vararg args: String): HubReply {
            val text = Regex("%(\\d)").replace(spanish) { m -> args.getOrNull(m.groupValues[1].toInt() - 1) ?: m.value } // un solo recorrido
            val header = "key=$key" + args.joinToString("") { "&arg=" + URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            return HubReply(status, text, msg = header)
        }
    }
}
