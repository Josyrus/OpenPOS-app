package com.example.escanerpos.ui.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.prefs.PosPreferences
import com.example.escanerpos.ui.theme.ThemeManager

/** Cómo se usa la app: tienda completa en el teléfono ("local"), o extensión de la PC ("pc"). Se elige la primera vez. */
class AppViewModel(private val prefs: PosPreferences, private val theme: ThemeManager) : ViewModel() {
    var mode by mutableStateOf(prefs.appMode)
        private set

    fun choose(m: String) {
        prefs.appMode = m
        theme.applySaved(m)
        mode = m
    }
}
