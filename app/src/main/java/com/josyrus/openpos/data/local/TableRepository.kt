package com.josyrus.openpos.data.local

import android.database.sqlite.SQLiteDatabase
import com.josyrus.openpos.data.hub.OrderParser
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.model.TableRequest
import com.josyrus.openpos.domain.waiter.KitchenItem
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mesas del restaurante del teléfono, como RestaurantRepository del POS. */
class TableRepository(private val db: PosDatabase, private val sales: SaleRepository, private val products: ProductRepository,
                      private val customers: CustomerRepository) {
    private fun ago(minutes: Int) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(System.currentTimeMillis() - minutes * 60_000L))
    /** Pedido en espera de hace más de 2 h: ese cliente ya se fue. */
    private fun fresh(since: String) = since.isNotEmpty() && since >= ago(120)
    private fun execute(w: SQLiteDatabase, sql: String, vararg args: Any): Int = w.compileStatement(sql).apply {
        args.forEachIndexed { i, a -> if (a is Long) bindLong(i + 1, a) else if (a is Int) bindLong(i + 1, a.toLong()) else bindString(i + 1, a.toString()) }
    }.executeUpdateDelete()

    private fun amount(payload: String) = OrderParser.objects(payload).sumOf { o ->
        products.byBarcode(o.optString("code"))?.takeIf { it.active }?.let { o.optInt("qty") * it.priceCents } ?: 0L
    }

    fun tables(): List<LocalTable> = db.query(
        """SELECT t.id, t.name, t.seats, s.id, s.status, u.full_name, s.guests,
                  (SELECT COALESCE(SUM(CAST(i.qty AS INTEGER) * i.price_cents), 0) FROM table_items i WHERE i.session_id = s.id AND i.sale_id IS NULL),
                  s.user_id, (SELECT COUNT(*) FROM table_items k WHERE k.session_id = s.id AND k.done_at IS NULL), rt.id, rt.name,
                  (SELECT COUNT(*) FROM table_requests q WHERE q.session_id = s.id AND q.resolved = '') + (COALESCE(s.pending_customer, '') <> ''),
                  (SELECT COALESCE(SUM(LENGTH(q.payload)), 0) FROM table_requests q WHERE q.session_id = s.id AND q.resolved = ''),
                  s.customer_id, s.customer_diner, t.waiting_order, t.waiting_since, t.waiting_customer
           FROM dining_tables t LEFT JOIN table_sessions s ON s.table_id = t.id AND s.closed IS NULL LEFT JOIN users u ON u.id = s.user_id
           LEFT JOIN table_sessions r ON r.id = s.merged_into LEFT JOIN dining_tables rt ON rt.id = r.table_id
           WHERE t.removed = 0 ORDER BY t.id""") {
        val base = LocalTable(it.getLong(0), it.getString(1), it.getInt(2))
        if (it.isNull(3)) {
            val waiting = it.getString(16).isNotEmpty() && fresh(it.getString(17))
            val c = runCatching { JSONObject(it.getString(18)) }.getOrNull()?.takeIf { o -> fresh(o.optString("at")) }
            base.copy(waiting = waiting, pendingCents = if (waiting) amount(it.getString(16)) else 0,
                customerId = c?.optLong("id") ?: 0, customerDiner = c?.optString("diner").orEmpty())
        } else base.copy(sessionId = it.getLong(3), status = it.getString(4), waiter = it.getString(5), guests = it.getInt(6), totalCents = it.getLong(7),
            waiterId = it.getLong(8), kitchenPending = it.getInt(9), joinedToId = it.getLong(10), joinedToName = it.getString(11).orEmpty(),
            requests = it.getInt(12), requestsVersion = it.getInt(12) * 100_000 + it.getInt(13), customerId = it.getLong(14), customerDiner = it.getString(15),
            pendingCents = if (it.getInt(12) == 0) 0 else db.query("SELECT payload FROM table_requests WHERE session_id = ? AND kind = 'preorden' AND resolved = ''",
                it.getLong(3)) { p -> amount(p.getString(0)) }.sum())
    }

    /** La mesa que lleva la cuenta: ella misma, o aquella a la que se juntó. */
    fun billTable(id: Long): LocalTable? = tables().let { all -> all.firstOrNull { it.id == id }?.let { t -> if (t.joinedToId > 0) all.firstOrNull { it.id == t.joinedToId } else t } }

    fun addTable(name: String, seats: Int) {
        db.writableDatabase.insertOrThrow("dining_tables", null, values("name" to name.trim(), "seats" to seats))
    }

    /** Solo libre; se marca quitada para no perder el historial de sus visitas. */
    fun removeTable(id: Long): Boolean = execute(db.writableDatabase,
        "UPDATE dining_tables SET removed = 1 WHERE id = ? AND NOT EXISTS (SELECT 1 FROM table_sessions WHERE table_id = ? AND closed IS NULL)", id, id) == 1

    /** La mesa libre queda a cargo de [user]. false si ya estaba abierta. Lo que el cliente pidió antes de tener mesero llega como preorden. */
    fun open(tableId: Long, user: LocalUser, guests: Int): Boolean = db.transaction { w ->
        val session = w.insert("table_sessions", null, values("table_id" to tableId, "user_id" to user.id, "guests" to guests, "opened" to db.now()))
        if (session <= 0) return@transaction false // el índice one_open_session rechaza una segunda visita abierta
        val waiting = waitingOrder(tableId)
        if (waiting.isNotEmpty()) addRequest(session, "preorden", waiting)
        // Cliente que se identificó sin mesero: solo si ese teléfono dejó pedido, y el mesero lo confirma con él.
        val c = db.query("SELECT waiting_customer FROM dining_tables WHERE id = ?", tableId) { it.getString(0) }.firstOrNull().orEmpty()
        val o = runCatching { JSONObject(c) }.getOrNull()
        if (o != null && fresh(o.optString("at")) && OrderParser.objects(waiting).any { it.optString("diner") == o.optString("diner") }) setPendingCustomer(session, c)
        execute(w, "UPDATE dining_tables SET waiting_order = '', waiting_since = '', waiting_customer = '' WHERE id = ?", tableId)
        true
    }

    /** Lo que falta cobrar de la visita. */
    fun items(sessionId: Long): List<TableLine> = db.query(
        "SELECT id, product_id, title, qty, price_cents, note, diner FROM table_items WHERE session_id = ? AND sale_id IS NULL ORDER BY id", sessionId) {
        TableLine(it.getLong(0), it.getLong(1), it.getString(2), it.getDouble(3).toInt(), it.getLong(4), it.getString(5), it.getString(6))
    }

    /** false si la visita ya se cerró. */
    fun addItems(sessionId: Long, lines: List<TableLine>): Boolean = db.transaction { w ->
        // pidió más: ya no espera la cuenta
        if (execute(w, "UPDATE table_sessions SET status = 'ocupada' WHERE id = ? AND closed IS NULL", sessionId) != 1) return@transaction false
        for (l in lines) w.insertOrThrow("table_items", null, values("session_id" to sessionId, "product_id" to l.productId, "title" to l.title, "qty" to l.qty,
            "price_cents" to l.priceCents, "note" to l.note, "diner" to l.diner))
        true
    }

    /** false si ya la habían pedido. */
    fun requestBill(sessionId: Long): Boolean = execute(db.writableDatabase,
        "UPDATE table_sessions SET status = 'cuenta', bill_at = ? WHERE id = ? AND status = 'ocupada' AND closed IS NULL", db.now(), sessionId) == 1

    /** Pantalla del cocinero: todo lo pedido en la visita (cobrado o no), con lo ya terminado marcado. */
    fun kitchenItems(sessionId: Long): List<KitchenItem> = db.query(
        "SELECT id, title, qty, note, done_at IS NOT NULL FROM table_items WHERE session_id = ? ORDER BY id", sessionId) {
        KitchenItem(it.getInt(0), it.getString(1), it.getDouble(2).toInt(), it.getString(3), it.getInt(4) == 1)
    }

    /** false si no es de esa visita o ya estaba listo. */
    fun markDone(sessionId: Long, itemId: Long): Boolean = execute(db.writableDatabase,
        "UPDATE table_items SET done_at = ? WHERE id = ? AND session_id = ? AND done_at IS NULL", db.now(), itemId, sessionId) == 1

    /** La mesa (y las juntadas a ella) queda libre. Solo si no hay nada por cobrar. */
    fun release(sessionId: Long) {
        execute(db.writableDatabase, """UPDATE table_sessions SET closed = ? WHERE (id = ? OR merged_into = ?) AND closed IS NULL
            AND NOT EXISTS (SELECT 1 FROM table_items WHERE session_id = ? AND sale_id IS NULL)""", db.now(), sessionId, sessionId, sessionId)
    }

    /** Junta [otherId] a la cuenta de [tableId] (ocupada): sus pedidos, avisos y comensales pasan a esa cuenta. */
    fun join(tableId: Long, otherId: Long): Boolean = db.transaction { w ->
        val all = tables()
        val t = all.firstOrNull { it.id == tableId }; val o = all.firstOrNull { it.id == otherId }
        if (t == null || o == null || t.id == o.id || t.sessionId == 0L || t.joinedToId > 0 || o.joinedToId > 0) return@transaction false
        if (o.sessionId == 0L) w.insertOrThrow("table_sessions", null, values("table_id" to o.id, "user_id" to t.waiterId, "guests" to 0, "opened" to db.now(), "merged_into" to t.sessionId))
        else {
            execute(w, "UPDATE table_items SET session_id = ? WHERE session_id = ?", t.sessionId, o.sessionId)
            execute(w, "UPDATE table_requests SET session_id = ? WHERE session_id = ?", t.sessionId, o.sessionId)
            execute(w, "UPDATE table_sessions SET guests = guests + ? WHERE id = ?", o.guests, t.sessionId)
            execute(w, "UPDATE table_sessions SET merged_into = ? WHERE id = ? OR merged_into = ?", t.sessionId, o.sessionId, o.sessionId)
        }
        true
    }

    /** Separa una mesa juntada: queda libre; lo ya pedido sigue en la cuenta de la otra. */
    fun unjoin(tableId: Long): Boolean = db.transaction { w ->
        val all = tables()
        val t = all.firstOrNull { it.id == tableId && it.joinedToId > 0 } ?: return@transaction false
        val root = all.firstOrNull { it.id == t.joinedToId } ?: return@transaction false
        execute(w, "UPDATE table_sessions SET guests = ? WHERE id = ?", maxOf(0, root.guests - t.guests), root.sessionId)
        execute(w, "UPDATE table_sessions SET closed = ? WHERE id = ?", db.now(), t.sessionId) == 1
    }

    /**
     * Cobra [itemIds] (todo o solo lo marcado: cuenta separada) como una venta normal, que entra al corte. [lines] ya con descuentos.
     * Si ya no queda nada por cobrar, la mesa se libera. Regresa el número de venta.
     */
    fun pay(sessionId: Long, user: LocalUser, itemIds: List<Long>, lines: List<CartLine>, payment: Payment, customer: String, voucher: String): Long = db.transaction { w ->
        val saleId = sales.sell(user, lines, payment, customer, voucher)
        for (id in itemIds) check(execute(w, "UPDATE table_items SET sale_id = ? WHERE id = ? AND session_id = ? AND sale_id IS NULL", saleId, id, sessionId) == 1) {
            "renglón ya cobrado" // no cobrar dos veces lo mismo
        }
        release(sessionId)
        saleId
    }

    // --- Menú web de clientes
    private fun randomKey() = ByteArray(12).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) } // 96 bits: no se adivina

    /** Clave del QR de la mesa (se crea la primera vez). */
    @Synchronized fun qrKey(tableId: Long): String {
        fun read() = db.query("SELECT qr_key FROM dining_tables WHERE id = ?", tableId) { it.getString(0) }.firstOrNull().orEmpty()
        if (read().isEmpty()) execute(db.writableDatabase, "UPDATE dining_tables SET qr_key = ? WHERE id = ? AND qr_key = ''", randomKey(), tableId)
        return read()
    }
    fun checkKey(tableId: Long, key: String): Boolean = key.length >= 16 &&
        db.query("SELECT qr_key FROM dining_tables WHERE id = ? AND removed = 0", tableId) { it.getString(0) }.any { MessageDigest.isEqual(it.toByteArray(), key.toByteArray()) }

    /** Código de la visita: con él, el navegador que estuvo en la mesa la califica un rato después de cobrar. */
    @Synchronized fun rateKey(sessionId: Long): String {
        execute(db.writableDatabase, "UPDATE table_sessions SET rate_key = ? WHERE id = ? AND rate_key = ''", randomKey(), sessionId)
        return db.query("SELECT rate_key FROM table_sessions WHERE id = ?", sessionId) { it.getString(0) }.firstOrNull().orEmpty()
    }

    /** [{code, qty, note, diner}] pedidos sin mesero; "" si no hay o ya vencieron. */
    fun waitingOrder(tableId: Long): String = db.query("SELECT waiting_order, waiting_since FROM dining_tables WHERE id = ?", tableId) {
        it.getString(0).takeIf { _ -> fresh(it.getString(1)) }.orEmpty()
    }.firstOrNull().orEmpty()
    fun setWaitingOrder(tableId: Long, json: String) = execute(db.writableDatabase, "UPDATE dining_tables SET waiting_order = ?, waiting_since = ? WHERE id = ?",
        if (OrderParser.objects(json).isEmpty()) "" else json, if (OrderParser.objects(json).isEmpty()) "" else db.now(), tableId) == 1
    /** false si ya son demasiados: no llenan la pantalla del mesero. */
    fun addWaitingOrder(tableId: Long, json: String): Boolean {
        val all = OrderParser.objects(waitingOrder(tableId)) + OrderParser.objects(json)
        return all.size <= 50 && setWaitingOrder(tableId, JSONArray(all).toString())
    }
    /** Cliente que se identificó sin mesero; pasa a la visita al abrirla. */
    fun setWaitingCustomer(tableId: Long, customerId: Long, diner: String) = execute(db.writableDatabase, "UPDATE dining_tables SET waiting_customer = ? WHERE id = ?",
        JSONObject().put("id", customerId).put("diner", diner).put("at", db.now()).toString(), tableId) == 1

    fun setCustomer(sessionId: Long, customerId: Long, diner: String) = execute(db.writableDatabase,
        "UPDATE table_sessions SET customer_id = ?, customer_diner = ? WHERE id = ? AND closed IS NULL", customerId, diner, sessionId) == 1
    private fun setPendingCustomer(sessionId: Long, json: String) = execute(db.writableDatabase,
        "UPDATE table_sessions SET pending_customer = ? WHERE id = ? AND closed IS NULL", json, sessionId) == 1

    /** Lo que pide el cliente y nadie ha atendido; al final, el cliente por confirmar (id 0). */
    fun requests(sessionId: Long): List<TableRequest> = db.query("SELECT id, kind, payload FROM table_requests WHERE session_id = ? AND resolved = '' ORDER BY id", sessionId) {
        val payload = it.getString(2)
        if (it.getString(1) == "preorden") TableRequest(it.getLong(0), "preorden", "", OrderParser.parse(payload, products::byBarcode).getOrDefault(emptyList()), payload)
        else TableRequest(it.getLong(0), it.getString(1), payload, emptyList(), "")
    } + db.query("SELECT pending_customer FROM table_sessions WHERE id = ? AND pending_customer <> ''", sessionId) {
        val c = customers.find(JSONObject(it.getString(0)).optLong("id"))
        TableRequest(0, "cliente", c?.let { x -> "${x.name} (${x.number})" }.orEmpty(), emptyList(), it.getString(0))
    }

    /** false si es repetido o ya hay demasiados: una preorden por comensal (de 3 a 20) y un aviso de cada servicio. */
    fun addRequest(sessionId: Long, kind: String, payload: String): Boolean {
        val pending = requests(sessionId)
        val preorders = (db.query("SELECT guests FROM table_sessions WHERE id = ?", sessionId) { it.getInt(0) }.firstOrNull() ?: 0).coerceIn(3, 20)
        if (pending.size >= preorders + 2 || pending.count { it.kind == kind } >= if (kind == "preorden") preorders else 1) return false
        return db.writableDatabase.insert("table_requests", null, values("session_id" to sessionId, "kind" to kind, "payload" to payload, "created" to db.now())) > 0
    }
    /** [requestId] 0 = el cliente por confirmar. */
    fun resolveRequest(sessionId: Long, requestId: Long) = if (requestId == 0L) setPendingCustomer(sessionId, "")
        else execute(db.writableDatabase, "UPDATE table_requests SET resolved = ? WHERE id = ? AND session_id = ? AND resolved = ''", db.now(), requestId, sessionId) == 1
    /** Lo que pidió el cliente pasa a la cuenta una sola vez, aunque lo confirmen dos a la vez. null: ya la atendieron; vacía: sus productos ya no están. */
    fun confirmPreorder(sessionId: Long, requestId: Long): List<TableLine>? = db.transaction {
        val lines = requests(sessionId).firstOrNull { it.id == requestId && it.kind == "preorden" }?.lines ?: return@transaction null
        if (lines.isNotEmpty()) {
            if (!addItems(sessionId, lines)) return@transaction null
            resolveRequest(sessionId, requestId)
        }
        lines
    }
    /** Sin renglones queda atendida. */
    fun setPreorder(sessionId: Long, requestId: Long, json: String) = if (OrderParser.objects(json).isEmpty()) resolveRequest(sessionId, requestId)
        else execute(db.writableDatabase, "UPDATE table_requests SET payload = ? WHERE id = ? AND session_id = ? AND kind = 'preorden' AND resolved = ''", json, requestId, sessionId) == 1

    /** El teléfono del cliente cambió su nombre: lo que pidió y falta cobrar pasa al nuevo. */
    fun renameDiner(tableId: Long, sessionId: Long, from: String, to: String) = db.transaction { w ->
        fun renamed(json: String) = JSONArray(OrderParser.objects(json).onEach { if (it.optString("diner") == from) it.put("diner", to) }).toString()
        if (sessionId == 0L) {
            waitingOrder(tableId).let { if (it.isNotEmpty()) setWaitingOrder(tableId, renamed(it)) }
            tables().firstOrNull { it.id == tableId && it.customerId > 0 && it.customerDiner == from }?.let { setWaitingCustomer(tableId, it.customerId, to) }
        } else {
            execute(w, "UPDATE table_items SET diner = ? WHERE session_id = ? AND diner = ? AND sale_id IS NULL", to, sessionId, from)
            execute(w, "UPDATE table_sessions SET customer_diner = ? WHERE id = ? AND customer_diner = ?", to, sessionId, from)
            for (r in requests(sessionId)) {
                if (r.kind == "preorden") setPreorder(sessionId, r.id, renamed(r.raw))
                else if (r.kind == "cliente") JSONObject(r.raw).let { if (it.optString("diner") == from) setPendingCustomer(sessionId, it.put("diner", to).toString()) }
            }
        }
    }

    // --- Calificaciones
    data class Visit(val sessionId: Long, val waiterId: Long, val waiter: String, val rateKey: String)
    /** La última visita ya cerrada de la mesa, si sigue en los 15 minutos para calificarla. */
    fun lastVisitToRate(tableId: Long): Visit? = db.query("""SELECT s.id, s.user_id, u.full_name, s.rate_key FROM table_sessions s JOIN users u ON u.id = s.user_id
        WHERE s.table_id = ? AND s.closed IS NOT NULL AND CASE WHEN s.bill_at <> '' THEN s.bill_at ELSE s.closed END >= ? ORDER BY s.id DESC LIMIT 1""", tableId, ago(15)) {
        Visit(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3))
    }.firstOrNull()
    fun rated(sessionId: Long) = db.query("SELECT 1 FROM waiter_ratings WHERE session_id = ?", sessionId) { true }.isNotEmpty()
    /** false si ya calificaron esa visita. */
    fun rate(sessionId: Long, waiterId: Long, stars: Int, comment: String): Boolean = stars in 1..5 && comment.length < 255 && !rated(sessionId) &&
        db.writableDatabase.insert("waiter_ratings", null, values("session_id" to sessionId, "waiter_id" to waiterId, "stars" to stars, "comment" to comment, "created" to db.now())) > 0
}
