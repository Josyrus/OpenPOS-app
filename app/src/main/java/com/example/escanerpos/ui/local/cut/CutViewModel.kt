package com.example.escanerpos.ui.local.cut

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.CashCutRepository
import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.model.LocalUser

/** Corte de caja: lo vendido desde el último corte, contra el efectivo contado; y los cortes anteriores. */
class CutViewModel(private val user: LocalUser, private val cuts: CashCutRepository) : ViewModel() {
    var summary by mutableStateOf(cuts.pending())
        private set
    var history by mutableStateOf(cuts.history())
        private set
    var counted by mutableStateOf("")
        private set
    var result by mutableStateOf<String?>(null)
        private set

    val countedCents get() = Money.parse(counted)
    val canCut get() = countedCents != null && summary.salesCount > 0

    fun onCounted(v: String) { counted = v; result = null }

    fun cut() {
        val countedCents = countedCents ?: return
        cuts.save(user, summary, countedCents)
        val diff = countedCents - summary.expectedCents
        result = when {
            diff == 0L -> "Cuadra exacto."
            diff > 0 -> "Sobran ${Money.format(diff)}."
            else -> "Faltan ${Money.format(-diff)}."
        }
        counted = ""
        summary = cuts.pending()
        history = cuts.history()
    }
}
