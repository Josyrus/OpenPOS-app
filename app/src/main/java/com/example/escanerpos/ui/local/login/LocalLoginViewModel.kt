package com.example.escanerpos.ui.local.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.UserRepository
import com.example.escanerpos.domain.model.LocalUser

/** Inicio de sesión local. Como en el POS: tras 5 fallos seguidos, 30 s sin intentos. */
class LocalLoginViewModel(private val users: UserRepository, private val clock: () -> Long = System::currentTimeMillis) : ViewModel() {
    var username by mutableStateOf("")
        private set
    var pass by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var failures = 0
    private var lockedUntil = 0L

    fun onUsername(v: String) { username = v; error = null }
    fun onPass(v: String) { pass = v; error = null }
    val canLogin get() = username.isNotBlank() && pass.isNotEmpty()

    fun login(): LocalUser? {
        if (clock() < lockedUntil) { error = "Demasiados intentos: espera 30 segundos"; return null }
        val u = users.login(username, pass)
        if (u != null) { failures = 0; return u }
        pass = ""
        if (++failures >= 5) { failures = 0; lockedUntil = clock() + 30_000 }
        error = "Usuario o contraseña incorrectos"
        return null
    }
}
