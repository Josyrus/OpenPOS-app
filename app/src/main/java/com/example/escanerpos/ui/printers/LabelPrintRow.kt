package com.example.escanerpos.ui.printers

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.theme.PosMuted

/** Botón "Imprimir etiqueta" con número de copias; avisa si falta elegir impresora. */
@Composable
fun LabelPrintRow(title: String, price: String, barcode: String, enabled: Boolean = true, refreshKey: String = "") {
    val vm = appViewModel { LabelPrintViewModel(it.printing, it.printerSettings) }
    val printer = remember(refreshKey) { vm.printer() }
    if (printer.isEmpty()) {
        Text("Para imprimir etiquetas, elige una impresora en Ajustes → Impresoras.", color = PosMuted, fontSize = 13.sp)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(vm.copies, vm::onCopies, "Copias", KeyboardType.Number, modifier = Modifier.width(96.dp))
        OutlinedButton(enabled = enabled && vm.canPrint(barcode), shape = RoundedCornerShape(6.dp),
            modifier = Modifier.weight(1f), onClick = { vm.print(title, price, barcode) }) { Text("Imprimir etiqueta") }
    }
    vm.status?.let { Text(it, color = PosMuted, fontSize = 13.sp) }
}
