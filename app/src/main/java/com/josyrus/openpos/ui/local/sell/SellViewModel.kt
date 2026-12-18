package com.josyrus.openpos.ui.local.sell

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.device.Beeper
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.device.printer.PrinterSettings
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Ticket
import com.josyrus.openpos.domain.model.addToCart
import com.josyrus.openpos.domain.model.cartTotal
import com.josyrus.openpos.ui.components.Toast
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Vender: el ticket en curso, el filtro de productos, cobrar e imprimir. */
class SellViewModel(private val user: LocalUser, private val products: ProductRepository, private val sales: SaleRepository,
                    private val settings: SettingsRepository, private val printerSettings: PrinterSettings,
                    private val printing: PrintService, private val beeper: Beeper, private val strings: AppStrings) : ViewModel() {
    var cart by mutableStateOf(listOf<CartLine>())
        private set
    var query by mutableStateOf("")
        private set
    var category by mutableStateOf("") // "" = todos
    var message by mutableStateOf<Toast?>(null)
    var weighing by mutableStateOf<LocalProduct?>(null) // producto por kilo esperando su peso
    var editing by mutableStateOf<Int?>(null)           // renglón del ticket abierto
    var paying by mutableStateOf(false)
    var done by mutableStateOf<Ticket?>(null)            // venta guardada, para imprimir
        private set
    var printingTicket by mutableStateOf(false)
        private set
    var printError by mutableStateOf<String?>(null)
        private set

    /** Cuadros o renglones: se elige en Tienda. */
    val asList = settings.get("sell_view") == "list"
    val categories = products.categories()
    val total get() = cartTotal(cart)
    val count get() = cart.sumOf { if (it.byWeight) 1 else it.qty.toInt() }
    val inCart get() = cart.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { if (it.byWeight) 1.0 else it.qty } }
    val canPrint get() = printerSettings.receiptPrinter.isNotEmpty()

    fun shown() = products.search(query, onlyActive = true).filter { category.isEmpty() || it.category.equals(category, true) }
    fun photo(id: Long) = products.image(id)

    fun onQuery(v: String) { query = v; message = null }

    fun add(p: LocalProduct) {
        if (p.byWeight) { weighing = p; return }
        cart = addToCart(cart, CartLine(p.id, p.title, p.priceCents, false, 1.0))
        message = null
    }

    fun onScanned(code: String) {
        val p = products.byBarcode(code)?.takeIf { it.active }
        if (p == null) { message = Toast(strings(R.string.sell_no_product_with_code, code), true); beeper.error() }
        else add(p)
    }

    fun addWeighed(p: LocalProduct, kilos: Double) { cart = cart + CartLine(p.id, p.title, p.priceCents, true, kilos); weighing = null }

    /** Desde el detalle del producto, con la cantidad elegida. */
    fun addFromDetail(p: LocalProduct, q: Double) {
        cart = if (p.byWeight) cart + CartLine(p.id, p.title, p.priceCents, true, q)
               else addToCart(cart, CartLine(p.id, p.title, p.priceCents, false, q))
    }

    fun setQty(i: Int, q: Double) { cart = cart.toMutableList().also { it[i] = cart[i].copy(qty = q) }; editing = null }
    fun remove(i: Int) { cart = cart.filterIndexed { j, _ -> j != i }; editing = null }

    fun pay(receivedCents: Long) {
        val saleId = sales.sell(user, cart, receivedCents)
        done = Ticket(settings.storeName, saleId, SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date()), user.fullName, cart, receivedCents)
        printError = null
        cart = emptyList()
        paying = false
    }

    fun closeDone() { done = null }

    fun printTicket() {
        val t = done ?: return
        printingTicket = true
        viewModelScope.launch {
            printError = printing.printReceipt(t)
            printingTicket = false
            if (printError == null) done = null
        }
    }
}
