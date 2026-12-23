package com.josyrus.openpos.ui.local

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.model.CartLine
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalUser

/** El ticket en curso: sigue ahí al cambiar de sección, como en el POS. [orderId]: el pedido que se está cobrando. */
class SaleDraft {
    var lines by mutableStateOf(listOf<CartLine>())
    var customer by mutableStateOf<Customer?>(null)
    var voucher by mutableStateOf<Voucher?>(null)
    var orderId by mutableStateOf(0L)
    fun clear() { lines = emptyList(); customer = null; voucher = null; orderId = 0 }
}

/** La tienda del teléfono: si ya tiene administrador, y quién tiene la sesión abierta. */
class LocalSessionViewModel(private val users: UserRepository, private val settings: SettingsRepository) : ViewModel() {
    var hasUsers by mutableStateOf(users.hasUsers())
        private set
    val draft = SaleDraft()

    val storeName get() = settings.storeName
    /** Modo restaurante (Ajustes › Tienda): agrega Mesas, como en el POS. */
    val restaurant get() = settings.get("restaurant") == "1"
    /** Teléfono central encendido en Ajustes (solo cuenta en restaurante). */
    val hubEnabled get() = restaurant && settings.get("hub") == "1"

    /** Lo que ve este usuario en la barra. */
    fun sections(user: LocalUser) = Section.visible(user.role, restaurant, settings.get("hidden_sections").split(',').toSet())

    /** Se creó el primer administrador: a iniciar sesión. */
    fun onStoreCreated() { hasUsers = true }

    /** El usuario de la sesión si sigue activo (pudo desactivarse o borrarse). */
    fun activeUser(id: Long): LocalUser? = if (id == 0L) null else users.activeUser(id)
}
