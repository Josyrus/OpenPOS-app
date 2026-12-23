package com.josyrus.openpos.ui.local.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.SaleRecord
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.local.components.Period
import com.josyrus.openpos.ui.local.cut.CutRow
import com.josyrus.openpos.ui.local.sell.ShareTicketButton
import com.josyrus.openpos.ui.local.sell.TicketPrinting
import com.josyrus.openpos.ui.local.sell.payLabel
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted

private val tabs = listOf(R.string.logs_sales, R.string.logs_cuts, R.string.logs_cash, R.string.section_returns, R.string.logs_stock, R.string.logs_deletions, R.string.logs_authorizations)

/** Registros: todo lo que pasó en la tienda, solo para consultar (y reimprimir tickets). */
@Composable
fun LogsScreen() {
    val c = appContainer()
    var tab by rememberSaveable { mutableIntStateOf(tabs[0]) }
    var period by rememberSaveable { mutableStateOf(Period.Week) }
    var query by rememberSaveable { mutableStateOf("") }
    var sale by remember { mutableStateOf<SaleRecord?>(null) }
    sale?.let { SaleDialog(it) { sale = null } }
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Chips(tabs, tab, label = { stringResource(it) }) { tab = it }
        if (tab == R.string.logs_sales) Field(query, { query = it }, stringResource(R.string.common_search))
        if (tab == R.string.logs_sales || tab == R.string.section_returns) Chips(Period.entries, period, label = { stringResource(it.label) }) { period = it }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                R.string.logs_sales -> {
                    val list = remember(period, query) { c.sales.search(query, period.from, period.to) }
                    Rows(list) { i, s ->
                        val off = s.lines.sumOf { it.discountCents }
                        ListRow("#${s.id} · ${s.date.take(16)}", "${s.seller} · ${stringResource(payLabel(s.payment.method))}" +
                            (if (s.customer.isNotEmpty()) " · ${s.customer}" else "") + if (off > 0) " · −${Money.format(off)}" else "", Money.format(s.totalCents), index = i) { sale = s }
                    }
                }
                R.string.logs_cuts -> Rows(remember { c.cashCuts.history() }) { i, x -> CutRow(x, i) }
                R.string.logs_cash -> Rows(remember { c.cashCuts.movements() }) { i, m ->
                    ListRow(stringResource(when (m.kind) { "apertura" -> R.string.cut_opening; "entrada" -> R.string.cut_cash_in; else -> R.string.cut_cash_out }),
                        "${m.date.take(16)} · ${m.userName}" + if (m.reason.isNotEmpty()) "\n${m.reason}" else "", Money.format(if (m.kind == "salida") -m.cents else m.cents), index = i)
                }
                R.string.section_returns -> Rows(remember(period) { c.sales.returns(period.from, period.to) }) { i, r ->
                    ListRow("${r.title} ×${formatQty(r.qty)}", "${r.date.take(16)} · #${r.saleId} · ${r.seller}\n${r.reason}", Money.format(r.refundCents), index = i)
                }
                else -> Rows(remember(tab) { when (tab) { R.string.logs_stock -> c.logs.stockEntries(); R.string.logs_deletions -> c.logs.deletions(); else -> c.logs.authorizations() } }) { i, e ->
                    ListRow(e.title, "${e.date.take(16)} · ${e.detail}", index = i)
                }
            }
        }
    }
}

@Composable
private fun <T> Rows(list: List<T>, row: @Composable (Int, T) -> Unit) {
    if (list.isEmpty()) return Text(stringResource(R.string.stats_no_data), Modifier.padding(14.dp), color = PosMuted)
    LazyColumn { itemsIndexed(list) { i, x -> row(i, x) } }
}

@Composable
private fun SaleDialog(s: SaleRecord, onClose: () -> Unit) {
    val c = appContainer()
    val scope = rememberCoroutineScope()
    val ticket = remember { TicketPrinting(c.settings, c.printerSettings, c.printing) }
    PosDialog("#${s.id} · ${s.date.take(16)}", onClose) {
        Text("${s.seller}${if (s.customer.isNotEmpty()) " · ${s.customer}" else ""}", color = PosMuted)
        s.lines.forEachIndexed { i, l ->
            ListRow("${formatQty(l.qty)} × ${l.title}", if (l.discountCents > 0) "−${Money.format(l.discountCents)}" else "", Money.format(l.totalCents), index = i)
        }
        Text(stringResource(R.string.sell_total, Money.format(s.totalCents)), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        if (ticket.canPrint) PosButton(stringResource(if (ticket.busy) R.string.common_printing else R.string.sell_print_receipt), Kind.Plain, icon = R.drawable.ic_printer, enabled = !ticket.busy) {
            ticket.show(s); ticket.print(scope)
        }
        ShareTicketButton(remember(s) { ticket.ticketOf(s) })
        ticket.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
    }
}
