package com.josyrus.openpos.domain.model

import androidx.annotation.StringRes
import com.josyrus.openpos.R

/** Mismos roles y permisos que el POS de escritorio. */
enum class Role(@StringRes val label: Int) {
    Admin(R.string.role_admin), Gerente(R.string.role_manager), Vendedor(R.string.role_cashier);

    val canManageProducts get() = this != Vendedor
    val canManageUsers get() = this != Vendedor
    val canEditStore get() = this == Admin
    /** El admin maneja a todos; el gerente solo a vendedores (como UserManagementWidget). */
    fun canManage(target: Role) = this == Admin || (this == Gerente && target == Vendedor)
    /** Roles que puede dar al crear o editar a alguien. */
    val assignable get() = when (this) { Admin -> entries; Gerente -> listOf(Vendedor); Vendedor -> emptyList() }
}
