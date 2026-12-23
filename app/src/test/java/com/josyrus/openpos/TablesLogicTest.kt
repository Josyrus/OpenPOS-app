package com.josyrus.openpos

import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.model.addToOrder
import com.josyrus.openpos.domain.print.Receipt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TablesLogicTest {
    @Test fun pedidoDeMesa() {
        val taco = TableLine(0, 1, "Taco", 1, 2500)
        var draft = addToOrder(emptyList(), taco)
        draft = addToOrder(draft, taco) // mismo platillo sin nota: suma al renglón
        draft = listOf(draft[0].copy(note = "sin cebolla"))
        draft = addToOrder(draft, taco) // con nota es otro renglón: cocina lo prepara distinto
        assertEquals(listOf(2, 1), draft.map { it.qty })
        assertEquals(99, addToOrder(listOf(taco.copy(qty = 98)), taco.copy(qty = 5))[0].qty) // tope del POS
        assertEquals(5000L, draft[0].totalCents)
    }

    @Test fun comandaSinPreciosYConNota() {
        val text = Receipt.kitchen("Mesa 1", "Ana", "19/12/2026 14:00", listOf(TableLine(0, 1, "Jamón", 2, 2500, "sin cebolla")), 32, TestStrings)
        assertTrue(text.startsWith("COMANDA Mesa 1\n"))
        assertTrue(text.contains("2 x Jamon\n   sin cebolla\n"))
        assertTrue('$' !in text)
    }
}
