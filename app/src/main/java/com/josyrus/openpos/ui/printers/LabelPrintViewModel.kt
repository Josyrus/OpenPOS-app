package com.josyrus.openpos.ui.printers

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import kotlinx.coroutines.launch

/** Imprimir la etiqueta de un producto, con número de copias. */
class LabelPrintViewModel(private val printing: PrintService, private val settings: PrinterSettings, private val strings: AppStrings) : ViewModel() {
    var copies by mutableStateOf("1")
        private set
    var status by mutableStateOf<String?>(null)
        private set

    /** Vacía si falta elegir impresora. Se vuelve a leer cuando cambia la configuración. */
    fun printer() = settings.effectiveLabelPrinter

    fun onCopies(v: String) { copies = v.filter(Char::isDigit).take(2) }
    fun canPrint(barcode: String) = barcode.isNotBlank() && (copies.toIntOrNull() ?: 0) > 0

    fun print(title: String, price: String, barcode: String) {
        status = strings(R.string.common_printing)
        viewModelScope.launch { status = printing.printLabel(title, price, barcode, copies.toInt()) ?: strings(R.string.printers_label_sent) }
    }
}
