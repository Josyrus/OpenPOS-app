package com.josyrus.openpos.ui.local.tables

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.R
import com.josyrus.openpos.data.hub.CustomerApi
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.CustomerRepository
import com.josyrus.openpos.data.local.ProductRepository
import com.josyrus.openpos.data.local.PromotionRepository
import com.josyrus.openpos.data.local.SaleRepository
import com.josyrus.openpos.data.local.TableRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.data.local.VoucherUsedException
import com.josyrus.openpos.device.hub.HubService
import com.josyrus.openpos.device.printer.PrintService
import com.josyrus.openpos.domain.Pricing
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Payment
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.model.TableRequest
import com.josyrus.openpos.domain.model.addToOrder
import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.ui.components.Toast
import com.josyrus.openpos.ui.local.sell.TicketPrinting
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mesas, como en el POS: el plano, abrir una mesa, pedir a cocina y cobrar todo o lo marcado (cuenta separada). */
class TablesViewModel(private val user: LocalUser, private val repo: TableRepository, private val products: ProductRepository,
                      private val sales: SaleRepository, private val promotions: PromotionRepository, private val customers: CustomerRepository,
                      private val cuts: CashCutRepository, private val users: UserRepository, val ticket: TicketPrinting,
                      private val printing: PrintService, private val strings: AppStrings) : ViewModel() {
    var tables by mutableStateOf(repo.tables())
        private set
    var selectedId by mutableStateOf<Long?>(null) // mesa abierta en pantalla
        private set
    var items by mutableStateOf(listOf<TableLine>())  // ya en cocina, falta cobrar
        private set
    var draft by mutableStateOf(listOf<TableLine>())  // por enviar a cocina
        private set
    var marked by mutableStateOf(setOf<Long>())        // cuenta separada: lo que paga esta persona
    var paying by mutableStateOf<List<TableLine>?>(null)
    var openingDrawer by mutableStateOf(false)
    var voucher by mutableStateOf<Voucher?>(null)
    /** Lo que pide el cliente desde el menú web, sin atender. */
    var requests by mutableStateOf(listOf<TableRequest>())
        private set
    var message by mutableStateOf<Toast?>(null)

    val canManage = user.role.has(Perm.TABLES_ADMIN)
    /** Como en el POS: cobra quien puede vender. */
    val canCharge = user.role.has(Perm.SELL)
    /** Quiénes pueden atender una mesa al abrirla: quien la abre y los meseros. */
    val waiters = listOf(user) + users.users().filter { it.id != user.id && it.active && !it.role.isAdmin && it.role.has(Perm.TABLES) }
    val customer: Customer? get() = table?.customerId?.takeIf { it > 0 }?.let(customers::find)
    /** Atiende la mesa: es suya, o puede con las de otros. */
    fun serves(t: LocalTable) = t.waiterId == user.id || user.role.has(Perm.TABLES_ADMIN) || canCharge
    val table get() = tables.firstOrNull { it.id == selectedId }
    val canPrint get() = ticket.canPrint

    /** La carta: lo que se puede pedir en mesa (nada a granel, como en el POS). */
    fun menu() = products.search(onlyActive = true).filter { !it.byWeight }
    fun photo(id: Long) = products.image(id)
    val inDraft get() = draft.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { it.qty }.toDouble() }

    init { // con teléfono central, los meseros y cocina cambian mesas desde sus teléfonos
        viewModelScope.launch { while (true) { delay(2000); if (paying == null && ticket.done == null) reload() } }
    }

    private fun reload() {
        tables = repo.tables()
        val t = table
        if (t == null || t.sessionId == 0L) { selectedId = null; items = emptyList(); draft = emptyList(); marked = emptySet(); requests = emptyList(); voucher = null }
        else { items = repo.items(t.sessionId); requests = repo.requests(t.sessionId); marked = marked.filter { id -> items.any { it.id == id } }.toSet() }
    }

    /** Una mesa juntada se atiende con la cuenta de la otra. */
    fun select(t: LocalTable) { selectedId = if (t.joinedToId > 0) t.joinedToId else t.id; voucher = null; draft = emptyList(); marked = emptySet(); reload() }
    fun back() { selectedId = null; reload() }

    fun addTable(name: String, seats: Int) { repo.addTable(name, seats); reload() }
    fun removeTable(t: LocalTable) {
        if (!repo.removeTable(t.id)) message = Toast(strings(R.string.tables_remove_failed), true)
        reload()
    }

    fun open(t: LocalTable, waiter: LocalUser, guests: Int) {
        if (!repo.open(t.id, waiter, guests)) {
            reload()
            message = Toast(strings(R.string.pos_table_taken, t.name, tables.firstOrNull { it.id == t.id }?.waiter.orEmpty()), true)
            return
        }
        tables = repo.tables()
        select(t)
        message = Toast(strings(R.string.pos_table_assigned, t.name), false)
    }

    fun add(p: LocalProduct, n: Int = 1) { draft = addToOrder(draft, TableLine(0, p.id, p.title, minOf(99, n), p.priceCents)) }
    fun decrement(i: Int) { draft = if (draft[i].qty > 1) draft.toMutableList().also { it[i] = it[i].copy(qty = it[i].qty - 1) } else draft.filterIndexed { j, _ -> j != i } }
    fun setNote(i: Int, note: String) { draft = draft.toMutableList().also { it[i] = it[i].copy(note = note.trim()) } }

    /** Guarda el pedido en la cuenta y, si hay impresora, imprime la comanda. */
    fun sendOrder() {
        val t = table ?: return
        val lines = draft
        repo.addItems(t.sessionId, lines)
        draft = emptyList()
        reload()
        toKitchen(t, lines)
    }

    private fun toKitchen(t: LocalTable, lines: List<TableLine>) {
        if (!canPrint) { // con teléfono central, cocina lo ve en su pantalla
            message = if (HubService.running) Toast(strings(R.string.pos_order_sent, t.name), false)
                      else Toast(strings(R.string.pos_order_not_printed, t.name), true)
            return
        }
        viewModelScope.launch {
            val error = printing.printKitchenOrder(t.name, t.waiter, SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date()), lines)
            message = if (error == null) Toast(strings(R.string.pos_order_sent, t.name), false)
                      else Toast(strings(R.string.pos_order_not_printed, t.name) + "\n" + error, true)
        }
    }

    fun requestBill() { table?.let { repo.requestBill(it.sessionId); reload() } }
    fun release() { table?.let { repo.release(it.sessionId); reload() } }

    // --- Lo que pide el cliente desde el menú web
    /** [ok]: la preorden o el cliente se confirmó con él; si no, se descarta (o el aviso ya se atendió). */
    fun attend(r: TableRequest, ok: Boolean) {
        val t = table ?: return
        if (ok && r.kind == "cliente") JSONObject(r.raw).let { repo.setCustomer(t.sessionId, it.optLong("id"), it.optString("diner")) }
        if (ok && r.kind == "preorden") {
            val lines = repo.confirmPreorder(t.sessionId, r.id)
            if (lines == null) message = Toast(strings(R.string.pos_request_already_handled), true)
            else if (lines.isEmpty()) message = Toast(strings(R.string.pos_preorder_unavailable), true)
            else toKitchen(t, lines)
        } else repo.resolveRequest(t.sessionId, r.id)
        reload()
    }
    fun discardWaiting(t: LocalTable) { repo.setWaitingOrder(t.id, "[]"); reload() }

    // --- Juntar y separar
    fun joinable() = tables.filter { it.id != selectedId && it.joinedToId == 0L }
    fun joined() = tables.filter { it.joinedToId == selectedId }
    fun join(other: LocalTable) { selectedId?.let { if (!repo.join(it, other.id)) message = Toast(strings(R.string.tables_join_failed), true) }; reload() }
    fun unjoin(other: LocalTable) { if (!repo.unjoin(other.id)) message = Toast(strings(R.string.tables_join_failed), true); reload() }

    fun menuUrl(t: LocalTable): String? = HubService.address()?.let { CustomerApi.tableUrl(it, t.id, repo.qrKey(t.id)) }
    fun printQr(t: LocalTable) { menuUrl(t)?.let { url -> viewModelScope.launch { message = printing.printTableQr(t.name, url)?.let { Toast(it, true) } ?: Toast(strings(R.string.printers_print_sent), false) } } }

    fun useVoucher(code: String) {
        val v = promotions.voucher(code)
        if (v == null) message = Toast(strings(R.string.vouchers_unknown, code), true)
        else if (v.used.isNotEmpty()) message = Toast(strings(R.string.vouchers_used, v.code, v.used), true)
        else voucher = v
    }

    /** Lo que se va a cobrar con sus descuentos: promociones, cliente (solo lo que pidió él, si se sabe) y vale. */
    fun priced(lines: List<TableLine>): List<CartLine> {
        val diner = table?.customerDiner.orEmpty()
        return Pricing.apply(lines.map { it.toCart(products.find(it.productId)?.category.orEmpty()) }, promotions.activeToday(), customer?.discount ?: 0.0, voucher) {
            diner.isEmpty() || lines[it].diner == diner
        }
    }

    fun chargeAll() = charge(items)
    fun chargeMarked() = charge(items.filter { it.id in marked })
    private fun charge(lines: List<TableLine>) { paying = lines; openingDrawer = !cuts.isOpen(user) }

    fun pay(payment: Payment) {
        val t = table ?: return
        val lines = paying ?: return
        val who = customer
        paying = null
        val saleId = try {
            repo.pay(t.sessionId, user, lines.map { it.id }, priced(lines), payment, who?.name.orEmpty(), voucher?.code.orEmpty())
        } catch (e: VoucherUsedException) {
            message = Toast(strings(R.string.vouchers_used, voucher?.code.orEmpty(), ""), true)
            voucher = null
            return
        } catch (e: IllegalStateException) { // otro teléfono ya cobró algo de esto: no se cobra dos veces
            message = Toast(strings(R.string.tables_changed), true)
            reload()
            return
        }
        ticket.show(sales.find(saleId)!!, who)
        voucher = null
        marked = emptySet()
        reload()
    }
}
