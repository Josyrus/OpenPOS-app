package com.josyrus.openpos.ui.local.sell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.SaleRecord
import com.josyrus.openpos.domain.model.Ticket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** La venta recién guardada y su ticket en papel: lo mismo en Ventas, Mesas y Registros. */
class TicketPrinting(private val settings: SettingsRepository, private val printerSettings: PrinterSettings, private val printing: PrintService) {
    var done by mutableStateOf<Ticket?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    val canPrint get() = printerSettings.receiptPrinter.isNotEmpty()

    fun show(s: SaleRecord, customer: Customer? = null) {
        error = null
        done = ticketOf(s, customer)
    }
    fun ticketOf(s: SaleRecord, customer: Customer? = null) =
        Ticket(settings.storeName, s.id, s.date, s.seller, s.lines, s.payment.receivedCents, s.payment, customer?.let { "${it.name} (${it.number})" } ?: s.customer,
            customer?.rfc.orEmpty(), s.voucher, settings.get("contact"), settings.get("ticket_footer"))
    fun close() { done = null }

    fun print(scope: CoroutineScope) {
        val t = done ?: return
        busy = true
        scope.launch {
            error = printing.printReceipt(t)
            busy = false
            if (error == null) done = null
        }
    }
}
