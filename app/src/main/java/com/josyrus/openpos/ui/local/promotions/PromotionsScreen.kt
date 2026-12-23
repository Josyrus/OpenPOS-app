package com.josyrus.openpos.ui.local.promotions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.PromotionRepository
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.Promotion
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PanelTitle
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.local.components.Period
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class PromotionsViewModel(private val repo: PromotionRepository, private val products: ProductRepository, private val printing: PrintService) : ViewModel() {
    var list by mutableStateOf(repo.all())
        private set
    var vouchers by mutableStateOf(repo.vouchers())
        private set
    var editing by mutableStateOf<Promotion?>(null)
    var marked by mutableStateOf(setOf<Long>())
    var printError by mutableStateOf<String?>(null)
        private set
    val categories = products.categories()

    fun search(q: String) = if (q.isBlank()) emptyList() else products.search(q, onlyActive = true, limit = 6)
    fun title(id: Long) = products.find(id)?.title
    fun close() { editing = null; list = repo.all() }
    fun save(p: Promotion) { if (repo.save(p)) close() }
    fun delete(p: Promotion, by: LocalUser) { repo.delete(p, by); close() }
    fun create(count: Int, percent: Boolean, value: Long, stackable: Boolean) = print(repo.createVouchers(count, percent, value, stackable))
    fun reprint() = print(vouchers.filter { it.id in marked && it.used.isEmpty() })
    private fun print(v: List<Voucher>) {
        vouchers = repo.vouchers(); marked = emptySet()
        viewModelScope.launch { printError = printing.printVouchers(v) }
    }
}

/** Promociones automáticas (descuento o NxM) y vales de despensa. */
@Composable
fun PromotionsScreen(user: LocalUser) {
    val vm = appViewModel { PromotionsViewModel(it.promotions, it.products, it.printing) }
    var tab by remember { mutableStateOf(R.string.promotions_auto) }
    vm.editing?.let { p -> BackHandler(onBack = vm::close); return PromotionEditor(vm, user, p) }
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Chips(listOf(R.string.promotions_auto, R.string.vouchers_title), tab, label = { stringResource(it) }) { tab = it }
        if (tab == R.string.vouchers_title) return@Column Vouchers(vm, user)
        Text(stringResource(R.string.promotions_hint), color = PosMuted, fontSize = 13.sp)
        PosButton(stringResource(R.string.promotions_new), icon = R.drawable.ic_plus) {
            vm.editing = Promotion(0, "", 0, "", Promotion.PERCENT, 0.0, 2, 1, Period.day(0), Period.day(7))
        }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                itemsIndexed(vm.list, key = { _, p -> p.id }) { i, p ->
                    val today = Period.day(0)
                    ListRow(p.name, "${if (p.productId > 0) vm.title(p.productId) ?: "—" else p.category}\n${p.start} – ${p.end} · " +
                        stringResource(if (p.start > today) R.string.promotions_scheduled else if (p.end < today) R.string.promotions_ended else R.string.promotions_active),
                        if (p.kind == Promotion.NXM) "${p.buy}×${p.pay}" else "−${formatQty(p.percent)}%", index = i) { vm.editing = p }
                }
            }
        }
    }
}

