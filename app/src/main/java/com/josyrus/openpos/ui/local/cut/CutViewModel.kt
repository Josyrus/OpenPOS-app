package com.josyrus.openpos.ui.local.cut

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalUser

/** Corte de caja: lo vendido desde el último corte, contra el efectivo contado; y los cortes anteriores. */
class CutViewModel(private val user: LocalUser, private val cuts: CashCutRepository, private val strings: AppStrings) : ViewModel() {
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
            diff == 0L -> strings(R.string.cut_exactly_balanced)
            diff > 0 -> strings(R.string.cut_over, Money.format(diff))
            else -> strings(R.string.cut_short, Money.format(-diff))
        }
        counted = ""
        summary = cuts.pending()
        history = cuts.history()
    }
}
