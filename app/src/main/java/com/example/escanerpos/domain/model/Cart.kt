package com.example.escanerpos.domain.model

import kotlin.math.roundToLong

data class CartLine(val productId: Long, val title: String, val priceCents: Long, val byWeight: Boolean, val qty: Double) {
    /** Por peso: el precio es por kilo y la cantidad en kilos. */
    val totalCents get() = (priceCents * qty).roundToLong()
    val unit get() = if (byWeight) "kg" else "pzs"
}

fun cartTotal(lines: List<CartLine>) = lines.sumOf { it.totalCents }

/** Agrega al ticket: si el producto ya está (y es por pieza) suma a su renglón, como el POS. */
fun addToCart(lines: List<CartLine>, line: CartLine): List<CartLine> {
    val i = lines.indexOfFirst { it.productId == line.productId && !it.byWeight }
    if (line.byWeight || i < 0) return lines + line
    return lines.toMutableList().also { it[i] = it[i].copy(qty = it[i].qty + line.qty) }
}

data class Ticket(val store: String, val saleId: Long, val date: String, val seller: String,
                  val lines: List<CartLine>, val receivedCents: Long) {
    val totalCents get() = cartTotal(lines)
    val changeCents get() = receivedCents - totalCents
}
