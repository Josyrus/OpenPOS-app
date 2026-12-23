package com.josyrus.openpos.domain.model

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import kotlin.math.roundToLong

/**
 * Renglón del ticket. [productId] 0 = personalizado (de un pedido). [discountCents] ya incluye promoción, cliente y vale;
 * [manualCents]: descuento puesto a mano, que manda sobre los automáticos. [promotionId]: NxM en la que entró.
 */
data class CartLine(val productId: Long, val title: String, val priceCents: Long, val byWeight: Boolean, val qty: Double,
                    val category: String = "", val discountCents: Long = 0, val manualCents: Long? = null, val promotionId: Long = 0,
                    val details: String = "") {
    /** Por peso: el precio es por kilo y la cantidad en kilos. */
    val grossCents get() = (priceCents * qty).roundToLong()
    val totalCents get() = grossCents - discountCents
    @get:StringRes val unit get() = if (byWeight) R.string.unit_kg else if (qty == 1.0) R.string.unit_piece else R.string.unit_pieces
}

fun cartTotal(lines: List<CartLine>) = lines.sumOf { it.totalCents }

/** Agrega al ticket: si el producto ya está (y es por pieza) suma a su renglón, como el POS. */
fun addToCart(lines: List<CartLine>, line: CartLine): List<CartLine> {
    val i = lines.indexOfFirst { it.productId == line.productId && it.productId > 0 && !it.byWeight && it.manualCents == null }
    if (line.byWeight || i < 0) return lines + line
    return lines.toMutableList().also { it[i] = it[i].copy(qty = it[i].qty + line.qty) }
}

/** Cómo se pagó. Lo que no es tarjeta, transferencia ni vales es efectivo y está en la caja. */
data class Payment(val method: String = CASH, val cardCents: Long = 0, val transferCents: Long = 0, val valeCents: Long = 0,
                   val receivedCents: Long = 0) {
    fun cashPart(totalCents: Long) = totalCents - cardCents - transferCents - valeCents
    fun changeCents(totalCents: Long) = maxOf(0, receivedCents - cashPart(totalCents))
    /** Cada medio paga todo, nada o una parte; entre todos nunca más que el total, y el efectivo recibido alcanza. */
    fun valid(totalCents: Long) = method in METHODS && cardCents >= 0 && transferCents >= 0 && valeCents >= 0 && cashPart(totalCents) >= 0 &&
        receivedCents >= cashPart(totalCents) && when (method) {
            CASH -> cardCents + transferCents + valeCents == 0L
            CARD -> cardCents == totalCents
            TRANSFER -> transferCents == totalCents
            VALES -> valeCents > 0 && cardCents + transferCents == 0L
            else -> cardCents + transferCents + valeCents > 0
        }

    companion object { // las mismas claves que el POS
        const val CASH = "efectivo"; const val CARD = "tarjeta"; const val TRANSFER = "transferencia"; const val VALES = "vales"; const val MIXED = "mixto"
        val METHODS = listOf(CASH, CARD, TRANSFER, VALES, MIXED)
        fun full(method: String, totalCents: Long) = Payment(method, cardCents = if (method == CARD) totalCents else 0,
            transferCents = if (method == TRANSFER) totalCents else 0)
    }
}

/** Lo que va en el papel. [contact] y [footer]: datos de la tienda, de Ajustes. */
data class Ticket(val store: String, val saleId: Long, val date: String, val seller: String,
                  val lines: List<CartLine>, val receivedCents: Long, val payment: Payment = Payment(receivedCents = receivedCents),
                  val customer: String = "", val rfc: String = "", val voucher: String = "", val contact: String = "", val footer: String = "") {
    val totalCents get() = cartTotal(lines)
    val changeCents get() = payment.changeCents(totalCents)
}
