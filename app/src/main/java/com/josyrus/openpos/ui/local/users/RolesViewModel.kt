package com.josyrus.openpos.ui.local.users

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.RoleRepository
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.Role
import com.josyrus.openpos.i18n.AppStrings

/** Roles personalizados (solo el administrador): la lista y el que se está editando. */
class RolesViewModel(private val me: LocalUser, private val roles: RoleRepository, private val strings: AppStrings) : ViewModel() {
    var list by mutableStateOf(roles.roles())
        private set
    var editing by mutableStateOf<Role?>(null) // id 0 = nuevo
        private set
    var name by mutableStateOf("")
    var perms by mutableStateOf(0L)
        private set
    /** Con candado: cada vez lo autoriza alguien con ese permiso. */
    var locked by mutableStateOf(0L)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun edit(r: Role) { editing = r; name = r.name; perms = r.perms; locked = r.locked; error = null }
    fun canEdit(r: Role) = me.role.canEdit(r)
    /** Nadie da permisos que no tiene. */
    fun canGive(bit: Long) = me.role.isAdmin || me.role.has(bit) && bit and (Perm.USERS or Perm.ROLES) == 0L
    fun create() = edit(Role(0, "", 0))
    fun close() { editing = null; error = null; list = roles.roles() }
    fun toggle(bit: Long) {
        perms = perms xor bit
        locked = if (perms and bit != 0L && bit and Perm.LOCKED_BY_DEFAULT != 0L) locked or bit else locked and bit.inv()
    }
    fun toggleLock(bit: Long) { locked = locked xor bit }

    fun save() {
        val id = editing?.id ?: return
        if (!me.role.canEdit(Role(id, name, perms, locked))) { error = strings(R.string.roles_too_much); return }
        error = roles.save(id, name, perms, locked)
        if (error == null) close()
    }

    fun delete() {
        error = roles.delete(editing?.id ?: return)
        if (error == null) close()
    }
}
