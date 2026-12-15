package com.example.escanerpos.data.local

import android.content.ContentValues
import com.example.escanerpos.domain.model.CartLine
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.domain.model.cartTotal

/** Ventas de la tienda del teléfono. */
class SaleRepository(private val db: PosDatabase) {
    /** Guarda la venta y descuenta existencias en una sola transacción. Regresa el número de venta. */
    fun sell(user: LocalUser, lines: List<CartLine>, receivedCents: Long): Long {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            val saleId = w.insertOrThrow("sales", null, ContentValues().apply {
                put("ts", db.now()); put("user_id", user.id); put("total_cents", cartTotal(lines)); put("received_cents", receivedCents)
            })
            for (l in lines) {
                w.insertOrThrow("sale_items", null, ContentValues().apply {
                    put("sale_id", saleId); put("product_id", l.productId); put("title", l.title); put("qty", l.qty)
                    put("price_cents", l.priceCents); put("by_weight", if (l.byWeight) 1 else 0)
                })
                w.execSQL("UPDATE products SET stock = stock - ? WHERE id = ? AND track_stock = 1", arrayOf<Any>(l.qty, l.productId))
            }
            w.setTransactionSuccessful()
            return saleId
        } finally {
            w.endTransaction()
        }
    }
}
