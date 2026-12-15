package com.example.escanerpos.ui.printers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.escanerpos.device.printer.PrintService
import com.example.escanerpos.device.printer.PrinterSettings
import kotlinx.coroutines.launch

/** Imprimir la etiqueta de un producto, con número de copias. */
class LabelPrintViewModel(private val printing: PrintService, private val settings: PrinterSettings) : ViewModel() {
    var copies by mutableStateOf("1")
        private set
    var status by mutableStateOf<String?>(null)
        private set

    /** Vacía si falta elegir impresora. Se vuelve a leer cuando cambia la configuración. */
    fun printer() = settings.effectiveLabelPrinter

    fun onCopies(v: String) { copies = v.filter(Char::isDigit).take(2) }
    fun canPrint(barcode: String) = barcode.isNotBlank() && (copies.toIntOrNull() ?: 0) > 0

    fun print(title: String, price: String, barcode: String) {
        status = "Imprimiendo…"
        viewModelScope.launch { status = printing.printLabel(title, price, barcode, copies.toInt()) ?: "Etiqueta enviada a la impresora" }
    }
}
