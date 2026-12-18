package com.josyrus.openpos.ui.printers

import androidx.compose.ui.res.stringResource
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
import com.josyrus.openpos.R
import com.josyrus.openpos.device.printer.Device
import com.josyrus.openpos.domain.print.PrinterModels
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.Pick
import com.josyrus.openpos.ui.components.SizeChoice
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface

/** Impresoras: pestañas de recibos y de etiquetas, cada una con su impresora y su papel. En los dos modos. */
@Composable
fun PrinterTabs() {
    val vm = appViewModel { PrintersViewModel(it.bluetooth, it.printerSettings, it.printing, it.strings) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), vm::onPermission)
    Panel(Modifier.fillMaxWidth()) {
        Column {
            TabRow(selectedTabIndex = tab, containerColor = PosSurface, contentColor = PosGreenDark) {
                listOf(stringResource(R.string.printers_receipts) to R.drawable.ic_receipt, stringResource(R.string.printers_labels) to R.drawable.ic_tag).forEachIndexed { i, (label, icon) ->
                    Tab(tab == i, { tab = i }, text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) },
                        icon = { Icon(painterResource(icon), contentDescription = null) },
                        selectedContentColor = PosGreenDark, unselectedContentColor = PosMuted)
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.printers_pair_hint), color = PosMuted, fontSize = 13.sp)
                if (!vm.hasPermission) OutlinedButton(onClick = { vm.permission?.let { askBluetooth.launch(it) } }) { Text(stringResource(R.string.printers_allow_bluetooth)) }
                else if (vm.paired.isEmpty()) Text(stringResource(R.string.printers_no_paired_devices), color = PosError, fontSize = 13.sp)
                // Solo impresoras; las que se anuncian mal (algunas baratas) salen con "Mostrar todos".
                var showAll by rememberSaveable { mutableStateOf(false) }
                val shown = vm.shown(showAll)
                if (tab == 0) ReceiptPrinter(vm, shown) else LabelPrinter(vm, shown)
                if (vm.printerCount in 1 until vm.paired.size) TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) stringResource(R.string.printers_show_only_printers) else stringResource(R.string.printers_show_all, vm.paired.size))
                }
            }
        }
    }
}

@Composable
private fun ReceiptPrinter(vm: PrintersViewModel, paired: List<Device>) {
    paired.forEach { d -> Pick(d.address == vm.receiptPrinter, d.name, if (d.isPrinter) null else stringResource(R.string.printers_not_a_printer)) {
        vm.selectReceiptPrinter(d.address)
    } }
    SizeChoice(stringResource(R.string.printers_roll_width), listOf("58" to "58 mm", "80" to "80 mm"), vm.paperMm, stringResource(R.string.printers_roll_width_hint),
        valid = { it.toIntOrNull() in 40..112 }, onPick = vm::setPaper)
    OutlinedButton(enabled = vm.receiptPrinter.isNotEmpty(), onClick = vm::printTestReceipt) { Text(stringResource(R.string.printers_print_test_receipt)) }
    vm.receiptStatus?.let { Text(it, color = PosMuted, fontSize = 13.sp) }
}

@Composable
private fun LabelPrinter(vm: PrintersViewModel, paired: List<Device>) {
    val kind = vm.labelKind
    Pick(vm.labelPrinter.isEmpty(), stringResource(R.string.printers_same_as_receipts)) { vm.selectLabelPrinter("") }
    paired.forEach { d -> Pick(d.address == vm.labelPrinter, d.name, if (d.isPrinter) null else stringResource(R.string.printers_not_a_printer)) {
        vm.selectLabelPrinter(d.address)
    } }
    Text(stringResource(R.string.printers_type), color = PosMuted, modifier = Modifier.padding(top = 8.dp))
    Pick(kind != "m110", stringResource(R.string.printers_kind_escpos), stringResource(R.string.printers_kind_continuous)) { vm.changeLabelKind("") }
    Pick(kind == "m110", "Phomemo M110 / M120 / M220", stringResource(R.string.printers_kind_gap)) { vm.changeLabelKind("m110") }
    if (kind == "m110") SizeChoice(stringResource(R.string.printers_label_size),
        listOf("30x20", "40x30", "50x30", "50x50").map { it to it.replace("x", " × ") + " mm" }, vm.labelSize,
        stringResource(R.string.printers_label_size_hint), valid = { PrinterModels.labelSize(it) != null }, onPick = vm::changeLabelSize)
    LabelPrintRow(stringResource(R.string.printers_test_label), "$12.50", "7501234567890", refreshKey = "${vm.labelPrinter}$kind${vm.labelSize}${vm.receiptPrinter}")
}
