package com.josyrus.openpos.domain

import com.josyrus.openpos.domain.model.LocalProduct
import java.text.SimpleDateFormat
import java.util.Locale

/** Productos en CSV, compatible con el que exporta e importa el POS de escritorio (ProductCsv.cpp): por peso, existencias en gramos y precio por kg. */
object ProductCsv {
    val FIELDS = listOf("Código de barras", "Título", "Descripción", "Categoría", "Precio", "Por peso", "Existencias",
        "Controlar inventario", "Existencias mínimas", "Activo")
    /** Tipos de campo personalizado; el valor se guarda en forma canónica: "12.5", "aaaa-mm-dd", "Sí"/"No". */
    val TYPES = listOf("texto", "numero", "fecha", "sino")
    private val YES = setOf("sí", "si", "s", "yes", "y", "true", "verdadero", "1", "x")
    private val NO = setOf("no", "n", "false", "falso", "0")
    private const val FORMULA = "=+-@"

    /** Separador , ; o tabulador, detectado de la cabecera. */
    fun parse(input: String): List<List<String>> {
        var text = input.removePrefix("\uFEFF")
        val header = text.substringBefore('\n')
        var sep = listOf(',', ';', '\t').maxByOrNull { c -> header.count { it == c } }!!
        if (text.startsWith("sep=")) { sep = text.getOrElse(4) { ',' }; text = text.substringAfter('\n') }
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() { row += cell.toString(); cell.clear() }
        fun endRow() { endCell(); rows += row; row = mutableListOf() }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c != '"' -> cell.append(c)
                quoted && text.getOrNull(i + 1) == '"' -> { cell.append(c); i++ }
                quoted -> quoted = false
                c == '"' -> quoted = true
                c == sep -> endCell()
                c == '\n' || c == '\r' -> { if (c == '\r' && text.getOrNull(i + 1) == '\n') i++; endRow() }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    fun toCsv(rows: List<List<String>>) = rows.joinToString("") { r -> r.joinToString(",") { escape(it) } + "\r\n" }

    private fun escape(value: String): String {
        var v = value
        if (Regex("^\\d{12,}$").matches(v)) v = "=\"$v\"" // si no, Excel lo muestra y lo guarda como 7.5E+12
        else if (v.isNotEmpty() && v[0] in FORMULA && v.toDoubleOrNull() == null) v = "'$v" // que Excel no lo ejecute como fórmula
        return if (v.any { it in "\",\n\r" }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    private fun clean(value: String): String {
        val v = value.trim()
        if (v.length >= 3 && v.startsWith("=\"") && v.endsWith('"')) return v.substring(2, v.length - 1)
        return if (v.length > 1 && v[0] == '\'' && v[1] in FORMULA) v.drop(1) else v
    }

    fun number(text: String): Double? = text.replace("$", "").replace(" ", "")
        .let { if ('.' in it) it.replace(",", "") else it.replace(',', '.') }.toDoubleOrNull()?.takeIf { it.isFinite() }

    private fun yesNo(b: Boolean) = if (b) "Sí" else "No"
    private fun plain(d: Double) = java.math.BigDecimal(d.toString()).stripTrailingZeros().toPlainString()

    fun row(p: LocalProduct, custom: List<String>): List<String> {
        val unit = if (p.byWeight) 1000 else 1
        return listOf(p.barcode, p.title, p.description, p.category, Money.format(p.priceCents).removePrefix("$"), yesNo(p.byWeight),
            plain(p.stock * unit), yesNo(p.trackStock), plain(p.minStock * unit), yesNo(p.active)) + custom.map { p.custom[it].orEmpty() }
    }

    /** El valor en forma canónica; null si no es del tipo. Vacío es válido. */
    fun normalize(type: String, value: String): String? {
        val v = value.trim()
        if (v.isEmpty()) return ""
        return when (type) {
            "numero" -> number(v)?.let(::plain)
            "sino" -> if (v.lowercase() in YES) "Sí" else if (v.lowercase() in NO) "No" else null
            "fecha" -> v.substringBefore(' ').let { day ->
                listOf("yyyy-MM-dd" to "\\d{4}-\\d{1,2}-\\d{1,2}", "dd/MM/yyyy" to "\\d{1,2}/\\d{1,2}/\\d{4}", "dd-MM-yyyy" to "\\d{1,2}-\\d{1,2}-\\d{4}")
                    .firstOrNull { Regex(it.second).matches(day) }
                    ?.let { (f, _) -> runCatching { SimpleDateFormat(f, Locale.US).apply { isLenient = false }.parse(day) }.getOrNull() }
                    ?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it) }
            }
            else -> v
        }
    }

    /**
     * Aplica una fila sobre [base] (el producto que ya existe, o uno nuevo). Celdas vacías conservan el valor actual.
     * [types]: campos personalizados que hay; una columna desconocida se ignora. null = la fila no sirve.
     */
    fun apply(base: LocalProduct, headers: List<String>, row: List<String>, types: Map<String, String>): LocalProduct? {
        var p = base
        val values = headers.mapIndexed { i, h -> h.trim() to clean(row.getOrElse(i) { "" }) }.filter { it.second.isNotEmpty() }.toMap()
        fun get(field: Int) = values.entries.firstOrNull { it.key.equals(FIELDS[field], true) }?.value
        fun yes(field: Int, old: Boolean) = get(field)?.let { it.lowercase() in YES } ?: old
        fun num(field: Int): Double? = get(field)?.let { number(it) ?: return@let Double.NaN }
        val byWeight = yes(5, p.byWeight)
        val unit = if (byWeight) 1000.0 else 1.0
        val price = num(4); val stock = num(6); val min = num(8)
        if (listOfNotNull(price, stock, min).any { it.isNaN() }) return null
        val barcode = get(0) ?: p.barcode
        if (Regex("^\\d+([.,]\\d+)?E\\+?\\d+$", RegexOption.IGNORE_CASE).matches(barcode)) return null // Excel lo volvió notación científica
        p = p.copy(barcode = barcode, title = get(1) ?: p.title, description = get(2) ?: p.description, category = get(3) ?: p.category,
            priceCents = price?.let { Math.round(it * 100) } ?: p.priceCents, byWeight = byWeight, stock = stock?.div(unit) ?: p.stock,
            trackStock = yes(7, p.trackStock), minStock = min?.div(unit) ?: p.minStock, active = yes(9, p.active),
            custom = p.custom + values.filterKeys { it in types }.mapNotNull { (k, v) -> normalize(types.getValue(k), v)?.let { k to it } })
        return p.takeIf { it.title.isNotBlank() && it.priceCents > 0 }
    }
}
