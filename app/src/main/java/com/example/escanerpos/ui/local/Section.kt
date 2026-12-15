package com.example.escanerpos.ui.local

import com.example.escanerpos.domain.model.Role

/** Secciones, como la barra lateral del POS de escritorio; cada una con el permiso que pide allá. */
enum class Section(val label: String) {
    Sell("Vender"), Cut("Corte"), Products("Productos"), Users("Usuarios"), Config("Ajustes");

    fun allowed(role: Role) = when (this) {
        Sell, Cut -> true
        Products -> role.canManageProducts
        Users -> role.canManageUsers
        Config -> role.canEditStore
    }
}
