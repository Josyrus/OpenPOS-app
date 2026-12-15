package com.example.escanerpos.ui.local.users

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.UserRepository
import com.example.escanerpos.domain.model.LocalUser

/** Lista de usuarios; abre el editor (nuevo o existente). */
class UsersViewModel(private val users: UserRepository) : ViewModel() {
    var list by mutableStateOf(users.users())
        private set
    var editing by mutableStateOf<LocalUser?>(null)
        private set
    var creating by mutableStateOf(false)
        private set
    val editorOpen get() = editing != null || creating

    fun edit(u: LocalUser) { editing = u }
    fun create() { creating = true }
    fun closeEditor() { editing = null; creating = false; list = users.users() }
}
