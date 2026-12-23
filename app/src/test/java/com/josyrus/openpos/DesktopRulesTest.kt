package com.josyrus.openpos

import com.josyrus.openpos.domain.Pricing
import com.josyrus.openpos.domain.ProductCsv
import com.josyrus.openpos.domain.Promotion
import com.josyrus.openpos.domain.ReturnRow
import com.josyrus.openpos.domain.Returns
import com.josyrus.openpos.domain.SoldLine
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.WaiterStat
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.Role
import com.josyrus.openpos.domain.model.cartTotal
import com.josyrus.openpos.domain.scoreWaiters
import com.josyrus.openpos.ui.local.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas de dinero traídas del POS de escritorio: mismos resultados en las dos. */
class DesktopRulesTest {
    private val soda = CartLine(1, "Refresco", 2000, false, 3.0, category = "Bebidas")
    private val bread = CartLine(2, "Pan", 1000, false, 1.0)
    private fun promo(kind: String, product: Long = 1, category: String = "", percent: Double = 0.0) = Promotion(9, "P", product, category, kind, percent, 3, 2, "2026-01-01", "2026-12-31")

    @Test fun ofertas() {
        assertEquals(4000L + 1000, cartTotal(Pricing.apply(listOf(soda, bread), listOf(promo(Promotion.NXM))))) // 3×2
        assertEquals(6000L, cartTotal(Pricing.apply(listOf(soda.copy(qty = 2.0), soda.copy(qty = 2.0)), listOf(promo(Promotion.NXM))))) // junta renglones: 4 piezas, 1 gratis
        assertEquals(5400L, cartTotal(Pricing.apply(listOf(soda), listOf(promo(Promotion.PERCENT, 0, "bebidas", 10.0)))))
        assertEquals(4800L, cartTotal(Pricing.apply(listOf(soda), listOf(promo(Promotion.PERCENT, percent = 10.0)), customerPercent = 20.0))) // la mejor, no se suman
        assertEquals(5900L, cartTotal(Pricing.apply(listOf(soda.copy(manualCents = 100)), listOf(promo(Promotion.NXM)), customerPercent = 50.0))) // el manual manda
        assertEquals(6000L + 500, cartTotal(Pricing.apply(listOf(soda, bread), emptyList(), 50.0) { it == 1 })) // solo lo del cliente
    }

    @Test fun vales() {
        fun v(percent: Boolean, value: Long, stackable: Boolean = false) = Voucher(1, "VALEAAAAAAAA", percent, value, stackable, "", "")
        assertEquals(5000L, cartTotal(Pricing.apply(listOf(soda, bread), emptyList(), voucher = v(false, 2000))))
        assertEquals(0L, cartTotal(Pricing.apply(listOf(bread), emptyList(), voucher = v(false, 99_999)))) // no da cambio ni deja negativo
        val offer = listOf(promo(Promotion.PERCENT, percent = 10.0))
        assertEquals(5400L + 500, cartTotal(Pricing.apply(listOf(soda, bread), offer, voucher = v(true, 5000)))) // 50%: solo al que no tiene oferta
        assertEquals(3200L, cartTotal(Pricing.apply(listOf(soda, bread), offer, voucher = v(true, 5000, true))))
        assertTrue(Voucher.isCode(Voucher.newCode()))
    }

    @Test fun formasDePago() {
        assertEquals(500L, Payment(Payment.CASH, receivedCents = 1500).changeCents(1000))
        assertTrue(Payment(Payment.CASH, receivedCents = 1000).valid(1000))
        assertFalse(Payment(Payment.CASH, receivedCents = 999).valid(1000))
        assertTrue(Payment.full(Payment.CARD, 1000).valid(1000))
        val mixed = Payment(Payment.MIXED, cardCents = 600, receivedCents = 500)
        assertEquals(400L, mixed.cashPart(1000))
        assertTrue(mixed.valid(1000))
        assertFalse(mixed.copy(cardCents = 1100).valid(1000)) // la tarjeta no da cambio
        assertFalse(mixed.copy(cardCents = -100).valid(1000))
    }

    @Test fun devoluciones() {
        val sold = listOf(SoldLine(1, "Refresco", 3.0, 4000, 9), SoldLine(2, "Pan", 3.0, 1000, 0))
        fun plan(product: Long, qty: Double, returned: Map<Long, Double> = emptyMap(), days: Int = 0, allowed: Int = 60, defect: Boolean = true) =
            Returns.plan(5, sold, returned, product, qty, days, allowed, defect)
        assertEquals(Returns.Plan.Ok(listOf(ReturnRow(2, "Pan", 1.0, 333))), plan(2, 1.0))
        assertEquals(Returns.Plan.Ok(listOf(ReturnRow(1, "Refresco", 3.0, 4000))), plan(1, 3.0)) // lo que pagó, no el precio de lista
        fun rejected(p: Returns.Plan) = (p as Returns.Plan.No).message
        assertEquals(R.string.returns_promo_complete, rejected(plan(1, 1.0)))   // 3×2: todo o nada
        assertEquals(R.string.returns_only_left, rejected(plan(2, 2.0, mapOf(2L to 2.0))))
        assertEquals(R.string.returns_all_returned, rejected(plan(2, 1.0, mapOf(2L to 3.0))))
        assertEquals(R.string.returns_too_late, rejected(plan(2, 1.0, days = 61)))
        assertEquals(R.string.returns_no_policy, rejected(plan(2, 1.0, allowed = 0, defect = false)))
        assertEquals(R.string.returns_not_in_sale, rejected(plan(77, 1.0)))
        assertEquals(365, Returns.allowedDays(true, 365, 0)) // la garantía, si es más larga que la ley
        assertEquals(15, Returns.allowedDays(false, 365, 15))
    }

    @Test fun csvIdaYVuelta() {
        val p = LocalProduct(id = 3, barcode = "0750", title = "Queso \"Oaxaca\", fresco", description = "Línea 1\nLínea 2", priceCents = 18990, byWeight = true, stock = 2.5, category = "Lácteos", custom = mapOf("Marca" to "=SUMA(1)"))
        val headers = ProductCsv.FIELDS + "Marca"
        val rows = ProductCsv.parse(ProductCsv.toCsv(listOf(headers, ProductCsv.row(p, listOf("Marca")))))
        assertEquals(headers, rows[0])
        val back = ProductCsv.apply(LocalProduct(), rows[0], rows[1], mapOf("Marca" to "texto"))!!
        assertEquals(p.copy(id = 0), back)
        assertNull(ProductCsv.apply(LocalProduct(), rows[0], rows[1].map { if (it.startsWith("189.9")) "gratis" else it }, emptyMap())) // precio inválido: no se importa
    }

    @Test fun meseros() {
        val one = scoreWaiters(listOf(WaiterStat("Una de 5", 10, 20, 1, 5.0), WaiterStat("Muchas de 4.8", 10, 20, 50, 4.8)))
        assertEquals("Muchas de 4.8", one[0].name)
        assertTrue(one.all { it.score in 0.0..100.0 })
    }

    @Test fun secciones() {
        fun names(hidden: String, restaurant: Boolean = false) = Section.visible(Role.Admin, restaurant, hidden.split(',').toSet())
        assertTrue(Section.Sell in names("")) // sin nada apagado no se esconde ninguna
        assertFalse(Section.Orders in names("pedidos,corte"))
        assertTrue(Section.Returns in names("") && Section.Returns !in names("", restaurant = true))
        assertEquals(listOf(Section.Sell, Section.Orders, Section.Cut), Section.visible(Role(2, "V", Perm.SELL), false, emptySet()))
    }
}
