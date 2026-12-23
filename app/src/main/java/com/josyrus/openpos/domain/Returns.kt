package com.josyrus.openpos.domain

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import kotlin.math.abs
import kotlin.math.roundToLong

/** Renglón vendido, para devolver: [paidCents] ya con descuentos. */
data class SoldLine(val productId: Long, val title: String, val qty: Double, val paidCents: Long, val promotionId: Long)
data class ReturnRow(val productId: Long, val title: String, val qty: Double, val refundCents: Long)

/** Qué se puede devolver de una venta y cuánto se reembolsa: las reglas de planReturn (SaleRepository.cpp). */
object Returns {
    const val DEFECT_DAYS = 60 // por falla lo marca la ley: 2 meses

    sealed interface Plan {
        /** El producto pedido va primero; en una promoción NxM siguen los demás de la promoción. */
        data class Ok(val rows: List<ReturnRow>) : Plan
        class No(@param:StringRes val message: Int, vararg val args: Any) : Plan
    }

    /** Días de plazo: por falla, el de ley o su garantía si es más larga; sin falla, el de la política de la tienda (0 = no hay). */
    fun allowedDays(defect: Boolean, warrantyDays: Int, policyDays: Int) = if (defect) maxOf(DEFECT_DAYS, warrantyDays) else policyDays

    fun plan(saleId: Long, sold: List<SoldLine>, returned: Map<Long, Double>, productId: Long, qty: Double, daysSince: Int, allowedDays: Int, defect: Boolean): Plan {
        if (!defect && allowedDays <= 0) return Plan.No(R.string.returns_no_policy)
        if (daysSince > allowedDays) return Plan.No(R.string.returns_too_late, saleId, allowedDays)
        val mine = sold.filter { it.productId == productId }
        if (productId <= 0 || mine.isEmpty()) return Plan.No(R.string.returns_not_in_sale, saleId)
        if (qty <= 0) return Plan.No(R.string.returns_nothing_marked)

        // Si entró en un NxM, todos los de esa promoción (y los de otra en la que entren esos).
        val products = mutableListOf(productId)
        val promos = mutableSetOf<Long>()
        do {
            val before = products.size + promos.size
            for (l in sold) if (l.promotionId > 0) {
                if (l.productId in products) promos += l.promotionId
                if (l.promotionId in promos && l.productId !in products) products += l.productId
            }
        } while (products.size + promos.size != before)

        if (promos.isEmpty()) {
            val total = mine.sumOf { it.qty }
            val left = total - (returned[productId] ?: 0.0)
            if (left <= EPS) return Plan.No(R.string.returns_all_returned, mine[0].title)
            if (qty > left + EPS) return Plan.No(R.string.returns_only_left, saleId, formatQty(Math.round(left * 1000) / 1000.0))
            // shortcut: cada devolución redondea por su cuenta; si se devuelve en partes puede variar un centavo.
            return Plan.Ok(listOf(ReturnRow(productId, mine[0].title, qty, (mine.sumOf { it.paidCents } / total * qty).roundToLong())))
        }
        // NxM: todo o nada; si no, el cliente se queda con piezas a precio de promoción sin haberla cumplido.
        if (products.any { (returned[it] ?: 0.0) > EPS }) return Plan.No(R.string.returns_promo_partly_returned, saleId)
        val rows = products.map { id -> sold.filter { it.productId == id }.let { l -> ReturnRow(id, l[0].title, l.sumOf { it.qty }, l.sumOf { it.paidCents }) } }
        if (abs(rows[0].qty - qty) > EPS)
            return Plan.No(R.string.returns_promo_complete, rows[0].title, rows.joinToString { "${it.title} ×${formatQty(it.qty)}" })
        return Plan.Ok(rows)
    }

    private const val EPS = 1e-6
}
