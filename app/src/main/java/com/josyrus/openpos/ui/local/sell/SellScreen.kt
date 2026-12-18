package com.josyrus.openpos.ui.local.sell

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.ToastHost
import com.josyrus.openpos.ui.local.components.rememberPhoto
import com.josyrus.openpos.ui.scanner.BarcodeScan
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface
import com.josyrus.openpos.ui.theme.PosText
import com.journeyapps.barcodescanner.ScanContract

/** Vender: arriba ver el ticket y cobrar; abajo los productos (cuadros o lista), con filtro, búsqueda y escáner. */
@Composable
fun SellScreen(user: LocalUser) {
    val vm = appViewModel { SellViewModel(user, it.products, it.sales, it.settings, it.printerSettings, it.printing, it.beeper, it.strings) }
    var searching by remember { mutableStateOf(false) }
    var showTicket by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<LocalProduct?>(null) } // el que se mantuvo presionado
    val products = remember(vm.query, vm.category) { vm.shown() }
    val inCart = vm.inCart
    val scanPrompt = stringResource(R.string.scanner_point_at_barcode)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let(vm::onScanned) }

    vm.weighing?.let { p ->
        QuantityDialog("${p.title} · ${Money.format(p.priceCents)}/kg", "1", true, onDismiss = { vm.weighing = null }) { q -> vm.addWeighed(p, q) }
    }
    detail?.let { p ->
        ProductSheet(p, rememberPhoto(p, vm::photo), onDismiss = { detail = null }) { q -> vm.addFromDetail(p, q); detail = null }
    }
    vm.editing?.let { i ->
        val line = vm.cart[i]
        QuantityDialog(line.title, formatQty(line.qty), line.byWeight, onDismiss = { vm.editing = null }, onRemove = { vm.remove(i) }) { q -> vm.setQty(i, q) }
    }
    if (vm.paying) PayDialog(vm.total, onDismiss = { vm.paying = false }, onPaid = vm::pay)
    vm.done?.let { t -> SaleDoneDialog(t, vm.canPrint, vm.printingTicket, vm.printError, onPrint = vm::printTicket, onDismiss = vm::closeDone) }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().imePadding()) {
        // Arriba lo que más se toca: ver el ticket y cobrar, grandes.
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val count = vm.count
            OutlinedButton(onClick = { showTicket = !showTicket }, Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(8.dp)) {
                Text(if (showTicket) stringResource(R.string.common_show_products) else stringResource(R.string.common_ticket, count), fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Button(onClick = { vm.paying = true }, enabled = vm.cart.isNotEmpty(), modifier = Modifier.weight(1.4f).height(64.dp),
                shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.sell_charge_caps), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(Money.format(vm.total), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (showTicket) {
            Panel(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
                Column {
                    if (vm.cart.isEmpty()) Text(stringResource(R.string.sell_empty_ticket_hint), color = PosMuted, modifier = Modifier.padding(12.dp))
                    else Text(stringResource(R.string.sell_line_hint), color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    LazyColumn {
                        items(vm.cart.size) { i ->
                            val l = vm.cart[i]
                            Row(Modifier.fillMaxWidth().clickable { vm.editing = i }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.title, fontWeight = FontWeight.Bold)
                                    Text("${formatQty(l.qty)} ${stringResource(l.unit)} × ${Money.format(l.priceCents)}", color = PosMuted, fontSize = 13.sp)
                                }
                                Text(Money.format(l.totalCents), fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = PosBorder)
                        }
                    }
                }
            }
        } else {
            // Filtro de categoría, escanear y buscar en una sola fila.
            // Alto fijo: al buscar, la barra no crece ni empuja los productos.
            Row(Modifier.fillMaxWidth().height(60.dp).background(PosSurface).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (searching) {
                    OutlinedTextField(vm.query, vm::onQuery, Modifier.weight(1f), singleLine = true,
                        placeholder = { Text(stringResource(R.string.sell_name_or_code)) }, shape = RoundedCornerShape(6.dp))
                    TextButton(onClick = { vm.onQuery(""); searching = false }) { Text(stringResource(R.string.sell_close)) }
                } else {
                    var open by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        TextButton(onClick = { open = true }, Modifier.fillMaxWidth()) {
                            Text((vm.category.ifEmpty { stringResource(R.string.sell_all_products) }) + "  ▾", Modifier.weight(1f), color = PosText, fontSize = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(open, onDismissRequest = { open = false }) {
                            (listOf("") + vm.categories).forEach { c ->
                                DropdownMenuItem(text = { Text(c.ifEmpty { stringResource(R.string.sell_all_products) }) }, onClick = { vm.category = c; open = false })
                            }
                        }
                    }
                    TextButton(onClick = { scanner.launch(BarcodeScan.product(beep = true, scanPrompt)) }) { Text(stringResource(R.string.common_scan), fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { searching = true }) { Text(stringResource(R.string.common_search), fontWeight = FontWeight.Bold) }
                }
            }
            HorizontalDivider(color = PosBorder)
            if (products.isEmpty()) Text(if (vm.query.isBlank() && vm.category.isEmpty()) stringResource(R.string.sell_no_products_yet) else stringResource(R.string.sell_no_products_match),
                color = PosMuted, modifier = Modifier.padding(16.dp))
            // La búsqueda se queda al agregar: se pueden agregar varios. Mantener presionado: ver todo del producto.
            if (vm.asList) LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(products, key = { it.id }) { p -> ProductRow(p, rememberPhoto(p, vm::photo), inCart[p.id], { vm.add(p) }) { detail = p } }
            } else LazyVerticalGrid(GridCells.Adaptive(108.dp), Modifier.weight(1f), contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(products, key = { it.id }) { p -> ProductTile(p, rememberPhoto(p, vm::photo), inCart[p.id], { vm.add(p) }) { detail = p } }
            }
        }
    }
    ToastHost(vm.message, onGone = { vm.message = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}
