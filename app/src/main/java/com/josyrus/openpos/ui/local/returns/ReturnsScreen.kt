package com.josyrus.openpos.ui.local.returns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.ReturnRow
import com.josyrus.openpos.domain.Returns
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.store.rememberProductScanner
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.Kpi
import com.josyrus.openpos.ui.components.KpiRow
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PanelTitle
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.local.components.Period
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.local.sell.OpenDrawerDialog
import com.josyrus.openpos.ui.local.sell.payLabel
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface

/** Devoluciones: buscar la venta del ticket, marcar lo que regresa y reembolsar; abajo, el historial. */
@Composable
fun ReturnsScreen(user: LocalUser) {
    val vm = appViewModel { ReturnsViewModel(user, it.sales, it.products, it.promotions, it.settings, it.printing, it.telegram, it.cashCuts, it.strings) }
    val authorize = rememberAuthorizer(user)
    var finding by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf<List<ReturnRow>?>(null) }
    val action = stringResource(R.string.returns_register)
    val scan = rememberProductScanner(stringResource(R.string.scanner_point_at_barcode), beep = true, vm::onScanned)
    if (finding) SalePicker({ finding = false }) { finding = false; vm.search(it) }
    var opening by remember { mutableStateOf<List<ReturnRow>?>(null) }
    opening?.let { rows -> OpenDrawerDialog(user, { opening = null }) { opening = null; confirming = rows } }
    confirming?.let { rows ->
        PosDialog(action, { confirming = null }, action, kind = Kind.Danger, onConfirm = { confirming = null; authorize(Perm.RETURNS, "$action #${vm.sale?.id}") { vm.save(rows) } }) {
            rows.forEach { ListRow(it.title, "×${formatQty(it.qty)}", Money.format(it.refundCents)) }
            Text(stringResource(R.string.returns_refund, Money.format(rows.sumOf { it.refundCents })), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (rows.size > vm.lines.count { it.text.isNotBlank() }) Text(stringResource(R.string.returns_promo_hint), color = PosError)
        }
    }
    vm.done?.let { PosDialog(stringResource(R.string.returns_saved), { vm.done = null }) { Text(it, fontWeight = FontWeight.Bold) } }

    LazyColumn(Modifier.fillMaxSize().imePadding().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(vm.number, { vm.number = it.filter(Char::isDigit).take(12) }, stringResource(R.string.scan_sale_number), KeyboardType.Number, modifier = Modifier.weight(1f))
                PosButton(stringResource(R.string.common_search), Kind.Primary, enabled = vm.number.isNotEmpty()) { vm.search() }
                PosButton(stringResource(R.string.returns_sales), Kind.Plain) { finding = true }
            }
        }
        vm.sale?.let { s ->
            item {
                Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PanelTitle(stringResource(R.string.returns_sale_of, s.id, s.date.take(16), vm.daysSince))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.returns_mark), Modifier.weight(1f), color = PosMuted, fontSize = 13.sp)
                            PosButton(stringResource(R.string.common_scan), Kind.Plain, icon = R.drawable.ic_barcode, onClick = scan)
                        }
                        vm.lines.forEachIndexed { i, l ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(l.text.isNotEmpty(), { vm.toggleAll(i) }, enabled = l.left > 0)
                                Column(Modifier.weight(1f)) {
                                    Text(l.sold.title, fontWeight = FontWeight.Bold)
                                    Text(if (l.left > 0) stringResource(R.string.returns_left, formatQty(l.left), formatQty(l.sold.qty)) else stringResource(R.string.returns_none_left),
                                        color = PosMuted, fontSize = 13.sp)
                                }
                                if (l.text.isNotEmpty()) Field(l.text, { vm.mark(i, it) }, stringResource(if (l.byWeight) R.string.unit_kg else R.string.unit_pieces), KeyboardType.Decimal, modifier = Modifier.width(96.dp))
                            }
                        }
                        Chips(listOf(true, false), vm.defect, label = { stringResource(if (it) R.string.returns_defect else R.string.returns_policy) }) { vm.defect = it; if (it) vm.restock = false }
                        Text(if (vm.defect) stringResource(R.string.returns_defect_hint, Returns.DEFECT_DAYS) else if (vm.policyDays > 0) stringResource(R.string.returns_policy_hint, vm.policyDays)
                            else stringResource(R.string.returns_no_policy), color = PosMuted, fontSize = 13.sp)
                        Chips(listOf(false, true), vm.restock, label = { stringResource(if (it) R.string.returns_restock else R.string.returns_waste) }) { vm.restock = it }
                        Text(stringResource(R.string.returns_method), color = PosMuted, fontSize = 13.sp)
                        Chips(listOf(Payment.CASH, Payment.CARD, Payment.TRANSFER) + listOfNotNull(SaleRepository.STORE_VOUCHER.takeIf { vm.canVoucher }), vm.method,
                            label = { stringResource(payLabel(it)) }, wrap = true) { vm.method = it }
                        val reasons = listOf(R.string.returns_expired, R.string.returns_damaged, R.string.returns_charge_error).map { stringResource(it) }
                        Chips(reasons, vm.reason, label = { it }, wrap = true) { vm.reason = it }
                        Field(vm.reason, { vm.reason = it.take(200) }, stringResource(R.string.returns_reason))
                        vm.error?.let { Text(it, color = PosError) }
                        PosButton(action, Kind.Danger, Modifier.fillMaxWidth(), R.drawable.ic_receipt_refund) { vm.plan()?.let { if (vm.needsDrawer(it)) opening = it else confirming = it } }
                    }
                }
            }
        } ?: vm.error?.let { item { Text(it, color = PosError) } }
        item {
            PanelTitle(stringResource(R.string.returns_history))
            Chips(Period.entries, vm.period, Modifier.padding(vertical = 8.dp), { stringResource(it.label) }, onPick = vm::show)
            KpiRow {
                Kpi(stringResource(R.string.section_returns), vm.history.size.toString(), Modifier.weight(1f))
                Kpi(stringResource(R.string.returns_amount), Money.format(vm.history.sumOf { it.refundCents }), Modifier.weight(1f))
            }
        }
        itemsIndexed(vm.history) { i, r ->
            ListRow("${r.title} ×${formatQty(r.qty)}", "${r.date.take(16)} · #${r.saleId} · ${r.seller}\n${r.reason} · " + stringResource(if (r.restock) R.string.returns_restock else R.string.returns_waste),
                Money.format(r.refundCents), index = i)
        }
    }
}

/** Buscar una venta de los últimos 30 días por producto, cliente, vendedor o número. */
@Composable
fun SalePicker(onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val sales = appContainer().sales
    var query by remember { mutableStateOf("") }
    val list = remember(query) { sales.search(query, Period.Month.from, Period.Month.to) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = PosSurface, title = { Text(stringResource(R.string.returns_sales)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                item { Field(query, { query = it }, stringResource(R.string.common_search)) }
                itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
                    ListRow("#${s.id} · ${s.date.take(16)}", (listOf(s.customer).filter { it.isNotEmpty() } + s.lines.map { it.title }).joinToString(), Money.format(s.totalCents), index = i) { onPick(s.id) }
                }
            }
        },
        confirmButton = { HideNavigationBar(); TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}
