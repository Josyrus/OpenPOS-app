package com.josyrus.openpos.ui.local.sell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.OrderRepository
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.PromotionRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.VoucherUsedException
import com.josyrus.openpos.data.remote.Telegram
import com.josyrus.openpos.device.Beeper
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.Pricing
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.addToCart
import com.josyrus.openpos.domain.model.cartTotal
import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.ui.components.Toast
import com.josyrus.openpos.ui.local.SaleDraft
import kotlinx.coroutines.launch

/** Vender: el ticket en curso ([draft], que sigue al cambiar de sección), el filtro de productos, cobrar, pedidos e impresión. */
class SellViewModel(private val user: LocalUser, val draft: SaleDraft, private val products: ProductRepository, private val sales: SaleRepository,
                    private val promotions: PromotionRepository, private val orders: OrderRepository, private val cuts: CashCutRepository,
                    settings: SettingsRepository, private val printing: PrintService, val ticket: TicketPrinting,
                    private val telegram: Telegram, private val beeper: Beeper, private val strings: AppStrings) : ViewModel() {
    var query by mutableStateOf("")
        private set
    var category by mutableStateOf("") // "" = todos
    var message by mutableStateOf<Toast?>(null)
    var weighing by mutableStateOf<LocalProduct?>(null) // producto por kilo esperando su peso
    var editing by mutableStateOf<Int?>(null)           // renglón del ticket con la cantidad abierta
    var discounting by mutableStateOf<Int?>(null)
    var paying by mutableStateOf(false)
    var openingDrawer by mutableStateOf(false)

    /** Cuadros o renglones: se elige en Tema. */
    val asList = settings.get("sell_view") == "list"
    val categories = products.categories()
    private var promos by mutableStateOf(promotions.activeToday()) // se relee al agregar y al cobrar: la pantalla puede pasar la noche abierta
    /** El ticket con sus descuentos: promociones, cliente y vale. */
    val cart get() = Pricing.apply(draft.lines, promos, draft.customer?.discount ?: 0.0, draft.voucher)
    val total get() = cartTotal(cart)
    val count get() = draft.lines.sumOf { if (it.byWeight) 1 else it.qty.toInt() }
    val inCart get() = draft.lines.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { if (it.byWeight) 1.0 else it.qty } }

    fun shown() = products.search(query, onlyActive = true, category = category)
    fun photo(id: Long) = products.image(id)

    fun onQuery(v: String) { query = v; message = null }

    fun add(p: LocalProduct) { if (p.byWeight) weighing = p else add(p, 1.0) }

    fun add(p: LocalProduct, qty: Double) {
        promos = promotions.activeToday()
        draft.lines = addToCart(draft.lines, p.toCart(qty))
        weighing = null
        message = null
        val inTicket = draft.lines.filter { it.productId == p.id }.sumOf { it.qty }
        if (p.crossesMinimum(inTicket)) message = Toast(strings(R.string.sell_low_stock, p.title, formatQty(p.stock - inTicket)), true)
    }
    fun addCustom(line: CartLine) { draft.lines += line }

    /** Un producto o un vale de despensa: los dos se escanean igual. */
    fun onScanned(code: String) {
        if (Voucher.isCode(code)) return useVoucher(code)
        val p = products.byBarcode(code)?.takeIf { it.active }
        if (p == null) { message = Toast(strings(R.string.sell_no_product_with_code, code), true); beeper.error() }
        else add(p)
    }

    fun useVoucher(code: String) {
        val v = promotions.voucher(code)
        val problem = when {
            v == null -> strings(R.string.vouchers_unknown, code)
            v.used.isNotEmpty() -> strings(R.string.vouchers_used, v.code, v.used)
            draft.lines.isEmpty() -> strings(R.string.vouchers_add_products_first)
            Pricing.apply(draft.lines, promos, draft.customer?.discount ?: 0.0, v).let(::cartTotal) >= Pricing.apply(draft.lines, promos, draft.customer?.discount ?: 0.0).let(::cartTotal) ->
                strings(R.string.vouchers_only_without_offer)
            else -> null
        }
        if (problem == null) { draft.voucher = v; message = Toast(strings(R.string.vouchers_applied, v!!.code), false) }
        else { message = Toast(problem, true); beeper.error() }
    }
    fun setCustomer(c: Customer?) { draft.customer = c }

    fun setQty(i: Int, q: Double) { draft.lines = draft.lines.toMutableList().also { it[i] = it[i].copy(qty = q) }; editing = null }
    fun setDiscount(i: Int, cents: Long?) { draft.lines = draft.lines.toMutableList().also { it[i] = it[i].copy(manualCents = cents) }; discounting = null }
    fun remove(i: Int) { draft.lines = draft.lines.filterIndexed { j, _ -> j != i }; if (draft.lines.isEmpty()) draft.clear() }

    /** Lo que no tiene precio se cobra hasta acordarlo; con la caja cerrada, primero se abre. */
    fun charge() {
        promos = promotions.activeToday()
        if (draft.lines.any { it.productId == 0L && it.priceCents == 0L }) message = Toast(strings(R.string.orders_price_pending), true)
        else if (!cuts.isOpen(user)) openingDrawer = true
        else paying = true
    }

    fun pay(payment: Payment) {
        val lines = cart
        val low = lines.filter { it.productId > 0 }.groupBy { it.productId }.mapNotNull { (id, l) ->
            products.find(id)?.takeIf { it.crossesMinimum(l.sumOf { x -> x.qty }) }?.let { "${it.title}: ${formatQty(it.stock - l.sumOf { x -> x.qty })}" }
        }
        paying = false
        val saleId = try {
            sales.sell(user, lines, payment, draft.customer?.name.orEmpty(), draft.voucher?.code.orEmpty(), draft.orderId)
        } catch (e: VoucherUsedException) {
            message = Toast(strings(R.string.vouchers_used, draft.voucher?.code.orEmpty(), ""), true)
            draft.voucher = null
            return
        } catch (e: IllegalStateException) { // el pedido ya se cobró o canceló
            message = Toast(strings(R.string.orders_not_pending), true)
            draft.clear()
            return
        }
        if (low.isNotEmpty()) telegram.notify(strings(R.string.sell_low_stock_notice), *low.toTypedArray())
        ticket.show(sales.find(saleId)!!, draft.customer)
        draft.clear()
    }

    /** Guarda el ticket como pedido (o cotización, si algo quedó sin precio) y lo imprime si hay impresora. */
    fun saveOrder(customer: Customer) {
        if (draft.voucher != null) { message = Toast(strings(R.string.orders_remove_voucher), true); return }
        val order = orders.find(orders.create(user, customer, cart)) ?: return
        draft.clear()
        message = Toast(strings(if (order.isQuote) R.string.orders_quote_saved else R.string.orders_saved, order.id), false)
        if (ticket.canPrint) viewModelScope.launch { printing.printOrder(order)?.let { message = Toast(it, true) } }
    }
}
