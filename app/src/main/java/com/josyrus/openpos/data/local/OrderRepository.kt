package com.josyrus.openpos.data.local

import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Order
import com.josyrus.openpos.domain.model.OrderItem

/** Pedidos y cotizaciones; se cobran desde Vender (ver SaleRepository.sell). */
class OrderRepository(private val db: PosDatabase) {
    fun create(user: LocalUser, customer: Customer, lines: List<CartLine>): Long = db.transaction { w ->
        require(lines.isNotEmpty() && lines.all { it.title.isNotBlank() && it.qty > 0 && it.priceCents >= 0 })
        val id = w.insertOrThrow("orders", null, values("ts" to db.now(), "user_id" to user.id, "customer_id" to customer.id,
            "customer" to customer.name, "phone" to customer.phone))
        for (l in lines) w.insertOrThrow("order_items", null, values("order_id" to id, "product_id" to l.productId.takeIf { it > 0 }, "title" to l.title.trim(),
            "details" to l.details.trim(), "qty" to l.qty, "price_cents" to l.priceCents, "discount_cents" to l.discountCents, "by_weight" to l.byWeight))
        id
    }

    private fun read(where: String, vararg args: Any) = db.query(
        "SELECT o.id, o.ts, u.full_name, o.customer_id, o.customer, o.phone, o.status, o.sale_id FROM orders o JOIN users u ON u.id = o.user_id $where ORDER BY o.id DESC LIMIT 300", *args) {
        Order(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3), it.getString(4), it.getString(5), it.getString(6), it.getLong(7), emptyList())
    }.map { o ->
        o.copy(items = db.query("SELECT id, product_id, title, details, qty, price_cents, discount_cents, by_weight FROM order_items WHERE order_id = ? ORDER BY id", o.id) {
            OrderItem(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.getDouble(4), it.getLong(5), it.getLong(6), it.getInt(7) == 1)
        })
    }

    fun list(status: String) = read("WHERE o.status = ?", status)
    fun find(id: Long) = read("WHERE o.id = ?", id).firstOrNull()

    /** Precio acordado de un producto personalizado. */
    fun setPrice(orderId: Long, itemId: Long, cents: Long) = db.writableDatabase.execSQL(
        "UPDATE order_items SET price_cents = ? WHERE id = ? AND order_id = ? AND product_id IS NULL AND order_id IN (SELECT id FROM orders WHERE status = 'pendiente')",
        arrayOf<Any>(cents, itemId, orderId))

    fun cancel(id: Long) = db.writableDatabase.execSQL("UPDATE orders SET status = 'cancelado' WHERE id = ? AND status = 'pendiente'", arrayOf(id))
}
