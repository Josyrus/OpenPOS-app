package com.josyrus.openpos.data.local

import android.database.sqlite.SQLiteDatabase
import com.josyrus.openpos.domain.ReturnRow
import com.josyrus.openpos.domain.SoldLine
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.SaleRecord
import com.josyrus.openpos.domain.model.cartTotal

/** El vale se usó en otra venta antes de guardar esta. */
class VoucherUsedException : Exception()

data class ReturnRecord(val date: String, val saleId: Long, val title: String, val qty: Double, val byWeight: Boolean, val defect: Boolean,
                        val reason: String, val refundCents: Long, val restock: Boolean, val seller: String)

/** Ventas y devoluciones de la tienda del teléfono. */
class SaleRepository(private val db: PosDatabase) {
    /**
     * Guarda la venta y descuenta existencias en una sola transacción. Regresa el número de venta. [lines] ya con sus descuentos.
     * [orderId]: el pedido que se cobra, que queda completado.
     */
    fun sell(user: LocalUser, lines: List<CartLine>, payment: Payment, customer: String = "", voucher: String = "", orderId: Long = 0): Long = db.transaction { w ->
        val total = cartTotal(lines)
        require(lines.isNotEmpty() && payment.valid(total)) { "pago no válido" }
        val saleId = w.insertOrThrow("sales", null, values("ts" to db.now(), "user_id" to user.id, "total_cents" to total,
            "received_cents" to payment.receivedCents, "customer" to customer, "payment" to payment.method, "card_cents" to payment.cardCents,
            "transfer_cents" to payment.transferCents, "vale_cents" to payment.valeCents, "voucher" to voucher))
        if (voucher.isNotEmpty() && w.compileStatement("UPDATE vouchers SET used = ?, used_sale = ? WHERE code = ? AND used = ''")
                .apply { bindString(1, db.now()); bindLong(2, saleId); bindString(3, voucher) }.executeUpdateDelete() != 1) throw VoucherUsedException()
        for (l in lines) {
            w.insertOrThrow("sale_items", null, values("sale_id" to saleId, "product_id" to l.productId.takeIf { it > 0 }, "title" to l.title,
                "qty" to l.qty, "price_cents" to l.priceCents, "by_weight" to l.byWeight, "discount_cents" to l.discountCents, "promotion_id" to l.promotionId))
            if (l.productId > 0) moveStock(w, l.productId, -l.qty)
        }
        if (orderId > 0) check(w.compileStatement("UPDATE orders SET status = 'completado', sale_id = ? WHERE id = ? AND status = 'pendiente'")
            .apply { bindLong(1, saleId); bindLong(2, orderId) }.executeUpdateDelete() == 1) { "el pedido ya no está pendiente" }
        saleId
    }

    /** Un compuesto también mueve las existencias de sus componentes. */
    private fun moveStock(w: SQLiteDatabase, productId: Long, delta: Double) {
        w.execSQL("UPDATE products SET stock = stock + ? WHERE id = ? AND track_stock = 1", arrayOf<Any>(delta, productId))
        w.execSQL("""UPDATE products SET stock = stock + ? * (SELECT qty FROM product_components WHERE product_id = ? AND component_id = products.id)
            WHERE track_stock = 1 AND id IN (SELECT component_id FROM product_components WHERE product_id = ?)""", arrayOf<Any>(delta, productId, productId))
    }

