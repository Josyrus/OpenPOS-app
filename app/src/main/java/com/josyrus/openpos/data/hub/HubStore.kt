package com.josyrus.openpos.data.hub

import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.LocalTable
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.TableLine
import com.josyrus.openpos.domain.model.TableRequest
import com.josyrus.openpos.domain.waiter.KitchenItem

/** Lo que el teléfono central necesita de su base para atender a los otros teléfonos (ver LocalHubStore). */
interface HubStore {
    val restaurant: Boolean
    fun login(username: String, password: String): LocalUser?
    fun activeUser(id: Long): LocalUser?
    fun passwordHash(id: Long): String
    fun tables(): List<LocalTable>
    /** La carta: activos y no a granel. */
    fun menu(): List<LocalProduct>
    /** Foto chica en base64 para la carta del mesero; "" sin foto. */
    fun thumb(productId: Long): String
    fun product(code: String): LocalProduct?
    fun open(tableId: Long, waiter: LocalUser, guests: Int): Boolean
    fun items(sessionId: Long): List<TableLine>
    fun kitchenItems(sessionId: Long): List<KitchenItem>
    /** false si la visita ya se cerró. */
    fun addItems(sessionId: Long, lines: List<TableLine>): Boolean
    fun requestBill(sessionId: Long): Boolean
    fun markDone(sessionId: Long, itemId: Long): Boolean
    /** Código de barras de un producto. */
    fun code(productId: Long): String
    /** Lo que pide el cliente desde el menú web (ver TableRepository). */
    fun requests(sessionId: Long): List<TableRequest>
    fun confirmPreorder(sessionId: Long, requestId: Long): List<TableLine>?
    fun resolveRequest(sessionId: Long, requestId: Long): Boolean
    fun setPreorder(sessionId: Long, requestId: Long, json: String): Boolean
    fun setCustomer(sessionId: Long, customerId: Long, diner: String): Boolean
    /** Comanda a cocina: null = no hay impresora (cocina usa su pantalla), true/false = si se imprimió. */
    fun printKitchen(table: LocalTable, lines: List<TableLine>): Boolean?
}
