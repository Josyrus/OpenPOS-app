package com.example.escanerpos

import com.example.escanerpos.local.CartLine
import com.example.escanerpos.local.Label
import com.example.escanerpos.local.Money
import com.example.escanerpos.local.Passwords
import com.example.escanerpos.local.Receipt
import com.example.escanerpos.local.Role
import com.example.escanerpos.local.Ticket
import com.example.escanerpos.local.addToCart
import com.example.escanerpos.local.cartTotal
import com.example.escanerpos.local.parseQuantity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLogicTest {
    @Test fun dinero() {
        assertEquals(1250L, Money.parse("12.5"))
        assertEquals(1250L, Money.parse("$12,50"))
        assertEquals(30L, Money.parse("0.30"))
        assertNull(Money.parse("12.505"))
        assertNull(Money.parse("-3"))
        assertNull(Money.parse("abc"))
        assertEquals("$1234.05", Money.format(123405))
        assertEquals("-$0.50", Money.format(-50))
    }

    @Test fun ticketPorPiezaYPorPeso() {
        val pan = CartLine(1, "Pan", 250, false, 1.0)
        val jamon = CartLine(2, "Jamón", 18990, true, 0.25) // $189.90 el kilo, 250 g
        var lines = addToCart(emptyList(), pan)
        lines = addToCart(lines, pan) // el mismo por pieza suma al renglón
        lines = addToCart(lines, jamon)
        assertEquals(2, lines.size)
        assertEquals(2.0, lines[0].qty, 0.0)
        assertEquals(4748L, jamon.totalCents) // 47.475 → 47.48
        assertEquals(500L + 4748L, cartTotal(lines))
    }

    @Test fun cantidades() {
        assertEquals(0.25, parseQuantity("0,25", true)!!, 0.0)
        assertNull(parseQuantity("1.5", false)) // piezas: enteras
        assertNull(parseQuantity("0", false))
        assertEquals(3.0, parseQuantity("3", false)!!, 0.0)
    }

    @Test fun permisosComoEnLaPc() {
        assertTrue(Role.Admin.canManage(Role.Gerente))
        assertTrue(Role.Gerente.canManage(Role.Vendedor))
        assertFalse(Role.Gerente.canManage(Role.Admin))
        assertFalse(Role.Gerente.canManage(Role.Gerente))
        assertFalse(Role.Vendedor.canManageProducts)
        assertFalse(Role.Gerente.canEditStore)
        assertEquals(listOf(Role.Vendedor), Role.Gerente.assignable)
    }

    @Test fun contrasenas() {
        val h = Passwords.hash("clave segura")
        assertTrue(Passwords.verify("clave segura", h))
        assertFalse(Passwords.verify("otra", h))
        assertFalse(h.contains("clave segura"))
        assertFalse(Passwords.verify("x", "basura"))
    }

    @Test fun ticketImpreso() {
        val t = Ticket("Abarrotes Doña Lupe", 7, "12/12/2026 10:30", "Ana",
            listOf(CartLine(1, "Jamón de pavo", 18990, true, 0.25)), 5000)
        val text = Receipt.text(t, 32)
        assertTrue(text.lines().all { it.length <= 32 })
        assertTrue(text.contains("Abarrotes Dona Lupe")) // sin acentos para la impresora
        assertTrue(text.contains("Cambio") && text.contains("$2.52"))
        val bytes = Receipt.escPos(t, 32)
        assertEquals(0x1B.toByte(), bytes[0])
        assertTrue(bytes.all { it >= 0 }) // solo ASCII
    }

    @Test fun etiqueta() {
        val bytes = Label.escPos("Jamón de pavo", "$180.00/kg", "2000000000015", 32, copies = 2)
        val text = String(bytes, Charsets.US_ASCII)
        assertTrue(text.contains("Jamon de pavo"))   // sin acentos
        assertTrue(text.contains("$180.00/kg"))
        // GS k 73 (CODE128) con largo = "{B" + 13 dígitos, dos veces (dos copias)
        val barcode = byteArrayOf(0x1D, 0x6B, 73, 15, '{'.code.toByte(), 'B'.code.toByte()) + "2000000000015".toByteArray()
        assertEquals(2, text.windowed(barcode.size).count { it == String(barcode, Charsets.US_ASCII) })
    }
}
