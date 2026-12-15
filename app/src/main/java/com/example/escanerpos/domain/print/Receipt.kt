package com.example.escanerpos.domain.print

import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.formatQty
import com.example.escanerpos.domain.model.Ticket
import java.text.Normalizer

/** Ticket en ESC/POS, el lenguaje de casi todas las impresoras térmicas Bluetooth. [width]: 32 (58 mm) o 48 (80 mm). */
object Receipt {
    // Muchas impresoras baratas no traen tabla con acentos: "Jamón" sale como "Jamon" en vez de basura.
    private fun ascii(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        .replace('ñ', 'n').replace('Ñ', 'N').filter { it.code in 32..126 }

    private fun row(left: String, right: String, width: Int): String {
        val l = ascii(left).take(width - right.length - 1)
        return l + " ".repeat(width - l.length - right.length) + right
    }

    fun text(t: Ticket, width: Int): String = buildString {
        appendLine(ascii(t.store).take(width))
        appendLine("Venta ${t.saleId}  ${t.date}")
        appendLine(ascii("Atendió: ${t.seller}").take(width))
        appendLine("-".repeat(width))
        for (l in t.lines) {
            appendLine(ascii(l.title).take(width))
            appendLine(row("  ${formatQty(l.qty)} ${l.unit} x ${Money.format(l.priceCents)}", Money.format(l.totalCents), width))
        }
        appendLine("-".repeat(width))
        appendLine(row("TOTAL", Money.format(t.totalCents), width))
        appendLine(row("Efectivo", Money.format(t.receivedCents), width))
        appendLine(row("Cambio", Money.format(t.changeCents), width))
        appendLine()
        appendLine("Gracias por su compra")
    }

    /** Para otras impresiones (etiquetas): mismo texto sin acentos que el ticket. */
    internal fun plain(s: String) = ascii(s)

    /** [header]: imagen (raster) arriba, centrada; si [nameInHeader], ya trae el nombre de la tienda y no se repite. */
    fun escPos(t: Ticket, width: Int, header: ByteArray? = null, nameInHeader: Boolean = false): ByteArray {
        val init = byteArrayOf(0x1B, 0x40)                       // reinicia la impresora
        val feedAndCut = byteArrayOf(0x1B, 0x64, 4, 0x1D, 0x56, 1) // avanza 4 renglones y corta (si tiene cuchilla)
        val top = header?.let { byteArrayOf(0x1B, 0x61, 1) + it + byteArrayOf(0x1B, 0x61, 0) } ?: ByteArray(0)
        var body = text(t, width)
        if (header != null && nameInHeader) body = body.substringAfter('\n')
        return init + top + body.toByteArray(Charsets.US_ASCII) + feedAndCut
    }
}
