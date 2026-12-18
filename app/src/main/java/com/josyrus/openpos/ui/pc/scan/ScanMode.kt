package com.josyrus.openpos.ui.pc.scan

import androidx.annotation.StringRes
import com.josyrus.openpos.R

/**
 * Qué hace un código escaneado. Todo se registra en el POS a nombre de quien tenga la sesión abierta allá.
 * [managersOnly]: solo gerente y administrador, como la pantalla Productos del POS; al vendedor ni se le muestra.
 */
enum class ScanMode(@StringRes val label: Int, @StringRes val hint: Int, val managersOnly: Boolean = false) {
    Sell(R.string.common_sell, R.string.scan_hint_sell),
    Refund(R.string.scan_return, R.string.scan_hint_refund),
    Stock(R.string.scan_mode_stock, R.string.scan_hint_stock, true),
    Edit(R.string.scan_mode_edit, R.string.scan_hint_edit, true),
    Label(R.string.scan_label, R.string.scan_hint_label);
}
