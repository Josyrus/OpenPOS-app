package com.josyrus.openpos.ui.local.cut

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.CashCutRepository
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.remote.Telegram
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.i18n.AppStrings

/** Corte de caja de quien tiene la sesión: abrirla, entradas y salidas, y contar el efectivo contra lo que debe haber. */
class CutViewModel(private val user: LocalUser, private val cuts: CashCutRepository, settings: SettingsRepository,
                   private val telegram: Telegram, private val strings: AppStrings) : ViewModel() {
    var summary by mutableStateOf(cuts.pending(user))
        private set
    var open by mutableStateOf(cuts.isOpen(user))
        private set
    var history by mutableStateOf(cuts.history(user))
        private set
    var counted by mutableStateOf("")
        private set
    var notes by mutableStateOf("")
    var result by mutableStateOf<String?>(null)
        private set

    /** Corte a ciegas: se cuenta sin ver lo esperado, para no "cuadrar" a mano; después de guardarlo se muestra la diferencia. */
    val blind = settings.get("blind_cut") == "1" && !user.role.has(Perm.CUT_EXPECTED)
    val countedCents get() = Money.parse(counted)
    val canCut get() = open && countedCents != null

    fun onCounted(v: String) { counted = v; result = null }

    fun reload() { summary = cuts.pending(user); open = cuts.isOpen(user); history = cuts.history(user) }

    /** [out]: salida de efectivo; si no, entrada. */
    fun move(out: Boolean, cents: Long, reason: String) {
        cuts.move(user, if (out) "salida" else "entrada", cents, reason)
        telegram.notify(strings(if (out) R.string.cut_cash_out else R.string.cut_cash_in), user.fullName, Money.format(cents), reason)
        reload()
    }

    fun cut() {
        val countedCents = countedCents ?: return
        val s = cuts.pending(user) // por si entró una venta mientras se contaba
        cuts.save(user, s, countedCents, notes)
        val diff = countedCents - s.expectedCents
        result = when {
            diff == 0L -> strings(R.string.cut_exactly_balanced)
            diff > 0 -> strings(R.string.cut_over, Money.format(diff))
            else -> strings(R.string.cut_short, Money.format(-diff))
        }
        telegram.notify(strings(R.string.section_cut), user.fullName, strings(R.string.cut_sales_counted, s.salesCount, Money.format(s.expectedCents), Money.format(countedCents)),
            result!!, notes)
        counted = ""; notes = ""
        reload()
    }
}
