package com.example.escanerpos.ui.printers

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.R
import com.example.escanerpos.device.printer.Device
import com.example.escanerpos.domain.print.PrinterModels
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.components.Pick
import com.example.escanerpos.ui.components.SizeChoice
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted
import com.example.escanerpos.ui.theme.PosSurface

/** Impresoras: pestañas de recibos y de etiquetas, cada una con su impresora y su papel. En los dos modos. */
@Composable
fun PrinterTabs() {
    val vm = appViewModel { PrintersViewModel(it.bluetooth, it.printerSettings, it.printing) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), vm::onPermission)
    Panel(Modifier.fillMaxWidth()) {
        Column {
            TabRow(selectedTabIndex = tab, containerColor = PosSurface, contentColor = PosGreenDark) {
                listOf("Recibos" to R.drawable.ic_receipt, "Etiquetas" to R.drawable.ic_tag).forEachIndexed { i, (label, icon) ->
                    Tab(tab == i, { tab = i }, text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) },
                        icon = { Icon(painterResource(icon), contentDescription = null) },
                        selectedContentColor = PosGreenDark, unselectedContentColor = PosMuted)
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Empareja la impresora en Ajustes → Bluetooth del teléfono y elígela aquí.", color = PosMuted, fontSize = 13.sp)
                if (!vm.hasPermission) OutlinedButton(onClick = { vm.permission?.let { askBluetooth.launch(it) } }) { Text("Permitir Bluetooth") }
                else if (vm.paired.isEmpty()) Text("No hay dispositivos emparejados (o el Bluetooth está apagado).", color = PosError, fontSize = 13.sp)
                // Solo impresoras; las que se anuncian mal (algunas baratas) salen con "Mostrar todos".
                var showAll by rememberSaveable { mutableStateOf(false) }
                val shown = vm.shown(showAll)
                if (tab == 0) ReceiptPrinter(vm, shown) else LabelPrinter(vm, shown)
                if (vm.printerCount in 1 until vm.paired.size) TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "Mostrar solo impresoras" else "¿No aparece? Mostrar todos los dispositivos (${vm.paired.size})")
                }
            }
        }
    }
}

@Composable
private fun ReceiptPrinter(vm: PrintersViewModel, paired: List<Device>) {
    paired.forEach { d -> Pick(d.address == vm.receiptPrinter, d.name, if (d.isPrinter) null else "No se anuncia como impresora") {
        vm.selectReceiptPrinter(d.address)
    } }
    SizeChoice("Ancho del rollo", listOf("58" to "58 mm", "80" to "80 mm"), vm.paperMm, "Ancho del rollo en mm (40 a 112)",
        valid = { it.toIntOrNull() in 40..112 }, onPick = vm::setPaper)
    OutlinedButton(enabled = vm.receiptPrinter.isNotEmpty(), onClick = vm::printTestReceipt) { Text("Imprimir recibo de prueba") }
    vm.receiptStatus?.let { Text(it, color = PosMuted, fontSize = 13.sp) }
}

@Composable
private fun LabelPrinter(vm: PrintersViewModel, paired: List<Device>) {
    val kind = vm.labelKind
    Pick(vm.labelPrinter.isEmpty(), "La misma de los recibos") { vm.selectLabelPrinter("") }
    paired.forEach { d -> Pick(d.address == vm.labelPrinter, d.name, if (d.isPrinter) null else "No se anuncia como impresora") {
        vm.selectLabelPrinter(d.address)
    } }
    Text("Tipo", color = PosMuted, modifier = Modifier.padding(top = 8.dp))
    Pick(kind != "m110", "Térmica de recibos (ESC/POS)", "Etiqueta en el rollo continuo") { vm.changeLabelKind("") }
    Pick(kind == "m110", "Phomemo M110 / M120 / M220", "Etiquetas adheribles con separación") { vm.changeLabelKind("m110") }
    if (kind == "m110") SizeChoice("Tamaño de la etiqueta",
        listOf("30x20", "40x30", "50x30", "50x50").map { it to it.replace("x", " × ") + " mm" }, vm.labelSize,
        "Ancho x alto en mm, por ejemplo 40x25 (ancho 10 a 50)", valid = { PrinterModels.labelSize(it) != null }, onPick = vm::changeLabelSize)
    LabelPrintRow("Etiqueta de prueba", "$12.50", "7501234567890", refreshKey = "${vm.labelPrinter}$kind${vm.labelSize}${vm.receiptPrinter}")
}
