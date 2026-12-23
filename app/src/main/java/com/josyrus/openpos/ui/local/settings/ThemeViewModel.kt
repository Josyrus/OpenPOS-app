package com.josyrus.openpos.ui.local.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.domain.ThemeFile
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.ui.theme.ThemeManager

/** Tema: color, claro u oscuro, y cuadros o lista al vender. Se guarda en este teléfono. */
class ThemeViewModel(private val themes: ThemeManager, private val settings: SettingsRepository,
                     private val read: (Uri, Int) -> String?) : ViewModel() {
    /** Nombre del tema personalizado cargado; null si no hay. */
    var customName by mutableStateOf(themes.custom?.name)
        private set
    /** Por qué no se cargó el último archivo. */
    var error by mutableStateOf<ThemeFile.Parsed.Bad?>(null)
        private set

    fun loadCustom(uri: Uri) {
        val json = read(uri, ThemeFile.MAX_BYTES)
        when (val r = if (json == null) ThemeFile.Parsed.Bad(com.josyrus.openpos.R.string.theme_err_not_theme) else themes.loadCustom(json)) {
            is ThemeFile.Parsed.Ok -> { error = null; customName = r.theme.name; theme = ThemeManager.CUSTOM }
            is ThemeFile.Parsed.Bad -> error = r
        }
    }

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
