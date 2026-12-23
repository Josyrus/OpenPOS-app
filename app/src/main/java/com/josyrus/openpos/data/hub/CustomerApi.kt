package com.josyrus.openpos.data.hub

import com.josyrus.openpos.domain.LoginLock
import com.josyrus.openpos.data.local.CustomerRepository
import com.josyrus.openpos.data.local.GameRepository
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.TableRepository
import com.josyrus.openpos.data.local.UserRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * El menú web de los clientes, como MenuServer.cpp y CustomerApi.cpp del POS: la misma página (assets/web) y las mismas rutas,
 * servidas por el teléfono central. Cada mesa entra con la clave de su QR. Sin modelos 3D: el visor no va en la app.
 */
class CustomerApi(private val settings: SettingsRepository, private val tables: TableRepository, private val products: ProductRepository,
                  private val customers: CustomerRepository, private val users: UserRepository, private val games: GameRepository,
                  private val now: () -> Long = System::currentTimeMillis, private val asset: (String) -> ByteArray?) {
    private val attempts = HashMap<Long, LoginLock>() // por mesa, al identificarse
    private fun text(status: Int, key: String, spanish: String, vararg args: String) = HubApi.message(status, key, spanish, *args)
    private fun json(o: Any) = HubReply(200, o.toString(), json = true)
    private fun image(b: ByteArray?) = when {
        b == null -> text(404, "NO_PHOTO", "Sin foto")
        else -> HubReply(200, "", bytes = b, type = if (b.size > 3 && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte()) "image/png" else "image/jpeg")
    }
    private fun simplified(s: String?) = OrderParser.simplified(s.orEmpty())
    /** Solo el primer nombre: la página la ve cualquiera en la mesa. */
    private fun firstName(id: Long) = if (id <= 0) "" else customers.find(id)?.firstName.orEmpty()

    fun handle(method: String, path: String, q: Map<String, String>, body: String): HubReply {
        FILES[path]?.let { (file, type) -> return asset("web/$file")?.let { HubReply(200, "", bytes = it, type = type) } ?: HubReply(500, "Falta la página del menú\n") }
        if (settings.get("restaurant") != "1") return text(404, "MENU_UNAVAILABLE", "El menú no está disponible")
        if (path == "/img") return image(products.byBarcode(q["code"].orEmpty())?.takeIf { it.active }?.let { products.image(it.id) })
        if (path == "/personaje-foto") return image(if (guess) games.photo(q["id"]?.toLongOrNull() ?: 0) else null)
        return table(method, path, q, body)
    }

    private val truth get() = settings.get("game_truth") == "1"
    private val guess get() = settings.get("game_guess") == "1"

    private fun titled(raw: List<JSONObject>) = JSONArray(raw.map { o ->
        val p = products.byBarcode(o.optString("code"))
        JSONObject().put("title", p?.title ?: "(ya no disponible)").put("gone", p == null).put("qty", o.optInt("qty"))
            .put("note", o.optString("note")).put("diner", o.optString("diner"))
    })

    @Synchronized // varios teléfonos de la misma mesa a la vez: leer y guardar el pedido en espera va junto
    private fun table(method: String, path: String, q: Map<String, String>, body: String): HubReply {
        val tableId = q["mesa"]?.toLongOrNull() ?: 0
        if (!tables.checkKey(tableId, q["k"].orEmpty())) return text(403, "INVALID_QR", "Este código QR no es válido. Pide ayuda a tu mesero.")
        val seat = tables.tables().firstOrNull { it.id == tableId }
        val t = tables.billTable(tableId) // juntada: la cuenta es la de la otra mesa
        if (seat == null || t == null) return text(404, "TABLE_NOT_FOUND", "No existe esa mesa")
        val open = t.sessionId != 0L
        // Ya cobrada: aún puede calificar el navegador que trae el código que recibió con la mesa abierta.
        val grace = if (open) null else tables.lastVisitToRate(seat.id)?.takeIf { it.rateKey.length >= 16 && it.rateKey == q["v"] }

        when (path) {
            "/api/menu" -> return json(JSONArray(products.search(onlyActive = true).filter { !it.byWeight }.map {
                JSONObject().put("code", it.barcode).put("title", it.title).put("price", it.priceCents / 100.0).put("category", it.category)
                    .put("description", it.description).put("img", it.hasImage).put("model", false)
            }))
            "/api/mesa" -> {
                val requests = if (open) tables.requests(t.sessionId) else emptyList()
                val waiting = if (open) emptyList() else OrderParser.objects(tables.waitingOrder(t.id))
                val preorders = JSONArray() // por confirmar: el cliente puede quitar renglones; id 0 = el pedido en espera
                if (waiting.isNotEmpty()) preorders.put(JSONObject().put("id", 0).put("lines", titled(waiting)))
                requests.filter { it.kind == "preorden" }.forEach { preorders.put(JSONObject().put("id", it.id).put("lines", titled(OrderParser.objects(it.raw)))) }
                val pendingCustomer = if (!open) t.customerId else requests.firstOrNull { it.kind == "cliente" }?.let { JSONObject(it.raw).optLong("id") } ?: 0
                return json(JSONObject().put("store", settings.storeName).put("table", seat.name).put("status", t.status).put("open", open)
                    .put("waiter", if (open) t.waiter else "").put("waiterPhoto", open && users.photo(t.waiterId) != null)
                    .put("items", JSONArray((if (open) tables.items(t.sessionId) else emptyList()).map {
                        JSONObject().put("title", it.title).put("qty", it.qty).put("price", it.priceCents / 100.0).put("note", it.note).put("diner", it.diner)
                    }))
                    .put("total", t.totalCents / 100.0).put("pendingTotal", t.pendingCents / 100.0).put("pending", JSONArray(requests.map { it.kind }))
                    .put("waitingItems", waiting.sumOf { it.optInt("qty") }).put("preorders", preorders)
                    .put("customer", if (open) firstName(t.customerId) else "").put("customerPending", firstName(pendingCustomer))
                    .put("rateWaiter", if (open) t.waiter else grace?.waiter.orEmpty()).put("visitKey", if (open) tables.rateKey(t.sessionId) else "")
                    .put("rated", if (open) tables.rated(t.sessionId) else grace != null && tables.rated(grace.sessionId))
                    .put("games", JSONObject().put("truth", truth).put("guess", guess))
                    .put("design", settings.get("menu_design", DESIGNS[0]).takeIf { it in DESIGNS } ?: DESIGNS[0]))
            }
            "/api/retos" -> { // una lista vacía = las de fábrica
                val all = if (truth) games.prompts() else emptyList()
                return json(JSONObject().put("verdad", JSONArray(all.filter { it.kind == "verdad" }.map { it.text })).put("reto", JSONArray(all.filter { it.kind == "reto" }.map { it.text })))
            }
            "/api/personajes" -> return json(JSONArray((if (guess) games.characters() else emptyList()).map { JSONObject().put("id", it.id).put("name", it.text) }))
            "/api/mesero-foto" -> return if (open) image(users.photo(t.waiterId)) else text(404, "NO_WAITER", "Sin mesero")
        }
        if (method != "POST") return text(405, "POST_REQUIRED", "Usa POST para cambiar datos")
        when (path) {
            "/api/cancelar" -> { // id 0 = pedido en espera; sin "linea" se cancela completo
                val id = q["id"]?.toLongOrNull() ?: 0
                val line = q["linea"]?.toIntOrNull()
                val handled = text(409, "ORDER_ALREADY_HANDLED", "Tu mesero ya atendió ese pedido")
                if (id == 0L && open) return text(409, "WAITER_ALREADY_ASSIGNED", "Ya tienes mesero: tu pedido le llegó")
                val lines = OrderParser.objects(if (id == 0L) tables.waitingOrder(t.id)
                    else tables.requests(t.sessionId).firstOrNull { it.id == id && it.kind == "preorden" }?.raw ?: return handled)
                if (lines.isEmpty()) return text(409, "ORDER_GONE", "Ese pedido ya no está")
                if (line != null && line !in lines.indices) return text(400, "DISH_GONE", "Ese platillo ya no está en el pedido")
                if (line != null && "de" in q && q["de"]?.toIntOrNull() != lines.size) // no quitar el equivocado
                    return text(409, "ORDER_CHANGED_ELSEWHERE", "Tu pedido cambió desde otro teléfono: revísalo y vuelve a intentar")
                val left = if (line == null) emptyList() else lines.filterIndexed { i, _ -> i != line }
                val raw = JSONArray(left).toString()
                if (!(if (id == 0L) tables.setWaitingOrder(t.id, raw) else tables.setPreorder(t.sessionId, id, raw))) return handled
                return if (left.isEmpty()) text(200, "ORDER_CANCELLED", "Pedido cancelado.") else text(200, "DISH_REMOVED", "Quitamos ese platillo.")
            }
            "/api/nombre" -> { // el teléfono cambió su nombre para la cuenta: lo anterior pasa al nuevo
                val from = simplified(q["de"]); val to = simplified(q["a"])
                if (from.length !in 1..20 || to.length !in 1..20) return text(400, "NAME_LENGTH", "El nombre debe tener de 1 a 20 letras")
                tables.renameDiner(t.id, t.sessionId, from, to)
                return text(200, "RENAMED", "Listo: lo que pediste ahora está a nombre de %1.", to)
            }
            "/api/preorden" -> {
                val lines = OrderParser.parse(body, products::byBarcode).getOrElse { return OrderParser.problem(it) }
                val clean = OrderParser.toJson(lines) { id -> products.find(id)?.barcode.orEmpty() } // se guarda lo validado, no lo que mandó el teléfono
                if (!open) return if (tables.addWaitingOrder(t.id, clean)) text(200, "ORDER_QUEUED", "Listo: tu pedido llegará a tu mesero en cuanto te lo asignen.")
                    else text(429, "ORDER_TOO_BIG", "Tu pedido ya es muy grande: espera a tu mesero para agregar más.")
                return if (tables.addRequest(t.sessionId, "preorden", clean)) text(200, "ORDER_RECEIVED", "Listo: tu mesero va a confirmar tu pedido contigo.")
                    else text(429, "TOO_MANY_ORDERS", "Ya enviaste varios pedidos: espera a que tu mesero los confirme.")
            }
            "/api/calificar" -> {
                if (!open && grace == null) return text(409, "RATING_CLOSED", "Ya pasó el tiempo para calificar esta visita.")
                val o = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
                val stars = o.optInt("stars"); val comment = o.optString("comment").trim()
                if (stars !in 1..5) return text(400, "STARS_RANGE", "Elige de 1 a 5 estrellas")
                if (comment.length >= 255) return text(400, "COMMENT_TOO_LONG", "El comentario debe tener menos de 255 letras")
                return if (tables.rate(grace?.sessionId ?: t.sessionId, grace?.waiterId ?: t.waiterId, stars, comment)) text(200, "THANKS_FOR_RATING", "¡Gracias por tu calificación!")
                    else text(409, "ALREADY_RATED", "Ya calificaste esta visita. ¡Gracias!")
            }
            "/api/cliente" -> { // número de cliente: al cobrar la mesa, su nombre y descuento van al ticket
                // Mismo mensaje si falla el número o el teléfono: no dice cuáles números existen.
                val lock = attempts.getOrPut(t.id) { LoginLock(now) }
                if (lock.locked) return text(429, "TOO_MANY_ATTEMPTS", "Demasiados intentos fallidos. Espera 30 segundos.")
                val c = customers.byNumber(q["numero"].orEmpty().take(20))?.takeIf { it.phoneEndsWith(q["tel"].orEmpty()) }
                lock.record(c != null)
                if (c == null) return text(404, "CUSTOMER_MISMATCH", "El número de cliente o los dígitos del teléfono no coinciden. Revísalos o pregunta a tu mesero.")
                val diner = simplified(q["diner"]).take(20)
                if (!open) {
                    tables.setWaitingCustomer(t.id, c.id, diner)
                    return text(200, "CUSTOMER_REGISTERED_PENDING", "¡Hola, %1! Haz tu pedido: tu mesero confirmará tu registro cuando lo tome.", c.firstName)
                }
                if (!tables.setCustomer(t.sessionId, c.id, diner)) return text(409, "CUSTOMER_REGISTER_FAILED", "No se pudo registrar: intenta de nuevo.")
                return text(200, "CUSTOMER_REGISTERED", "¡Hola, %1! Quedaste registrado en esta cuenta.", c.firstName)
            }
            "/api/servicio" -> {
                if (!open) return text(409, "WAIT_FOR_WAITER", "Espera a que te asignen mesero.")
                val kind = q["tipo"].orEmpty(); val note = simplified(q["nota"])
                if (kind == "cuenta") { tables.requestBill(t.sessionId); return text(200, "BILL_ON_ITS_WAY", "Tu mesero te lleva la cuenta.") }
                if (kind != "complementos" && kind != "platos") return text(400, "UNKNOWN_SERVICE", "Servicio desconocido")
                if (note.length > 100) return text(400, "NOTE_TOO_LONG", "La nota es muy larga (máximo 100 letras)")
                tables.addRequest(t.sessionId, kind, note) // repetido: el aviso ya está
                return text(200, "WAITER_NOTIFIED", "Avisamos a tu mesero.")
            }
        }
        return text(404, "UNKNOWN_ROUTE", "Ruta desconocida")
    }

    companion object {
        const val PORT = 8080
        /** Diseños del menú (app.css, body[data-design]); el primero es el predeterminado. */
        val DESIGNS = listOf("clasico", "elegante", "dibujado", "barra", "naranja")
        /** El navegador del cliente no carga nada de fuera ni ejecuta scripts que no sean nuestros. */
        const val HEADERS = "X-Content-Type-Options: nosniff\r\nContent-Security-Policy: default-src 'self'; img-src 'self' blob: data:; " +
            "style-src 'self' 'unsafe-inline'; script-src 'self'; frame-ancestors 'none'\r\nReferrer-Policy: no-referrer\r\nCache-Control: no-store\r\n"
        private const val JS = "text/javascript; charset=utf-8"
        private val FILES = mapOf("/" to ("index.html" to "text/html; charset=utf-8"), "/app.css" to ("app.css" to "text/css; charset=utf-8")) +
            listOf("app.js", "games.js", "i18n.js", "i18n/es.js", "i18n/en.js", "i18n/pt.js", "i18n/fr.js", "i18n/zh.js").associate { "/$it" to (it to JS) }
        fun tableUrl(ip: String, tableId: Long, key: String) = "http://$ip:$PORT/?mesa=$tableId&k=$key"
    }
}
