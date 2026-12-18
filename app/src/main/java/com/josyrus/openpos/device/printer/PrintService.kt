package com.josyrus.openpos.device.printer

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.domain.model.CartLine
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
