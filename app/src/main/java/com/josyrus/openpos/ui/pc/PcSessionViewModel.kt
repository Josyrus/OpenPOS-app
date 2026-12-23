package com.josyrus.openpos.ui.pc

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.data.prefs.PosPreferences
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.data.remote.PosConfig
import com.josyrus.openpos.data.remote.PosJson
import com.josyrus.openpos.ui.pc.waiter.WaiterOrders
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Conexión con la PC y sesión del teléfono: a qué POS se habla, quién inició sesión y si es restaurante o comercio. */
class PcSessionViewModel(private val prefs: PosPreferences, private val apiFor: (PosConfig, String) -> PosApi) : ViewModel() {
    var config by mutableStateOf(prefs.config)
        private set
    var showSettings by mutableStateOf(!config.isComplete) // primera vez: a configurar
    var token by mutableStateOf(prefs.token)
        private set
    var userName by mutableStateOf(prefs.user)
        private set
    /** Restaurante: solo mesas, carta y ticket; en un restaurante no se escanea. null = todavía no se sabe. */
    var restaurant by mutableStateOf<Boolean?>(null)
        private set
    /** Cocinero: en vez de la pantalla del mesero, la de cocina. */
    var cook by mutableStateOf(false)
        private set
    var waiterOrders = WaiterOrders()
        private set

    val api get() = apiFor(config, token)

    @get:StringRes val title get() = if (showSettings) R.string.pc_title_settings else if (token.isEmpty()) R.string.common_sign_in_title
        else if (restaurant == true) (if (cook) R.string.pc_title_kitchen else R.string.pc_title_waiter) else R.string.pc_title_scanner

    fun setSession(newToken: String, name: String) {
        prefs.setSession(newToken, name)
        if (newToken != token) { waiterOrders = WaiterOrders(); restaurant = null } // otra sesión: pedidos y tipo de tienda de cero
        token = newToken
        userName = name
    }

    fun logout() {
        val old = api
        viewModelScope.launch { old.logout() } // sin red: el token muere al reiniciar el POS
        setSession("", "")
        showSettings = false // a iniciar sesión
    }

    fun saveConfig(saved: PosConfig) {
        prefs.config = saved
        if (saved != config) setSession("", "") // otro POS: otra sesión
        config = saved
        showSettings = false
    }

    /** Pregunta al POS si es restaurante; sin conexión reintenta. Corre mientras se muestra "Conectando…". */
    suspend fun detectStoreType() {
        while (restaurant == null && token.isNotEmpty()) {
            val reply = api.session()
            when {
                reply.status == 401 -> setSession("", "")
                reply.ok -> { cook = PosJson.isCook(reply.text); restaurant = PosJson.isRestaurant(reply.text) }
                reply.status != 0 -> restaurant = false // 409: comercio, y en la PC está otra persona
                else -> delay(3000) // sin conexión: reintenta
            }
        }
    }
}
