package com.josyrus.openpos.ui.pc.scan

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.pc.formatPcQty
import com.josyrus.openpos.ui.camera.rememberCameraCapture
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.components.ToastHost
import com.josyrus.openpos.ui.scanner.BarcodeScan
import com.journeyapps.barcodescanner.ScanContract
import com.josyrus.openpos.ui.theme.PosAlt
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface

/** Escáner del comercio: modos, el ticket abierto en la PC, búsqueda manual y el botón de escanear. */

@Composable
fun ScanScreen(api: PosApi, userName: String, onLoggedOut: () -> Unit) {
    val vm = appViewModel { ScanViewModel(api, it.beeper, onLoggedOut, it.strings) }
    var photoCode by rememberSaveable { mutableStateOf<String?>(null) } // sobrevive si Android recrea la app al volver de la cámara

    // ZXing: cámara propia, sin Google Play services. Pide el permiso de cámara la primera vez.
    val scanPrompt = stringResource(R.string.scanner_point_at_barcode)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result -> result.contents?.let { vm.onCode(it) } }
    val takePhoto = rememberCameraCapture("producto.jpg", onResult = { saved, file ->
        val code = photoCode
        photoCode = null
        if (code != null && saved) vm.uploadPhoto(code, file)
    }, onDenied = { if (photoCode != null) { vm.cameraDenied(); photoCode = null } })

    vm.product?.takeIf { vm.mode == ScanMode.Edit }?.let { p ->
        EditProductDialog(p, vm.busy, onDismiss = { vm.product = null }, onPhoto = { vm.product = null; photoCode = p.code; takePhoto() }) { title, price, category, active ->
            vm.saveEdit(p, title, price, category, active)
        }
    }
    vm.product?.takeIf { vm.mode != ScanMode.Edit }?.let { p ->
        ActionDialog(vm.mode, p, onDismiss = { vm.product = null }) { qty, reason, sale -> vm.confirmAction(p, qty, reason, sale) }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(userName, fontWeight = FontWeight.Bold)
                    Text(vm.serverLabel, color = PosMuted, fontSize = 13.sp)
                }
            }

            if (vm.pcOffline) {
                Box(Modifier.fillMaxWidth().background(PosError, RoundedCornerShape(8.dp)).padding(16.dp)) {
                    Column {
                        Text(stringResource(R.string.scan_pos_offline), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.scan_open_openpos_hint, vm.ip),
                            color = Color.White, fontSize = 14.sp)
                    }
                }
            } else if (vm.notAtWorkstation) {
                Box(Modifier.fillMaxWidth().background(PosError, RoundedCornerShape(8.dp)).padding(16.dp)) {
                    Column {
                        Text(stringResource(R.string.scan_not_at_workstation), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.scan_sign_in_hint, userName), color = Color.White, fontSize = 14.sp)
                    }
                }
            }

            // Qué hace el siguiente código: como las secciones de la barra lateral del POS. Desliza si no caben.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.modes.forEach { m ->
                    val padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    if (m == vm.mode) Button(onClick = {}, shape = RoundedCornerShape(18.dp), contentPadding = padding,
                        colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(stringResource(m.label), fontSize = 14.sp, maxLines = 1) }
                    else OutlinedButton(onClick = { vm.mode = m }, shape = RoundedCornerShape(18.dp), contentPadding = padding) {
                        Text(stringResource(m.label), fontSize = 14.sp, maxLines = 1)
                    }
                }
            }

            // El mismo ticket que está abierto en Ventas de la PC.
            Panel(Modifier.weight(1f).fillMaxWidth()) {
                Column {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.scan_ticket), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(Money.formatPesos(vm.ticket.total), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
                    }
                    HorizontalDivider(color = PosBorder)
                    if (vm.ticket.lines.isEmpty()) Text(if (vm.mode == ScanMode.Sell) stringResource(R.string.scan_ticket_empty) + stringResource(vm.mode.hint) else stringResource(vm.mode.hint),
                        color = PosMuted, modifier = Modifier.padding(16.dp))
                    LazyColumn {
                        itemsIndexed(vm.ticket.lines) { i, l ->
                            Row(
                                Modifier.fillMaxWidth().background(if (i % 2 == 1) PosAlt else PosSurface)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.title, fontWeight = FontWeight.Bold)
                                    Text(if (l.byWeight) "${formatPcQty(l.qty)} g" else "${formatPcQty(l.qty)} ${stringResource(R.string.unit_pieces)}", fontSize = 13.sp, color = PosMuted)
                                }
                                Text(Money.formatPesos(l.total), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (vm.suggestions.isNotEmpty()) Panel(Modifier.fillMaxWidth()) {
                Column {
                    vm.suggestions.forEach { (code, label, thumb) ->
                        Row(Modifier.fillMaxWidth().clickable { vm.pickSuggestion(code) }.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Thumb(thumb)
                            Text(label, Modifier.weight(1f))
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = vm.manualCode,
                    onValueChange = vm::onManualCode,
                    placeholder = { Text(stringResource(R.string.scan_search_product_or_code)) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    // Enviar = código tal cual; si no es código, la primera sugerencia.
                    keyboardActions = KeyboardActions(onSend = { vm.submit() }),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { vm.submit() },
                    enabled = vm.manualCode.isNotBlank() && !vm.busy && !vm.pcOffline,
                    shape = RoundedCornerShape(6.dp),
                ) { Text(if (vm.mode == ScanMode.Sell) stringResource(R.string.common_add) else stringResource(R.string.common_search)) }
            }
        }

        // Botón tipo píldora sobre la barra de navegación del sistema (gestos o 3 botones), sin tocarla.
        Button(
            onClick = { // un toque = un código
                scanner.launch(BarcodeScan.product(beep = false, scanPrompt)) // el pitido lo da la respuesta del POS
            },
            enabled = !vm.busy && !vm.notAtWorkstation && !vm.pcOffline,
            shape = RoundedCornerShape(32.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosGreen),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
            modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().height(64.dp),
        ) { Text(if (vm.busy) stringResource(R.string.scan_sending) else stringResource(R.string.scan_scan_button), fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    }
    ToastHost(vm.toast, onGone = { vm.toast = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}
