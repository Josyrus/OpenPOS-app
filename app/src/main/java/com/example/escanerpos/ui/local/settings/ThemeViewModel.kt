package com.example.escanerpos.ui.local.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.escanerpos.data.local.SettingsRepository
import com.example.escanerpos.ui.theme.ThemeManager

/** Tema: color, claro u oscuro, y cuadros o lista al vender. Se guarda en este teléfono. */
class ThemeViewModel(private val themes: ThemeManager, private val settings: SettingsRepository) : ViewModel() {
    var theme by mutableStateOf(themes.localTheme)
        private set
    var dark by mutableStateOf(themes.localDark)
        private set
    var asList by mutableStateOf(settings.get("sell_view") == "list")
        private set

    fun pickTheme(label: String) { theme = label; themes.setLocal(label, dark) }
    fun changeDark(on: Boolean) { dark = on; themes.setLocal(theme, on) }
    fun setList(on: Boolean) { asList = on; settings.set("sell_view", if (on) "list" else "grid") }
}
