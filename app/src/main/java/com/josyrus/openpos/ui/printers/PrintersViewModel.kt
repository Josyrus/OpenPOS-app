package com.josyrus.openpos.ui.printers

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.device.printer.BluetoothPrinter
import com.josyrus.openpos.device.printer.Device
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import kotlinx.coroutines.launch

/** Elegir impresora de recibos y de etiquetas, el papel, e imprimir pruebas. */
class PrintersViewModel(private val bluetooth: BluetoothPrinter, private val settings: PrinterSettings,
                        private val printing: PrintService, private val strings: AppStrings) : ViewModel() {
    val permission get() = bluetooth.permission
    var hasPermission by mutableStateOf(bluetooth.hasPermission())
        private set
    var paired by mutableStateOf(bluetooth.paired())
        private set

    fun onPermission(granted: Boolean) { hasPermission = granted; paired = bluetooth.paired() }

    // --- Recibos
    var receiptPrinter by mutableStateOf(settings.receiptPrinter)
        private set
    var paperMm by mutableStateOf(settings.paperMm)
        private set
    var receiptStatus by mutableStateOf<String?>(null)
        private set

    fun selectReceiptPrinter(address: String) { receiptPrinter = address; settings.receiptPrinter = address }
    fun setPaper(mm: String) { paperMm = mm; settings.paperMm = mm }
    fun printTestReceipt() {
        receiptStatus = strings(R.string.common_printing)
        viewModelScope.launch { receiptStatus = printing.printTestReceipt() ?: strings(R.string.printers_print_sent) }
    }

    // --- Etiquetas
    var labelPrinter by mutableStateOf(settings.labelPrinter)
        private set
    var labelKind by mutableStateOf(settings.labelKind)
        private set
    var labelSize by mutableStateOf(settings.labelSize)
        private set

    fun selectLabelPrinter(address: String) { labelPrinter = address; settings.labelPrinter = address }
    fun changeLabelKind(kind: String) { labelKind = kind; settings.labelKind = kind }
    fun changeLabelSize(size: String) { labelSize = size; settings.labelSize = size }

    /** Solo impresoras; las que se anuncian mal (algunas baratas) salen con "Mostrar todos". */
    fun shown(showAll: Boolean): List<Device> {
        val printers = paired.filter { it.isPrinter }
        return if (showAll || printers.isEmpty()) paired else printers
    }
    val printerCount get() = paired.count { it.isPrinter }
}
