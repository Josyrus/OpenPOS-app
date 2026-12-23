package com.josyrus.openpos.domain.model

data class LocalUser(val id: Long, val username: String, val fullName: String, val role: Role, val active: Boolean)

/** [components]: compuesto de otros productos (id → cantidad); su precio es la suma más [extraCents]. */
data class LocalProduct(
    val id: Long = 0, val barcode: String = "", val title: String = "", val category: String = "",
    val priceCents: Long = 0, val byWeight: Boolean = false, val stock: Double = 0.0, val trackStock: Boolean = true,
    val active: Boolean = true, val hasImage: Boolean = false, val description: String = "",
    val emoji: String = "", // sin foto: este emoji en vez de las iniciales
    val minStock: Double = 0.0, val warrantyDays: Int = 0, val extraCents: Long = 0,
    val custom: Map<String, String> = emptyMap(), // campos personalizados: nombre → valor
) {
    /** Al bajar a su mínimo (o menos) se avisa. */
    fun crossesMinimum(sold: Double) = trackStock && minStock > 0 && stock - sold <= minStock
    fun toCart(qty: Double) = CartLine(id, title, priceCents, byWeight, qty, category)
}

/** Por ley, una garantía no puede ser menor; sin garantía = 0. */
const val MIN_WARRANTY_DAYS = 90

data class Customer(val id: Long = 0, val number: String = "", val name: String = "", val phone: String = "", val email: String = "",
                    val rfc: String = "", val discount: Double = 0.0) { // % que se descuenta de cada renglón
    val firstName get() = name.trim().substringBefore(' ')
    fun phoneEndsWith(digits: String) = Regex("^\\d{4}$").matches(digits) && phone.filter(Char::isDigit).endsWith(digits)
}

/** Corte en curso de un usuario: todo desde su corte anterior ([since]; "" = nunca ha hecho uno). */
data class CutSummary(val since: String, val salesCount: Int, val openingCents: Long, val cashSalesCents: Long, val inCents: Long, val outCents: Long,
                      val cardCents: Long, val transferCents: Long, val valeCents: Long, val lastSaleId: Long, val lastMovementId: Long) {
    /** Lo que debe haber en la caja. */
    val expectedCents get() = openingCents + cashSalesCents + inCents - outCents
    val soldCents get() = cashSalesCents + cardCents + transferCents + valeCents
}
data class CutRecord(val date: String, val userName: String, val expectedCents: Long, val countedCents: Long, val salesCount: Int,
                     val cardCents: Long, val transferCents: Long, val valeCents: Long, val notes: String) {
    val differenceCents get() = countedCents - expectedCents
}

/** Dinero que entra o sale de la caja sin ser venta: "apertura" (el fondo contado al abrirla), "entrada" o "salida". */
data class CashMovement(val date: String, val userName: String, val kind: String, val cents: Long, val reason: String)

data class SaleRecord(val id: Long, val date: String, val seller: String, val customer: String, val lines: List<CartLine>, val payment: Payment,
                      val voucher: String = "") {
    val totalCents get() = cartTotal(lines)
}

data class OrderItem(val id: Long, val productId: Long, val title: String, val details: String, val qty: Double, val priceCents: Long,
                     val discountCents: Long, val byWeight: Boolean) {
    val pricePending get() = productId == 0L && priceCents == 0L
    /** Con su descuento ya acordado: al cobrarlo no se le vuelven a aplicar promociones. */
    fun toCart() = CartLine(productId, title, priceCents, byWeight, qty, discountCents = discountCents,
        manualCents = discountCents, details = details)
}
/** Pedido de un cliente: "pendiente", "completado" (con su venta) o "cancelado". Con precios por acordar es una cotización. */
data class Order(val id: Long, val date: String, val seller: String, val customerId: Long, val customer: String, val phone: String,
                 val status: String, val saleId: Long, val items: List<OrderItem>) {
    val isQuote get() = items.any { it.pricePending }
    val totalCents get() = items.sumOf { it.toCart().totalCents }
}

/** Mesa con su visita abierta, si tiene ([sessionId] 0 = libre). Como DiningTable del POS: status "libre", "ocupada" o "cuenta". */
data class LocalTable(val id: Long, val name: String, val seats: Int, val sessionId: Long = 0, val status: String = "libre",
                      val waiter: String = "", val guests: Int = 0, val totalCents: Long = 0,
                      val waiterId: Long = 0, val kitchenPending: Int = 0, // platillos que cocina aún no termina
                      val joinedToId: Long = 0, val joinedToName: String = "", // juntada: su cuenta es la de esa mesa
                      val requests: Int = 0, val requestsVersion: Int = 0,     // lo que pide el cliente desde el menú web
                      val waiting: Boolean = false,                            // libre, con un pedido esperando mesero
                      val pendingCents: Long = 0,                              // preórdenes sin confirmar: aún no se cobran
                      val customerId: Long = 0, val customerDiner: String = "")

/** Platillo pedido en la mesa (por pieza: en mesa no se vende a granel), con nota para cocina. [id] 0 = aún no se envía. */
data class TableLine(val id: Long, val productId: Long, val title: String, val qty: Int, val priceCents: Long, val note: String = "",
                     val diner: String = "") { // quién lo pidió desde su teléfono
    val totalCents get() = qty * priceCents
    fun toCart(category: String = "") = CartLine(productId, title, priceCents, false, qty.toDouble(), category)
}

/** Lo que pidió el cliente desde el menú web, como TableRequest del POS. [raw]: renglones como se guardaron ({code, qty, note, diner}). */
data class TableRequest(val id: Long, val kind: String, val note: String, val lines: List<TableLine>, val raw: String)

/** Agrega al pedido por enviar: suma al renglón del mismo platillo sin nota, como el mesero de la app; hasta 99. */
fun addToOrder(draft: List<TableLine>, line: TableLine): List<TableLine> {
    val i = draft.indexOfFirst { it.productId == line.productId && it.note.isEmpty() }
    if (i < 0) return draft + line
    return draft.toMutableList().also { it[i] = it[i].copy(qty = minOf(99, it[i].qty + line.qty)) }
}
