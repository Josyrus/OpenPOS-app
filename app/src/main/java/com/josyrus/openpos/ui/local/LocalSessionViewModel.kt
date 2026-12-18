package com.josyrus.openpos.ui.local

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.domain.model.LocalUser

/** La tienda del teléfono: si ya tiene administrador, y quién tiene la sesión abierta. */
class LocalSessionViewModel(private val users: UserRepository, private val settings: SettingsRepository) : ViewModel() {
    var hasUsers by mutableStateOf(users.hasUsers())
        private set

    val storeName get() = settings.storeName

    /** Se creó el primer administrador: a iniciar sesión. */
    fun onStoreCreated() { hasUsers = true }

    /** El usuario de la sesión si sigue activo (pudo desactivarse o borrarse). */
    fun activeUser(id: Long): LocalUser? = if (id == 0L) null else users.activeUser(id)
}
