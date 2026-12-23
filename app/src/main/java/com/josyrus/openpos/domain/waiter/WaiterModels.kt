package com.josyrus.openpos.domain.waiter

/** Mesa como la manda el POS en /mesas. [joinedTo] >= 0: está juntada y su cuenta es la de esa mesa. */
data class WaiterTable(val id: Int, val name: String, val seats: Int, val status: String, val waiter: String,
                       val guests: Int, val total: Double, val mine: Boolean, val joinedTo: Int = -1,
                       val joinedToName: String = "", val requests: Int = 0,
                       val waiting: Boolean = false, // libre, con un cliente que ya armó su pedido
                       val requestsVersion: Int = 0, // cambia si el cliente quita algo de una preorden
                       val pendingTotal: Double = 0.0, // preórdenes sin confirmar: se muestran, aún no se cobran
                       val kitchenPending: Int = 0) // platillos que cocina aún no termina

/** Platillo en la pantalla del cocinero (/cocina): [done] = ya terminado, se queda en el ticket opaco. */
data class KitchenItem(val id: Int, val title: String, val qty: Int, val note: String, val done: Boolean)

/** Lo que pidió el cliente desde el menú web: preorden (se confirma con él), complementos (con [note]) o retirar platos. */
data class CustomerRequest(val id: Int, val kind: String, val note: String, val lines: List<RequestLine> = emptyList())

/** Renglón de una preorden: [code] sirve para mostrar la foto de la carta. */
data class RequestLine(val code: String, val title: String, val qty: Int, val price: Double, val note: String)

/** Platillo de la carta (/menu). */
data class MenuItem(val code: String, val title: String, val price: Double, val category: String, val thumb: ByteArray?,
                    val description: String = "")

/** Línea del pedido que todavía no se manda a cocina. */
data class DraftLine(val code: String, val title: String, val qty: Int = 1, val note: String = "")
