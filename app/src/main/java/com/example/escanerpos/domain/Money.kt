package com.example.escanerpos.domain

/** Dinero en centavos: con Double, 0.1 + 0.2 no da 0.3 y los cortes no cuadrarían. */
object Money {
    fun format(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val abs = kotlin.math.abs(cents)
        return "$sign$${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }
    /** "12", "12.5", "12,50", "$12.50" → centavos; null si no es un importe válido. */
    fun parse(text: String): Long? {
        val t = text.trim().removePrefix("$").replace(',', '.')
        if (!Regex("^\\d{1,9}(\\.\\d{0,2})?$").matches(t)) return null
        return (t.toBigDecimal() * 100.toBigDecimal()).toLong()
    }
    /** Importes que manda el POS de escritorio (en pesos, con decimales): "$12.50". */
    fun formatPesos(v: Double) = "$" + "%.2f".format(java.util.Locale.US, v)
}
