package com.josyrus.openpos.ui.local.users

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.RoleRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.device.photo.PhotoProcessor
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Role
import java.io.File

/** Alta o edición de un usuario. Nadie cambia su propio rol ni se desactiva: evita quedarse sin administrador. */
class UserEditorViewModel(val me: LocalUser, val initial: LocalUser?, private val users: UserRepository,
                          roles: RoleRepository) : ViewModel() {
    val self = initial?.id == me.id
    /** Los roles que puede dar: el admin todos (y hacer otro administrador); con Usuarios, los que tienen menos que él. */
    val choices = roles.roles().filter(me.role::canAssign) + listOfNotNull(Role.Admin.takeIf { me.role.isAdmin })
    var username by mutableStateOf(initial?.username ?: "")
    var fullName by mutableStateOf(initial?.fullName ?: "")
    var role by mutableStateOf(initial?.role ?: choices.firstOrNull())
    var active by mutableStateOf(initial?.active ?: true)
    var pass by mutableStateOf("")
    var confirmDelete by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
        private set

    private val passOk get() = if (initial == null) pass.length >= 6 else pass.isEmpty() || pass.length >= 6
    val canSave get() = username.isNotBlank() && fullName.isNotBlank() && passOk && role != null

    /** Foto para el menú web de clientes ("te atiende…"). */
    var photo by mutableStateOf(initial?.let { users.photo(it.id) })
        private set
    fun onPhoto(file: File) { PhotoProcessor.productPhoto(file)?.let { photo = it; users.setPhoto(initial!!.id, it) } }

    /** true si se guardó. */
    fun save(): Boolean {
        // El propio rol no cambia: así el administrador nunca se queda sin sus permisos.
        val r = if (self) initial!!.role else role?.takeIf { it in choices } ?: return false
        error = users.save(initial?.id ?: 0, username, fullName, r, active, pass)
        return error == null
    }

    /** true si se borró (solo si no tiene ventas ni cortes). */
    fun delete(): Boolean {
        confirmDelete = false
        error = users.delete(initial!!, me)
        return error == null
    }
}