    private fun lines(saleId: Long) = db.query(
        "SELECT product_id, title, price_cents, by_weight, qty, discount_cents, promotion_id FROM sale_items WHERE sale_id = ? ORDER BY id", saleId) {
        CartLine(it.getLong(0), it.getString(1), it.getLong(2), it.getInt(3) == 1, it.getDouble(4), discountCents = it.getLong(5), promotionId = it.getLong(6))
    }
    private fun read(where: String, vararg args: Any) = db.query(
        """SELECT s.id, s.ts, u.full_name, s.customer, s.payment, s.card_cents, s.transfer_cents, s.vale_cents, s.received_cents, s.voucher
           FROM sales s JOIN users u ON u.id = s.user_id $where""", *args) {
        SaleRecord(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), emptyList(),
            Payment(it.getString(4), it.getLong(5), it.getLong(6), it.getLong(7), it.getLong(8)), it.getString(9))
    }.map { it.copy(lines = lines(it.id)) }

    fun find(id: Long) = read("WHERE s.id = ?", id).firstOrNull()
    /** Las más recientes entre esas fechas (aaaa-mm-dd), por número, producto, vendedor o cliente. */
    fun search(text: String, from: String, to: String): List<SaleRecord> = "%${text.trim().lowercase()}%".let { like ->
        read("""WHERE s.ts >= ? AND s.ts <= ? AND (CAST(s.id AS TEXT) = ? OR lower(u.full_name) LIKE ? OR lower(s.customer) LIKE ?
            OR EXISTS (SELECT 1 FROM sale_items i WHERE i.sale_id = s.id AND lower(i.title) LIKE ?)) ORDER BY s.id DESC LIMIT 100""",
            from, "$to 23:59:59", text.trim(), like, like, like)
    }

    // --- Devoluciones
    fun soldLines(saleId: Long): List<SoldLine> = lines(saleId).filter { it.productId > 0 }.map { SoldLine(it.productId, it.title, it.qty, it.totalCents, it.promotionId) }
    fun returned(saleId: Long): Map<Long, Double> = db.query("SELECT product_id, SUM(qty) FROM returns WHERE sale_id = ? GROUP BY product_id", saleId) {
        it.getLong(0) to it.getDouble(1)
    }.toMap()

    /**
     * Registra lo devuelto; con [restock] vuelve al inventario (si no, es merma). Reembolsado en efectivo, sale de la caja como salida.
     * Con método "vale" se crea un vale de la tienda por el total, y se regresa su código.
     */
    fun saveReturn(user: LocalUser, saleId: Long, rows: List<ReturnRow>, defect: Boolean, reason: String, restock: Boolean, method: String,
                   cashReason: String, promotions: PromotionRepository): String? = db.transaction { w ->
        val before = returned(saleId) // otra vez dentro de la transacción: nadie devuelve lo mismo dos veces
        for (r in rows) {
            val sold = lines(saleId).filter { it.productId == r.productId }
            check(sold.sumOf { it.qty } - (before[r.productId] ?: 0.0) + 1e-6 >= r.qty) { "ya se devolvió" }
            w.insertOrThrow("returns", null, values("ts" to db.now(), "sale_id" to saleId, "product_id" to r.productId, "title" to r.title, "qty" to r.qty,
                "by_weight" to sold[0].byWeight, "defect" to defect, "reason" to reason, "refund_cents" to r.refundCents, "restock" to restock,
                "method" to method, "user_id" to user.id))
            if (restock) moveStock(w, r.productId, r.qty)
        }
        val refund = rows.sumOf { it.refundCents }
        if (method == Payment.CASH && refund > 0) w.insertOrThrow("cash_movements", null,
            values("ts" to db.now(), "user_id" to user.id, "kind" to "salida", "cents" to refund, "reason" to cashReason))
        if (method == STORE_VOUCHER && refund > 0) promotions.createVouchers(1, false, refund, true).single().code else null
    }

    fun returns(from: String, to: String): List<ReturnRecord> = db.query(
        """SELECT r.ts, r.sale_id, r.title, r.qty, r.by_weight, r.defect, r.reason, r.refund_cents, r.restock, u.full_name
           FROM returns r JOIN users u ON u.id = r.user_id WHERE r.ts >= ? AND r.ts <= ? ORDER BY r.id DESC""", from, "$to 23:59:59") {
        ReturnRecord(it.getString(0), it.getLong(1), it.getString(2), it.getDouble(3), it.getInt(4) == 1, it.getInt(5) == 1, it.getString(6),
            it.getLong(7), it.getInt(8) == 1, it.getString(9))
    }
    fun countSales(from: String, to: String): Int = db.query("SELECT COUNT(*) FROM sales WHERE ts >= ? AND ts <= ?", from, "$to 23:59:59") { it.getInt(0) }.single()

    companion object { const val STORE_VOUCHER = "vale" } // reembolso con un vale de la tienda ("vales" son los de fuera)
}
