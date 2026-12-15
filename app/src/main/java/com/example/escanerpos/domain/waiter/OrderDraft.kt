package com.example.escanerpos.domain.waiter

import com.example.escanerpos.domain.Money

/** Reglas del pedido del mesero que aún no se manda a cocina. El POS acepta de 1 a 99 por renglón. */
object OrderDraft {
    private const val MAX = 99

    /** Suma [n] del platillo al pedido: misma línea si ya está sin nota, hasta 99. */
    fun add(draft: List<DraftLine>, item: MenuItem, n: Int = 1): List<DraftLine> {
        val i = draft.indexOfFirst { it.code == item.code && it.note.isEmpty() }
        return if (i < 0) draft + DraftLine(item.code, item.title, minOf(MAX, n))
        else draft.toMutableList().also { it[i] = it[i].copy(qty = minOf(MAX, it[i].qty + n)) }
    }

    fun increment(draft: List<DraftLine>, i: Int) = draft.toMutableList().also { it[i] = it[i].copy(qty = minOf(MAX, it[i].qty + 1)) }

    /** Uno menos; si era el último, se quita el renglón. */
    fun decrement(draft: List<DraftLine>, i: Int) =
        if (draft[i].qty > 1) draft.toMutableList().also { it[i] = it[i].copy(qty = it[i].qty - 1) }
        else draft.filterIndexed { j, _ -> j != i }

    fun setNote(draft: List<DraftLine>, i: Int, note: String) =
        draft.toMutableList().also { if (i < it.size) it[i] = it[i].copy(note = note.trim()) }

    /** Renglón de "ya en cocina", igual venga del POS o se muestre antes de que el POS conteste. */
    fun sentLine(qty: Long, title: String, price: Double, note: String) =
        "$qty × $title  ${Money.formatPesos(qty * price)}" + if (note.isNotEmpty()) "\n   $note" else ""
}
