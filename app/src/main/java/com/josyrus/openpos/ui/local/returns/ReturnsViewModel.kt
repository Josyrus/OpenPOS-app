package com.josyrus.openpos.ui.local.returns

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.PromotionRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.remote.Telegram
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.ReturnRow
import com.josyrus.openpos.domain.Returns
import com.josyrus.openpos.domain.SoldLine
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.SaleRecord
import com.josyrus.openpos.domain.parseQuantity
import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.ui.local.components.Period
import com.josyrus.openpos.ui.local.sell.payLabel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Un producto de la venta: cuánto se vendió, cuánto queda por devolver y cuánto se devuelve ahora. */
data class ReturnLine(val sold: SoldLine, val left: Double, val byWeight: Boolean, val text: String = "")

/** Devolución: se busca la venta, se marca lo que regresa, y las reglas ([Returns]) dicen si procede y cuánto se reembolsa. */
class ReturnsViewModel(private val user: LocalUser, private val sales: SaleRepository, private val products: ProductRepository,
                       private val promotions: PromotionRepository, private val settings: SettingsRepository, private val printing: PrintService,
                       private val telegram: Telegram, private val cuts: CashCutRepository, private val strings: AppStrings) : ViewModel() {
    val policyDays = settings.get("return_days").toIntOrNull() ?: 0
    var number by mutableStateOf("")
    var sale by mutableStateOf<SaleRecord?>(null)
        private set
    var lines by mutableStateOf(listOf<ReturnLine>())
        private set
    var defect by mutableStateOf(true)
    var restock by mutableStateOf(false)
    var method by mutableStateOf(Payment.CASH)
    var reason by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
        private set
    var done by mutableStateOf<String?>(null)
    var period by mutableStateOf(Period.Today)
        private set
    var history by mutableStateOf(load())
        private set
    val canVoucher = user.role.has(Perm.RETURN_VOUCHER)

    private fun load() = sales.returns(period.from, period.to)
    fun show(p: Period) { period = p; history = load() }

    fun search(id: Long? = number.trim().toLongOrNull()) {
        error = null
        val s = id?.let(sales::find)
        sale = s
        if (s == null) { lines = emptyList(); error = strings(R.string.returns_no_sale); return }
        number = s.id.toString()
        val back = sales.returned(s.id)
        // Un producto en varios renglones es uno solo al devolver.
        lines = sales.soldLines(s.id).groupBy { it.productId }.map { (id, l) ->
            val qty = l.sumOf { it.qty }
            ReturnLine(l[0].copy(qty = qty, paidCents = l.sumOf { it.paidCents }), qty - (back[id] ?: 0.0), s.lines.first { it.productId == id }.byWeight)
        }
    }

    fun mark(i: Int, text: String) { error = null; lines = lines.toMutableList().also { it[i] = it[i].copy(text = text) } }
    fun toggleAll(i: Int) = mark(i, if (lines[i].text.isEmpty()) formatQty(lines[i].left) else "")

    /** Lo escaneado se marca completo de uno en uno. */
    fun onScanned(code: String) {
        val p = products.byBarcode(code)
        val i = lines.indexOfFirst { it.sold.productId == p?.id }
        if (i < 0) { error = strings(R.string.returns_not_in_sale, sale?.id ?: 0); return }
        val l = lines[i]
        mark(i, if (l.byWeight) formatQty(l.left) else formatQty(minOf(l.left, (l.text.toDoubleOrNull() ?: 0.0) + 1)))
    }

    /** Días naturales desde la venta. */
    val daysSince get() = sale?.let { s ->
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        ((f.parse(Period.day(0))!!.time - f.parse(s.date.take(10))!!.time) / 86_400_000.0).roundToInt() // redondeado: hay días de 23 y 25 horas
    } ?: 0

    /** Todo lo que regresa, o null con [error] puesto. Una promoción trae a los demás productos que entraron en ella. */
    fun plan(): List<ReturnRow>? {
        val s = sale ?: return null
        val sold = sales.soldLines(s.id)
        val back = sales.returned(s.id)
        val rows = LinkedHashMap<Long, ReturnRow>()
        for (l in lines) {
            if (l.text.isBlank() || l.sold.productId in rows) continue
            val qty = parseQuantity(l.text, l.byWeight) ?: run { error = strings(R.string.pos_invalid_quantity_for, l.sold.title); return null }
            val warranty = products.find(l.sold.productId)?.warrantyDays ?: 0
            when (val r = Returns.plan(s.id, sold, back, l.sold.productId, qty, daysSince, Returns.allowedDays(defect, warranty, policyDays), defect)) {
                is Returns.Plan.No -> { error = strings(r.message, *r.args); return null }
                is Returns.Plan.Ok -> r.rows.forEach { rows[it.productId] = it }
            }
        }
        if (rows.isEmpty()) { error = strings(R.string.returns_nothing_marked); return null }
        if (reason.isBlank()) { error = strings(R.string.returns_reason_required); return null }
        error = null
        return rows.values.toList()
    }

    /** El efectivo sale de la caja: cerrada, primero se abre contando el dinero, o el corte saldría descuadrado. */
    fun needsDrawer(rows: List<ReturnRow>) = method == Payment.CASH && rows.any { it.refundCents > 0 } && !cuts.isOpen(user)

    fun save(rows: List<ReturnRow>) {
        val s = sale ?: return
        val refund = rows.sumOf { it.refundCents }
        val code = try {
            sales.saveReturn(user, s.id, rows, defect, reason.trim(), restock, method, strings(R.string.returns_cash_reason, s.id), promotions)
        } catch (e: IllegalStateException) { error = strings(R.string.returns_changed); search(s.id); return }
        val what = rows.joinToString { "${it.title} ×${formatQty(it.qty)}" }
        if (settings.get("notify_returns", "1") == "1") telegram.notify(strings(R.string.returns_notice), strings(R.string.returns_notice_sale, s.id), what,
            "${Money.format(refund)} · ${strings(payLabel(method))}", user.fullName, reason.trim())
        done = strings(R.string.returns_done, Money.format(refund), strings(payLabel(method))) + if (code != null) "\n${strings(R.string.vouchers_one)}: $code" else ""
        if (code != null) viewModelScope.launch { printing.printVouchers(listOfNotNull(promotions.voucher(code)))?.let { done += "\n$it" } }
        sale = null; lines = emptyList(); number = ""; reason = ""
        history = load()
    }
}
