package com.josyrus.openpos.domain

import com.josyrus.openpos.domain.model.CartLine
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Promoción automática de un producto ([productId]) o una categoría: "porcentaje" o "nxm" (lleva [buy], paga [pay]). Fechas aaaa-mm-dd. */
data class Promotion(val id: Long, val name: String, val productId: Long, val category: String, val kind: String, val percent: Double,
                     val buy: Int, val pay: Int, val start: String, val end: String) {
    val valid get() = name.isNotBlank() && (productId > 0) != category.isNotEmpty() && start.length == 10 && end.length == 10 && end >= start &&
        if (kind == NXM) pay >= 1 && buy > pay && buy <= 99 else kind == PERCENT && percent > 0 && percent <= 100
    fun matches(l: CartLine) = l.productId > 0 && if (productId > 0) productId == l.productId else category.equals(l.category, true)
    companion object { const val PERCENT = "porcentaje"; const val NXM = "nxm" }
}

/** Vale de despensa de un solo uso. [value]: centavos, o centésimas de % si [percent]. [stackable]: también sobre productos con oferta. */
data class Voucher(val id: Long, val code: String, val percent: Boolean, val value: Long, val stackable: Boolean, val created: String, val used: String) {
    companion object {
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // sin 0/O ni 1/I: se leen igual a mano
        fun newCode(random: java.util.Random = java.security.SecureRandom()) = "VALE" + String(CharArray(8) { ALPHABET[random.nextInt(ALPHABET.length)] })
        fun isCode(text: String) = Regex("^VALE[A-Z2-9]{8}$").matches(text.trim().uppercase())
    }
}

/** Descuentos del ticket, con las mismas reglas que PromotionRepository::apply del POS. */
object Pricing {
    /**
     * Los renglones con su descuento: la mejor oferta de cada uno (promoción o cliente, no se suman); el manual manda; al final, el vale.
     * [ofCustomer]: en una mesa, el descuento del cliente es solo para lo que pidió él.
     */
    fun apply(lines: List<CartLine>, promos: List<Promotion>, customerPercent: Double = 0.0, voucher: Voucher? = null,
              ofCustomer: (Int) -> Boolean = { true }): List<CartLine> {
        val best = LongArray(lines.size) { if (ofCustomer(it)) (lines[it].grossCents * customerPercent / 100).roundToLong() else 0 }
        val promoOf = LongArray(lines.size)
        for (p in promos) {
            if (p.kind == Promotion.PERCENT) {
                lines.forEachIndexed { i, l -> if (p.matches(l)) best[i] = maxOf(best[i], (l.grossCents * p.percent / 100).roundToLong()) }
                continue
            }
            // Se cuentan las piezas de todos los renglones que entran; de cada "lleva" se regalan las que no se pagan, las más baratas primero.
            val inPromo = lines.indices.filter { p.matches(lines[it]) && !lines[it].byWeight && lines[it].manualCents == null }
            var free = inPromo.sumOf { lines[it].qty.roundToInt() } / p.buy * (p.buy - p.pay)
            if (free > 0) inPromo.forEach { promoOf[it] = p.id } // las que se pagan también son parte: al devolver, van juntas
            for (i in inPromo.sortedBy { lines[it].priceCents }) {
                val n = minOf(free, lines[i].qty.roundToInt())
                best[i] = maxOf(best[i], n * lines[i].priceCents)
                free -= n
            }
        }
        val priced = lines.mapIndexed { i, l -> l.copy(discountCents = (l.manualCents ?: best[i]).coerceIn(0, l.grossCents), promotionId = promoOf[i]) }
        return if (voucher == null) priced else spread(priced, voucher)
    }

    /** Monto fijo: no da cambio. Se reparte en proporción al importe de cada renglón; el último absorbe el redondeo. */
    private fun spread(lines: List<CartLine>, v: Voucher): List<CartLine> {
        val into = lines.indices.filter { v.stackable || lines[it].discountCents == 0L }
        val base = into.sumOf { lines[it].totalCents }
        if (base <= 0) return lines
        val amount = minOf(base, if (v.percent) (base * v.value / 10_000.0).roundToLong() else v.value)
        var left = amount
        val out = lines.toMutableList()
        into.forEachIndexed { k, i ->
            val share = if (k == into.lastIndex) left else (amount.toDouble() * lines[i].totalCents / base).roundToLong()
            val part = share.coerceIn(0, lines[i].totalCents)
            out[i] = lines[i].copy(discountCents = lines[i].discountCents + part)
            left -= part
        }
        return out
    }
}
