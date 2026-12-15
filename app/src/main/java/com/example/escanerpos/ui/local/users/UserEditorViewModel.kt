package com.example.escanerpos.ui.local.users

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.UserRepository
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.domain.model.Role

/** Alta o edición de un usuario. Nadie cambia su propio rol ni se desactiva: evita quedarse sin administrador. */
class UserEditorViewModel(val me: LocalUser, val initial: LocalUser?, private val users: UserRepository) : ViewModel() {
    val self = initial?.id == me.id
    var username by mutableStateOf(initial?.username ?: "")
    var fullName by mutableStateOf(initial?.fullName ?: "")
    var role by mutableStateOf(initial?.role ?: Role.Vendedor)
    var active by mutableStateOf(initial?.active ?: true)
    var pass by mutableStateOf("")
    var confirmDelete by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
        private set

    private val passOk get() = if (initial == null) pass.length >= 6 else pass.isEmpty() || pass.length >= 6
    val canSave get() = username.isNotBlank() && fullName.isNotBlank() && passOk

    /** true si se guardó. */
    fun save(): Boolean {
        error = users.save(initial?.id ?: 0, username, fullName, role, active, pass)
        return error == null
    }

    /** true si se borró (solo si no tiene ventas ni cortes). */
    fun delete(): Boolean {
        confirmDelete = false
        error = users.delete(initial!!.id)
        return error == null
    }
}
