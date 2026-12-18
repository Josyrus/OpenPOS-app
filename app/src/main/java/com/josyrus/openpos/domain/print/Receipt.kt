package com.josyrus.openpos.domain.print

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.Ticket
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

    /** [strings]: etiquetas en el idioma de la app (sin acentos al imprimir, como el resto). */
    fun text(t: Ticket, width: Int, strings: AppStrings): String = buildString {
        appendLine(ascii(t.store).take(width))
        appendLine(ascii(strings(R.string.receipt_sale, t.saleId, t.date)).take(width))
        appendLine(ascii(strings(R.string.receipt_served_by, t.seller)).take(width))
        appendLine("-".repeat(width))
        for (l in t.lines) {
            appendLine(ascii(l.title).take(width))
            appendLine(row("  ${formatQty(l.qty)} ${strings(l.unit)} x ${Money.format(l.priceCents)}", Money.format(l.totalCents), width))
        }
        appendLine("-".repeat(width))
        appendLine(row(strings(R.string.receipt_total), Money.format(t.totalCents), width))
        appendLine(row(strings(R.string.receipt_cash), Money.format(t.receivedCents), width))
        appendLine(row(strings(R.string.receipt_change), Money.format(t.changeCents), width))
        appendLine()
        appendLine(ascii(strings(R.string.receipt_thanks)))
    }

    /** Para otras impresiones (etiquetas): mismo texto sin acentos que el ticket. */
    internal fun plain(s: String) = ascii(s)

    /** [header]: imagen (raster) arriba, centrada; si [nameInHeader], ya trae el nombre de la tienda y no se repite. */
    fun escPos(t: Ticket, width: Int, strings: AppStrings, header: ByteArray? = null, nameInHeader: Boolean = false): ByteArray {
        val init = byteArrayOf(0x1B, 0x40)                       // reinicia la impresora
        val feedAndCut = byteArrayOf(0x1B, 0x64, 4, 0x1D, 0x56, 1) // avanza 4 renglones y corta (si tiene cuchilla)
        val top = header?.let { byteArrayOf(0x1B, 0x61, 1) + it + byteArrayOf(0x1B, 0x61, 0) } ?: ByteArray(0)
        var body = text(t, width, strings)
        if (header != null && nameInHeader) body = body.substringAfter('\n')
        return init + top + body.toByteArray(Charsets.US_ASCII) + feedAndCut
    }
}
