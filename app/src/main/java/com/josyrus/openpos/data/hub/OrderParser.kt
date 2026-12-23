package com.josyrus.openpos.data.hub

import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.domain.model.TableLine
import org.json.JSONArray
import org.json.JSONObject

/** Pedido llegado por red [{"code","qty","note","diner"}]: entrada no confiable, mismas reglas que RestaurantRepository::parseOrder. */
object OrderParser {
    /** Aviso como excepción, para cortar la validación en el renglón con problema. */
    class Problem(val reply: HubReply) : Exception()

    fun simplified(s: String) = s.trim().replace(Regex("\\s+"), " ")

    fun parse(body: String, product: (String) -> LocalProduct?): Result<List<TableLine>> = runCatching {
        fun fail(key: String, spanish: String, vararg args: String): Nothing = throw Problem(HubApi.message(400, key, spanish, *args))
        fun size(): Nothing = fail("ORDER_SIZE", "El pedido debe tener de 1 a 50 líneas")
        val array = runCatching { JSONArray(body) }.getOrNull() ?: size()
        if (array.length() !in 1..50) size()
        (0 until array.length()).map { i ->
            val o = array.optJSONObject(i) ?: size()
            val code = o.optString("code")
            val qty = o.optInt("qty")
            val note = simplified(o.optString("note"))
            val diner = simplified(o.optString("diner"))
            if (diner.length > 20) fail("DINER_NAME_TOO_LONG", "El nombre para la cuenta es muy largo (máximo 20 letras)")
            if (!Regex("^[A-Za-z0-9._-]{1,64}$").matches(code)) fail("INVALID_PRODUCT_CODE", "Código no válido: %1", code.take(40))
            val p = product(code)?.takeIf { it.active } ?: fail("PRODUCT_UNAVAILABLE", "Ya no está disponible el producto %1", code)
            if (p.byWeight) fail("SOLD_BY_WEIGHT", "%1 se vende a granel: no se puede pedir en mesa", p.title)
            if (qty !in 1..99) fail("INVALID_QUANTITY_FOR", "Cantidad no válida para %1", p.title)
            if (note.length > 100) fail("NOTE_TOO_LONG", "La nota es muy larga (máximo 100 letras)")
            TableLine(0, p.id, p.title, qty, p.priceCents, note, diner)
        }
    }

    fun problem(e: Throwable) = (e as? Problem)?.reply ?: HubApi.message(400, "ORDER_SIZE", "El pedido debe tener de 1 a 50 líneas")

    /** Los renglones ya validados, como se guardan. */
    fun toJson(lines: List<TableLine>, code: (Long) -> String): String = JSONArray(lines.map {
        JSONObject().put("code", code(it.productId)).put("qty", it.qty).put("note", it.note).put("diner", it.diner)
    }).toString()

    fun objects(json: String): List<JSONObject> = runCatching { JSONArray(json).let { a -> (0 until a.length()).map(a::getJSONObject) } }.getOrDefault(emptyList())
}