@Composable
private fun PromotionEditor(vm: PromotionsViewModel, user: LocalUser, initial: Promotion) {
    val authorize = rememberAuthorizer(user)
    var p by remember { mutableStateOf(initial) }
    var byProduct by remember { mutableStateOf(initial.category.isEmpty()) }
    var query by remember { mutableStateOf(vm.title(initial.productId).orEmpty()) }
    var percent by remember { mutableStateOf(if (initial.percent > 0) formatQty(initial.percent) else "") }
    var deleting by remember { mutableStateOf(false) }
    val save = stringResource(R.string.promotions_save); val delete = stringResource(R.string.promotions_delete)
    if (deleting) ConfirmDialog(stringResource(R.string.promotions_delete_confirm, initial.name), delete, { deleting = false }) {
        deleting = false
        authorize(Perm.PROMOTIONS, "$delete: ${initial.name}") { vm.delete(initial, user) }
    }
    val final = p.copy(percent = percent.replace(',', '.').toDoubleOrNull() ?: 0.0, productId = if (byProduct) p.productId else 0, category = if (byProduct) "" else p.category.trim())
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PanelTitle(initial.name.ifEmpty { stringResource(R.string.promotions_new) })
        Field(p.name, { p = p.copy(name = it.take(100)) }, stringResource(R.string.promotions_name))
        Chips(listOf(true, false), byProduct, label = { stringResource(if (it) R.string.promotions_a_product else R.string.promotions_a_category) }) { byProduct = it }
        if (byProduct) {
            Field(query, { query = it; p = p.copy(productId = 0) }, stringResource(R.string.scan_search_product_or_code))
            if (p.productId == 0L) vm.search(query).forEach { x -> ListRow(x.title, x.barcode, Money.format(x.priceCents)) { p = p.copy(productId = x.id); query = x.title } }
        } else {
            Field(p.category, { p = p.copy(category = it) }, stringResource(R.string.promotions_category))
            Chips(vm.categories, p.category, label = { it }) { p = p.copy(category = it) }
        }
        Chips(listOf(Promotion.PERCENT, Promotion.NXM), p.kind, label = { stringResource(if (it == Promotion.NXM) R.string.promotions_nxm else R.string.promotions_percent) }) { p = p.copy(kind = it) }
        if (p.kind == Promotion.PERCENT) Field(percent, { percent = it }, stringResource(R.string.promotions_percent), KeyboardType.Decimal)
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fun show(n: Int) = if (n > 0) "$n" else ""
            Field(show(p.buy), { p = p.copy(buy = it.toIntOrNull() ?: 0) }, stringResource(R.string.promotions_buy), KeyboardType.Number, modifier = Modifier.weight(1f))
            Field(show(p.pay), { p = p.copy(pay = it.toIntOrNull() ?: 0) }, stringResource(R.string.promotions_pay), KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateButton(stringResource(R.string.promotions_from), p.start, Modifier.weight(1f)) { p = p.copy(start = it) }
            DateButton(stringResource(R.string.promotions_to), p.end, Modifier.weight(1f)) { p = p.copy(end = it) }
        }
        PosButton(save, Kind.Success, Modifier.fillMaxWidth(), enabled = final.valid) { authorize(Perm.PROMOTIONS, "$save: ${final.name}") { vm.save(final) } }
        if (initial.id > 0) PosButton(delete, Kind.Danger, Modifier.fillMaxWidth(), R.drawable.ic_trash) { deleting = true }
        TextButton(onClick = vm::close, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateButton(label: String, date: String, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val format = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } } // el calendario trabaja en UTC
    PosButton("$label $date", Kind.Plain, modifier) { open = true }
    if (!open) return
    val state = rememberDatePickerState(initialSelectedDateMillis = format.parse(date)?.time)
    DatePickerDialog({ open = false }, confirmButton = {
        HideNavigationBar()
        TextButton(onClick = { open = false; state.selectedDateMillis?.let { onPick(format.format(Date(it))) } }) { Text(stringResource(R.string.sell_ok)) }
    }) { DatePicker(state) }
}

@Composable
private fun Vouchers(vm: PromotionsViewModel, user: LocalUser) {
    val authorize = rememberAuthorizer(user)
    var percent by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("1") }
    var stackable by remember { mutableStateOf(false) }
    val v = Money.parse(value)?.takeIf { it > 0 && (!percent || it <= 10_000) } // en % también son centésimas
    val n = count.toIntOrNull()?.takeIf { it in 1..500 }
    val create = stringResource(R.string.vouchers_create)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.vouchers_hint), color = PosMuted, fontSize = 13.sp)
                    Chips(listOf(false, true), percent, label = { stringResource(if (it) R.string.vouchers_percent else R.string.vouchers_amount) }) { percent = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field(value, { value = it }, stringResource(R.string.vouchers_value), KeyboardType.Decimal, modifier = Modifier.weight(1f))
                        Field(count, { count = it }, stringResource(R.string.vouchers_count), KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    Switchline(stringResource(R.string.vouchers_stackable), stackable) { stackable = it }
                    PosButton(create, Kind.Success, Modifier.fillMaxWidth(), R.drawable.ic_ticket, v != null && n != null) {
                        authorize(Perm.PROMOTIONS, "$create: $n × $value") { vm.create(n!!, percent, v!!, stackable); value = "" }
                    }
                    vm.printError?.let { Text(it, color = PosError, fontSize = 13.sp) }
                }
            }
        }
        if (vm.marked.isNotEmpty()) item { PosButton(stringResource(R.string.vouchers_reprint), Kind.Plain, icon = R.drawable.ic_printer, onClick = vm::reprint) }
        itemsIndexed(vm.vouchers, key = { _, x -> x.id }) { i, x ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(x.id in vm.marked, { on -> vm.marked = if (on) vm.marked + x.id else vm.marked - x.id }, enabled = x.used.isEmpty())
                ListRow(x.code, if (x.used.isEmpty()) stringResource(R.string.vouchers_unused) else stringResource(R.string.vouchers_used_on, x.used.take(16)),
                    if (x.percent) "${formatQty(x.value / 100.0)}%" else Money.format(x.value), index = i)
            }
        }
    }
}
