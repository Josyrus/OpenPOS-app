package com.josyrus.openpos.ui.printers

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.theme.PosMuted

/** Botón "Imprimir etiqueta" con número de copias; avisa si falta elegir impresora. */
@Composable
fun LabelPrintRow(title: String, price: String, barcode: String, enabled: Boolean = true, refreshKey: String = "") {
    val vm = appViewModel { LabelPrintViewModel(it.printing, it.printerSettings, it.strings) }
    val printer = remember(refreshKey) { vm.printer() }
    if (printer.isEmpty()) {
        Text(stringResource(R.string.printers_choose_label_printer), color = PosMuted, fontSize = 13.sp)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(vm.copies, vm::onCopies, stringResource(R.string.printers_copies), KeyboardType.Number, modifier = Modifier.width(96.dp))
        OutlinedButton(enabled = enabled && vm.canPrint(barcode), shape = RoundedCornerShape(6.dp),
            modifier = Modifier.weight(1f), onClick = { vm.print(title, price, barcode) }) { Text(stringResource(R.string.printers_print_label)) }
    }
    vm.status?.let { Text(it, color = PosMuted, fontSize = 13.sp) }
}
