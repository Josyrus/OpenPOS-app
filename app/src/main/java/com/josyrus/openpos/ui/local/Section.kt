package com.josyrus.openpos.ui.local

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.Role

/** Secciones, como la barra lateral del POS de escritorio; cada una con el permiso que pide allá. */
enum class Section(@StringRes val label: Int) {
    Sell(R.string.common_sell), Cut(R.string.section_cut), Products(R.string.section_products), Users(R.string.section_users),
    Config(R.string.section_settings);

    fun allowed(role: Role) = when (this) {
        Sell, Cut -> true
        Products -> role.canManageProducts
        Users -> role.canManageUsers
        Config -> role.canEditStore
    }
}
