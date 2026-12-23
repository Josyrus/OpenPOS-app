package com.josyrus.openpos.device.printer

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Order
import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.model.Ticket
import com.josyrus.openpos.domain.print.Label
import com.josyrus.openpos.domain.print.M110
import com.josyrus.openpos.domain.print.PrinterModels
import com.josyrus.openpos.domain.print.Receipt

/** Arma cada impresión (ticket o etiqueta) para la impresora elegida y la manda. null = se imprimió; si no, el motivo. */
class PrintService(private val printer: BluetoothPrinter, private val printerSettings: PrinterSettings,
                   private val settings: SettingsRepository, private val header: ReceiptHeaderRenderer,
                   private val strings: AppStrings) {

    /** Ticket con el logo de la tienda (si hay), arriba o en la esquina según Tienda. */
    suspend fun printReceipt(t: Ticket): String? {
        val width = printerSettings.receiptChars
        return printer.print(printerSettings.receiptPrinter, Receipt.escPos(t, width, strings, header.render(width), printerSettings.logoInCorner))
    }

    /** Comanda a cocina por la impresora de tickets (el teléfono no tiene otra). */
    suspend fun printKitchenOrder(table: String, waiter: String, date: String, lines: List<TableLine>): String? =
        printer.print(printerSettings.receiptPrinter, Receipt.escPos(Receipt.kitchen(table, waiter, date, lines, printerSettings.receiptChars, strings)))

    suspend fun printOrder(o: Order): String? = printer.print(printerSettings.receiptPrinter,
        Receipt.escPos(Receipt.order(settings.storeName, settings.get("contact"), o, printerSettings.receiptChars, strings)))

    /** Vales de despensa, cada uno con su código de barras para escanearlo al cobrar. */
    suspend fun printVouchers(list: List<Voucher>): String? = printer.print(printerSettings.receiptPrinter, list.fold(ByteArray(0)) { all, v ->
        all + Label.escPos(settings.storeName, strings(R.string.vouchers_one) + " " + if (v.percent) "${formatQty(v.value / 100.0)}%" else Money.format(v.value),
            v.code, printerSettings.receiptChars)
    })

    /** El QR del menú para poner en la mesa y, si se configuró, el del wifi de clientes. */
    suspend fun printTableQr(table: String, url: String): String? {
        val ssid = settings.get("wifi_ssid")
        val center = byteArrayOf(0x1B, 0x40, 0x1B, 0x61, 1)
        fun text(s: String) = (Receipt.plain(s) + "\n").toByteArray(Charsets.US_ASCII)
        var bytes = center + text(settings.storeName) + text(table)
        if (ssid.isNotEmpty()) bytes += text("1. Wifi: $ssid") + QrCode.escPos(QrCode.wifi(ssid, settings.get("wifi_password")))
        bytes += text((if (ssid.isNotEmpty()) "2. " else "") + strings(R.string.waiter_menu)) + QrCode.escPos(url)
        return printer.print(printerSettings.receiptPrinter, bytes + byteArrayOf(0x1B, 0x64, 4, 0x1D, 0x56, 1))
    }

    suspend fun printTestReceipt(): String? = printReceipt(
        Ticket(settings.storeName, 0, strings(R.string.printer_test), "-", listOf(CartLine(0, strings(R.string.printer_print_test), 100, false, 1.0)), 100))

    suspend fun printLabel(title: String, price: String, barcode: String, copies: Int): String? {
        val bytes = if (printerSettings.labelKind == "m110") {
            val (w, h) = PrinterModels.labelSize(printerSettings.labelSize) ?: (40 to 30)
            M110.job(LabelImage.raster(title, price, barcode, w, h), copies)
        } else Label.escPos(title, price, barcode, printerSettings.receiptChars, copies)
        return printer.print(printerSettings.effectiveLabelPrinter, bytes)
    }
}
