package com.josyrus.openpos.data.remote

import android.util.Base64
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.pc.PcTicket
import com.josyrus.openpos.domain.pc.ProductInfo
import com.josyrus.openpos.domain.pc.Suggestion
import com.josyrus.openpos.domain.pc.TicketLine
import com.josyrus.openpos.domain.waiter.CustomerRequest
import com.josyrus.openpos.domain.waiter.DraftLine
import com.josyrus.openpos.domain.waiter.KitchenItem
import com.josyrus.openpos.domain.waiter.MenuItem
import com.josyrus.openpos.domain.waiter.OrderDraft
import com.josyrus.openpos.domain.waiter.RequestLine
import com.josyrus.openpos.domain.waiter.WaiterTable
import org.json.JSONArray
import org.json.JSONObject

/** Traduce el JSON del POS a los modelos de la app (y el pedido a JSON). null = respuesta inesperada. */
object PosJson {
    /** Foto que manda el POS en base64 (vacía si no tiene). */
    fun thumb(base64: String): ByteArray? =
        if (base64.isEmpty()) null else runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()

    private inline fun <T> JSONArray.map(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }

    /** Token y nombre de la sesión que dio /login. */
    fun login(text: String): Pair<String, String>? = runCatching { JSONObject(text).let { it.getString("token") to it.getString("user") } }.getOrNull()

    fun isRestaurant(text: String) = runCatching { JSONObject(text).optBoolean("restaurant") }.getOrDefault(false)
    fun isCook(text: String) = runCatching { JSONObject(text).optBoolean("cook") }.getOrDefault(false)
    fun canManageProducts(text: String) = runCatching { JSONObject(text).getBoolean("canManageProducts") }.getOrDefault(false)

    fun ticket(text: String): PcTicket? = runCatching {
        val o = JSONObject(text)
        PcTicket(o.getJSONArray("lines").map { TicketLine(it.getString("title"), it.getDouble("qty"), it.getBoolean("byWeight"), it.getDouble("total")) },
            o.getDouble("total"))
    }.getOrNull()

    fun suggestions(text: String): List<Suggestion> = runCatching {
        JSONArray(text).map { o ->
            Suggestion(o.getString("code"), "${o.getString("title")} · " + Money.formatPesos(o.getDouble("price")) +
                (if (o.getBoolean("soldByWeight")) "/kg" else ""), thumb(o.optString("thumb")))
        }
    }.getOrDefault(emptyList())

    fun product(code: String, text: String): ProductInfo? = runCatching {
        val o = JSONObject(text)
        ProductInfo(code, o.getString("title"), o.getDouble("stock"), o.getBoolean("soldByWeight"),
            o.getString("user"), o.getBoolean("canEditPhoto"), o.optDouble("price", 0.0),
            o.optString("category"), o.optBoolean("active", true), thumb(o.optString("thumb")))
    }.getOrNull()

    fun menu(text: String): List<MenuItem>? = runCatching {
        JSONArray(text).map { o ->
            MenuItem(o.getString("code"), o.getString("title"), o.getDouble("price"), o.optString("category"),
                thumb(o.optString("thumb")), o.optString("description"))
        }
    }.getOrNull()

    fun tables(text: String): List<WaiterTable>? = runCatching {
        JSONArray(text).map { o ->
            WaiterTable(o.getInt("id"), o.getString("name"), o.getInt("seats"), o.getString("status"), o.optString("waiter"),
                o.optInt("guests"), o.optDouble("total", 0.0), o.optBoolean("mine"), o.optInt("joinedTo", -1),
                o.optString("joinedToName"), o.optInt("requests"), o.optBoolean("waiting"), o.optInt("requestsVersion"),
                o.optDouble("pendingTotal", 0.0), o.optInt("kitchenPending"))
        }
    }.getOrNull()

    /** /mesa: lo que pide el cliente y lo que ya está en cocina (como texto de renglón). */
    fun tableDetail(text: String): Pair<List<CustomerRequest>, List<String>>? = runCatching {
        val o = JSONObject(text)
        requests(o) to o.getJSONArray("items").map { sentItem ->
            OrderDraft.sentLine(sentItem.getDouble("qty").toLong(), sentItem.getString("title"), sentItem.getDouble("price"), sentItem.optString("note"))
        }
    }.getOrNull()

    /** /cocina: todo lo pedido en la mesa, con lo ya terminado. */
    fun kitchen(text: String): List<KitchenItem>? = runCatching {
        JSONObject(text).getJSONArray("items").map {
            KitchenItem(it.getInt("id"), it.getString("title"), it.getDouble("qty").toInt(), it.optString("note"), it.optBoolean("done"))
        }
    }.getOrNull()

    private fun requests(json: JSONObject): List<CustomerRequest> = json.optJSONArray("requests")?.map { o ->
        val lines = o.optJSONArray("lines")?.map {
            RequestLine(it.optString("code"), it.getString("title"), it.getDouble("qty").toInt(), it.optDouble("price", 0.0), it.optString("note"))
        }.orEmpty()
        CustomerRequest(o.getInt("id"), o.getString("kind"), o.optString("note"), lines)
    }.orEmpty()

    /** Cuerpo de POST /mesa/pedido. */
    fun order(lines: List<DraftLine>): String = JSONArray(lines.map {
        JSONObject().put("code", it.code).put("qty", it.qty).put("note", it.note)
    }).toString()
}
