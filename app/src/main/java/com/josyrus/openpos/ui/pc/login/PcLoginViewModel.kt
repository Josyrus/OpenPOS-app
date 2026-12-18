package com.josyrus.openpos.ui.pc.login

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.data.remote.PosJson
import kotlinx.coroutines.launch

/** Inicio de sesión con el usuario y contraseña del POS. */
class PcLoginViewModel(private val api: PosApi, private val strings: AppStrings) : ViewModel() {
    var user by mutableStateOf("")
        private set
    var pass by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    val canSubmit get() = user.isNotBlank() && pass.isNotEmpty() && !busy

    fun onUser(v: String) { user = v; error = null }
    fun onPass(v: String) { pass = v; error = null }

    fun submit(onLoggedIn: (token: String, user: String) -> Unit) {
        if (!canSubmit) return
        viewModelScope.launch {
            busy = true
            val reply = api.login(user, pass)
            busy = false
            val session = if (reply.ok) PosJson.login(reply.text) else null
            if (session != null) onLoggedIn(session.first, session.second)
            else error = if (reply.ok) strings(R.string.common_unexpected_reply) else reply.text
        }
    }
}
