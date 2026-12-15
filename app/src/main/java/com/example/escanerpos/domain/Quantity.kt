package com.example.escanerpos.domain

/** Cantidad tecleada: piezas enteras o kilos con hasta 3 decimales. */
fun parseQuantity(text: String, byWeight: Boolean): Double? {
    val q = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (q <= 0 || q > 100000) return null
    if (!byWeight && q % 1.0 != 0.0) return null
    return Math.round(q * 1000) / 1000.0
}

fun formatQty(q: Double) = if (q % 1.0 == 0.0) q.toLong().toString() else "%.3f".format(java.util.Locale.US, q).trimEnd('0')
