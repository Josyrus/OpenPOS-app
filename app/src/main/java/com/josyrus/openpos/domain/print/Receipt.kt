package com.josyrus.openpos.domain.print

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.Order
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.model.Ticket
import java.text.Normalizer

/** Ticket en ESC/POS, el lenguaje de casi todas las impresoras térmicas Bluetooth. [width]: 32 (58 mm) o 48 (80 mm). */
object Receipt {
    // Muchas impresoras baratas no traen tabla con acentos: "Jamón" sale como "Jamon" en vez de basura.
    private fun ascii(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        .replace('ñ', 'n').replace('Ñ', 'N').filter { it.code in 32..126 }

    private fun row(left: String, right: String, width: Int, clean: (String) -> String = { ascii(it) }): String {
        val l = clean(left).take(width - right.length - 1)
        return l + " ".repeat(width - l.length - right.length) + right
    }

    /** [strings]: etiquetas en el idioma de la app (sin acentos al imprimir, como el resto). [accents]: para compartirlo, con el texto tal cual. */
    fun text(t: Ticket, width: Int, strings: AppStrings, accents: Boolean = false): String = buildString {
        fun ascii(s: String) = if (accents) s.filterNot(Char::isISOControl) else Receipt.ascii(s)
        fun row(left: String, right: String, width: Int) = Receipt.row(left, right, width, ::ascii)
        appendLine(ascii(t.store).take(width))
        appendLine(ascii(strings(R.string.receipt_sale, t.saleId, t.date)).take(width))
        appendLine(ascii(strings(R.string.receipt_served_by, t.seller)).take(width))
        t.contact.lines().filter { it.isNotBlank() }.forEach { appendLine(ascii(it).take(width)) }
        if (t.customer.isNotEmpty()) appendLine(ascii(strings(R.string.receipt_customer, t.customer)).take(width))
        if (t.rfc.isNotEmpty()) appendLine("RFC: ${ascii(t.rfc)}".take(width))
        appendLine("-".repeat(width))
        for (l in t.lines) {
            appendLine(ascii(l.title).take(width))
            appendLine(row("  ${formatQty(l.qty)} ${strings(l.unit)} x ${Money.format(l.priceCents)}", Money.format(l.grossCents), width))
            if (l.discountCents > 0) appendLine(row("  " + strings(R.string.receipt_discount), Money.format(-l.discountCents), width))
        }
        appendLine("-".repeat(width))
        appendLine(row(strings(R.string.receipt_total), Money.format(t.totalCents), width))
        if (t.voucher.isNotEmpty()) appendLine(row(strings(R.string.receipt_voucher), t.voucher, width))
        with(t.payment) {
            listOf(R.string.pay_card to cardCents, R.string.pay_transfer to transferCents, R.string.pay_vales to valeCents).forEach { (label, cents) ->
                if (cents > 0) appendLine(row(strings(label), Money.format(cents), width))
            }
            if (cashPart(t.totalCents) > 0 || method == Payment.CASH) {
                appendLine(row(strings(R.string.receipt_cash), Money.format(receivedCents), width))
                appendLine(row(strings(R.string.receipt_change), Money.format(t.changeCents), width))
            }
        }
        appendLine()
        t.footer.lines().filter { it.isNotBlank() }.ifEmpty { listOf(strings(R.string.receipt_thanks)) }.forEach { l -> wrap(ascii(l), width).forEach(::appendLine) }
    }

    /** Parte un texto largo en renglones, sin cortar palabras (salvo las que no caben). */
    private fun wrap(s: String, width: Int): List<String> = s.split(' ').fold(listOf("")) { rows, word ->
        val last = rows.last()
        if (last.isEmpty()) rows.dropLast(1) + word.chunked(width).ifEmpty { listOf("") }
        else if (last.length + 1 + word.length <= width) rows.dropLast(1) + "$last $word" else rows + word.chunked(width)
    }

    /** Pedido o cotización (si hay precios por acordar) para el cliente; no es comprobante de pago. */
    fun order(store: String, contact: String, o: Order, width: Int, strings: AppStrings): String = buildString {
        appendLine(ascii(store).take(width))
        contact.lines().filter { it.isNotBlank() }.forEach { appendLine(ascii(it).take(width)) }
        appendLine(ascii(strings(if (o.isQuote) R.string.orders_print_quote else R.string.orders_print_order, o.id)).take(width))
        appendLine(o.date.take(width))
        appendLine(ascii("${o.customer}  ${o.phone}").take(width))
        appendLine("-".repeat(width))
        for (i in o.items) {
            appendLine(ascii(i.title).take(width))
            if (i.details.isNotEmpty()) wrap(ascii(i.details), width - 2).forEach { appendLine("  $it") }
            appendLine(row("  ${formatQty(i.qty)} x ${if (i.pricePending) "?" else Money.format(i.priceCents)}",
                if (i.pricePending) ascii(strings(R.string.orders_to_agree)).take(width / 2) else Money.format(i.toCart().totalCents), width))
        }
        appendLine("-".repeat(width))
        appendLine(row(strings(R.string.receipt_total), Money.format(o.totalCents), width))
        wrap(ascii(strings(R.string.orders_print_note)), width).forEach(::appendLine)
    }

    /** Comanda para cocina, como la del POS: mesa, quién la atiende y los platillos con su nota; sin precios. */
    fun kitchen(table: String, waiter: String, date: String, lines: List<TableLine>, width: Int, strings: AppStrings): String = buildString {
        appendLine(ascii(strings(R.string.tables_kitchen_order, table)).take(width))
        appendLine(ascii("$date  $waiter").take(width))
        appendLine("-".repeat(width))
        for (l in lines) {
            appendLine(ascii("${l.qty} x ${l.title}").take(width))
            if (l.note.isNotEmpty()) appendLine(ascii("   ${l.note}").take(width))
        }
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

    /** Texto suelto (la comanda) listo para la impresora. */
    fun escPos(text: String): ByteArray = byteArrayOf(0x1B, 0x40) + text.toByteArray(Charsets.US_ASCII) + byteArrayOf(0x1B, 0x64, 4, 0x1D, 0x56, 1)
}
