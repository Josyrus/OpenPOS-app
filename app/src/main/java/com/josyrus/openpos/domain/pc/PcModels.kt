package com.josyrus.openpos.domain.pc

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money

/** Renglón del ticket abierto en la PC. */
data class TicketLine(val title: String, val qty: Double, val byWeight: Boolean, val total: Double)

/** El ticket abierto en Ventas de la PC. */
data class PcTicket(val lines: List<TicketLine>, val total: Double)

/** Sugerencia de /search mientras se escribe: código, texto para mostrar y foto. */
data class Suggestion(val code: String, val label: String, val thumb: ByteArray?)

/** Producto como lo manda /product. */
data class ProductInfo(val code: String, val title: String, val stock: Double, val soldByWeight: Boolean,
                       val user: String, val canEditPhoto: Boolean, val price: Double = 0.0,
                       val category: String = "", val active: Boolean = true, val thumb: ByteArray? = null) {
    @get:StringRes val unit get() = if (soldByWeight) R.string.unit_g else R.string.unit_pieces
    val priceText get() = Money.formatPesos(price) + if (soldByWeight) "/kg" else ""
}

/** Cantidad del POS de escritorio (piezas o gramos): sin ".0" si es entera. */
fun formatPcQty(q: Double) = if (q % 1.0 == 0.0) q.toLong().toString() else q.toString()
