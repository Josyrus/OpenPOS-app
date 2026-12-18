package com.josyrus.openpos.ui.local.onboarding

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.local.UserRepository
import com.josyrus.openpos.domain.model.Role

/** Primera vez: quien instala crea la cuenta de administrador (sin contraseña de fábrica). */
class FirstAdminViewModel(private val users: UserRepository, private val settings: SettingsRepository, private val strings: AppStrings) : ViewModel() {
    var storeName by mutableStateOf("")
    var fullName by mutableStateOf("")
    var username by mutableStateOf("admin")
    var pass by mutableStateOf("")
    var pass2 by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
        private set

    val canCreate get() = storeName.isNotBlank() && fullName.isNotBlank() && username.isNotBlank() && pass.length >= 6

    /** true si quedó creada la tienda. */
    fun create(): Boolean {
        if (pass != pass2) { error = strings(R.string.onboarding_passwords_mismatch); return false }
        error = users.save(0, username, fullName, Role.Admin, true, pass)
        if (error != null) return false
        settings.set("store_name", storeName.trim())
        return true
    }
}
