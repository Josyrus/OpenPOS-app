package com.josyrus.openpos

import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.print.Label
import com.josyrus.openpos.domain.print.M110
import com.josyrus.openpos.domain.print.PrinterModels
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.Passwords
import com.josyrus.openpos.domain.print.Raster
import com.josyrus.openpos.domain.print.Receipt
import com.josyrus.openpos.domain.model.Role
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.Ticket
import com.josyrus.openpos.domain.model.addToCart
import com.josyrus.openpos.domain.model.cartTotal
import com.josyrus.openpos.domain.initials
import com.josyrus.openpos.domain.parseQuantity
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
        val gerente = Role.of(1, "Gerente", "ventas,mesas,productos,usuarios") // nombres de antes de separar los permisos
        val vendedor = Role(2, "Vendedor", Perm.SELL)
        val cocinero = Role(3, "Cocinero", Perm.KITCHEN)
        assertTrue(gerente.has(Perm.SELL) && gerente.has(Perm.PRODUCTS) && gerente.has(Perm.USERS))
        assertTrue(Role.Admin.canAssign(gerente))
        assertTrue(gerente.canAssign(vendedor))
        assertFalse(gerente.canAssign(Role.Admin))
        assertFalse(gerente.canAssign(gerente)) // quien administra usuarios lo nombra el administrador
        assertFalse(vendedor.has(Perm.PRODUCTS))
        assertTrue(Role.Admin.has(Perm.ALL) && !Role.Admin.needsAuthorization(Perm.CASH_OUT)) // el administrador siempre los tiene todos
        assertTrue(cocinero.isCook && !cocinero.canLogInHere)
        assertFalse(Role(4, "Mixto", Perm.KITCHEN or Perm.TABLES).isCook) // con mesas: pantalla de mesero

        val cajero = Role(5, "Cajero", Perm.SELL or Perm.CASH_OUT, locked = Perm.CASH_OUT)
        assertTrue(cajero.needsAuthorization(Perm.CASH_OUT) && !cajero.needsAuthorization(Perm.SELL))
        assertEquals(cajero, Role.of(5, "Cajero", Perm.toText(cajero.perms, cajero.locked))) // el candado sobrevive a guardarse
        assertEquals(0L, Perm.fromText("desconocido").first)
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
        val text = Receipt.text(t, 32, TestStrings)
        assertTrue(text.lines().all { it.length <= 32 })
        assertTrue(text.contains("Abarrotes Dona Lupe")) // sin acentos para la impresora
        assertTrue(text.contains("Cambio") && text.contains("$2.52"))
        val shared = Receipt.text(t, 32, TestStrings, accents = true)
        assertTrue(shared.contains("Abarrotes Doña Lupe") && shared.contains("Jamón de pavo") && shared.lines().all { it.length <= 32 })
        val bytes = Receipt.escPos(t, 32, TestStrings)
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

    @Test fun rasterAndTicketHeader() {
        // 10×2 puntos: renglón de 2 bytes; negro en x=0 y x=9 del primer renglón.
        val r = Raster.escPos(10, 2) { x, y -> y == 0 && (x == 0 || x == 9) }
        assertEquals(listOf(0x1D, 0x76, 0x30, 0, 2, 0, 2, 0, 0x80, 0x40, 0, 0), r.map { it.toInt() and 0xFF })
        val t = Ticket("Tienda", 1, "hoy", "Ana", listOf(CartLine(0, "Pan", 100, false, 1.0)), 100)
        val plain = String(Receipt.escPos(t, 32, TestStrings), Charsets.US_ASCII)
        val corner = String(Receipt.escPos(t, 32, TestStrings, r, nameInHeader = true), Charsets.US_ASCII)
        assertTrue(plain.contains("Tienda\n"))
        assertFalse(corner.contains("Tienda\n")) // el nombre ya va en la imagen
        assertTrue(String(Receipt.escPos(t, 32, TestStrings, r), Charsets.US_ASCII).contains("Tienda\n"))
    }

    @Test fun ditherKeepsShades() {
        val n = 40 // 40×40: el error también baja al renglón siguiente
        fun share(g: Int) = Raster.dither(n, n, IntArray(n * n) { g }).count { it }.toDouble() / (n * n)
        assertEquals(0.0, share(255), 0.0)   // blanco: sin puntos
        assertEquals(1.0, share(0), 0.0)     // negro: todo
        assertEquals(0.5, share(128), 0.05)  // gris medio: la mitad, no todo blanco como con umbral
        assertEquals(0.75, share(64), 0.05)
    }

    @Test fun productInitials() {
        assertEquals("RC", initials("Refresco de cola 600 ml"))
        assertEquals("J", initials("Jitomate"))
        assertEquals("QO", initials("  queso oaxaca "))
        assertEquals("C", initials("De la casa"))   // "de" y "la" no cuentan
        assertEquals("M", initials("600 ml"))       // los números no
        assertEquals("1", initials("123"))          // solo números: el primero
        assertEquals("", initials(""))
    }

    @Test fun m110Job() {
        val r = Raster.escPos(8, 1) { x, _ -> x == 0 }
        val one = listOf(0x1B, 0x4E, 0x0D, 5, 0x1B, 0x4E, 0x04, 10, 0x1F, 0x11, 0x0A) +
            listOf(0x1D, 0x76, 0x30, 0, 1, 0, 1, 0, 0x80) + listOf(0x1F, 0xF0, 0x05, 0x00, 0x1F, 0xF0, 0x03, 0x00)
        assertEquals(one, M110.job(r, 1).map { it.toInt() and 0xFF })
        assertEquals(one + one, M110.job(r, 2).map { it.toInt() and 0xFF }) // cada copia completa
    }

    @Test fun printerModels() {
        assertEquals(32, PrinterModels.receiptChars(58))
        assertEquals(48, PrinterModels.receiptChars(80))
        assertTrue(PrinterModels.isPrinterClass(0x0680))    // imagen + impresora
        assertTrue(PrinterModels.isPrinterClass(0x040680))  // con bits de servicio
        assertFalse(PrinterModels.isPrinterClass(0x0620))   // imagen pero cámara
        assertFalse(PrinterModels.isPrinterClass(0x0404))   // audífonos
        assertFalse(PrinterModels.isPrinterClass(0x1F00))   // sin categoría (algunas impresoras baratas)
        assertEquals(40 to 25, PrinterModels.labelSize("40x25"))
        assertNull(PrinterModels.labelSize("60x30")) // más ancha que el cabezal
        assertNull(PrinterModels.labelSize("40x"))
        assertNull(PrinterModels.labelSize("abc"))
    }
}
