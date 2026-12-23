package com.josyrus.openpos.ui.local.cut

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.CutRecord
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PanelTitle
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.local.sell.OpenDrawerDialog
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosText

/** Corte de caja: el dinero que entra y sale, lo que debe haber, lo contado y los cortes anteriores. */
@Composable
fun CutScreen(user: LocalUser) {
    val vm = appViewModel { CutViewModel(user, it.cashCuts, it.settings, it.telegram, it.strings) }
    val authorize = rememberAuthorizer(user)
    var moving by remember { mutableStateOf<Boolean?>(null) } // true = salida
    var opening by remember { mutableStateOf(false) }
    val cutAction = stringResource(R.string.perm_cut); val outAction = stringResource(R.string.cut_cash_out)
    val s = vm.summary
    if (opening) OpenDrawerDialog(user, { opening = false }) { opening = false; vm.reload() }
    moving?.let { out -> MoveDialog(out, { moving = null }) { cents, reason ->
        moving = null
        if (out) authorize(Perm.CASH_OUT, "$outAction: ${Money.format(cents)} · $reason") { vm.move(true, cents, reason) } else vm.move(false, cents, reason)
    } }

    LazyColumn(Modifier.fillMaxSize().imePadding().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!vm.open) { if (user.role.has(Perm.SELL)) PosButton(stringResource(R.string.cut_open_drawer), Kind.Success, Modifier.weight(1f), R.drawable.ic_cash) { opening = true } }
                else {
                    if (user.role.has(Perm.SELL)) PosButton(stringResource(R.string.cut_register_in), Kind.Success, Modifier.weight(1f), R.drawable.ic_plus) { moving = false }
                    if (user.role.has(Perm.CASH_OUT)) PosButton(stringResource(R.string.cut_register_out), Kind.Danger, Modifier.weight(1f), R.drawable.ic_cash) { moving = true }
                }
            }
        }
        if (!vm.open) item { Text(stringResource(R.string.cut_closed), color = PosMuted) }
        vm.result?.let { item { Panel(Modifier.fillMaxWidth()) { Text(it, Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp) } } }
        if (vm.open && user.role.has(Perm.CUT)) item {
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PanelTitle(stringResource(R.string.pay_cash))
                    if (s.since.isNotEmpty()) Line(stringResource(R.string.cut_since), s.since)
                    if (vm.blind) Text(stringResource(R.string.cut_blind_hint), color = PosMuted)
                    else {
                        Line(stringResource(R.string.cut_opening_fund), Money.format(s.openingCents))
                        Line(stringResource(R.string.cut_cash_sales, s.salesCount), Money.format(s.cashSalesCents))
                        Line(stringResource(R.string.cut_ins), Money.format(s.inCents))
                        Line(stringResource(R.string.cut_outs), Money.format(-s.outCents))
                        HorizontalDivider(color = PosBorder)
                        Line(stringResource(R.string.cut_expected), Money.format(s.expectedCents), bold = true)
                        listOf(R.string.pay_card to s.cardCents, R.string.pay_transfer to s.transferCents, R.string.pay_vales to s.valeCents)
                            .forEach { (label, cents) -> if (cents > 0) Line(stringResource(label), Money.format(cents)) }
                        Line(stringResource(R.string.cut_total_sold), Money.format(s.soldCents), bold = true)
                    }
                    Field(vm.counted, vm::onCounted, stringResource(R.string.cut_cash_counted), KeyboardType.Decimal)
                    vm.countedCents?.takeIf { !vm.blind }?.let { val d = it - s.expectedCents; Line(stringResource(R.string.cut_difference_label), Money.format(d), bold = true, red = d != 0L) }
                    Field(vm.notes, { vm.notes = it.take(300) }, stringResource(R.string.cut_notes))
                    PosButton(stringResource(R.string.cut_do_cash_cut), Kind.Primary, Modifier.fillMaxWidth(), R.drawable.ic_cash_register, vm.canCut) { authorize(Perm.CUT, cutAction, vm::cut) }
                }
            }
        }
        item { PanelTitle(stringResource(R.string.cut_previous_cash_cuts)) }
        itemsIndexed(vm.history) { i, c -> CutRow(c, i) }
        item { Column(Modifier.padding(6.dp)) {} }
    }
}

/** Un corte ya hecho; también en Registros. */
@Composable
fun CutRow(c: CutRecord, index: Int) = ListRow("${c.date} · ${c.userName}",
    stringResource(R.string.cut_sales_counted, c.salesCount, Money.format(c.expectedCents), Money.format(c.countedCents)) +
        listOf(R.string.pay_card to c.cardCents, R.string.pay_transfer to c.transferCents, R.string.pay_vales to c.valeCents).filter { it.second > 0 }
            .map { (l, v) -> "\n${stringResource(l)}: ${Money.format(v)}" }.joinToString("") + if (c.notes.isNotEmpty()) "\n${c.notes}" else "",
    Money.format(c.differenceCents), if (c.differenceCents == 0L) PosMuted else PosError, index)

@Composable
private fun Line(label: String, value: String, bold: Boolean = false, red: Boolean = false) = Row {
    Text(label, Modifier.weight(1f), color = if (bold) PosText else PosMuted, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    Text(value, color = if (red) PosError else PosText, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
}

@Composable
private fun MoveDialog(out: Boolean, onDismiss: () -> Unit, onSave: (Long, String) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val cents = Money.parse(amount)?.takeIf { it > 0 }
    PosDialog(stringResource(if (out) R.string.cut_register_out else R.string.cut_register_in), onDismiss, stringResource(R.string.common_save),
        cents != null && reason.isNotBlank(), if (out) Kind.Danger else Kind.Success, { onSave(cents!!, reason.trim()) }) {
        Field(amount, { amount = it }, stringResource(R.string.cut_amount), KeyboardType.Decimal)
        Field(reason, { reason = it.take(200) }, stringResource(if (out) R.string.cut_reason_out else R.string.cut_reason_in))
    }
}
