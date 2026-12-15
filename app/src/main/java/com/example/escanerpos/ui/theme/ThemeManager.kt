package com.example.escanerpos.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.escanerpos.data.local.SettingsRepository
import com.example.escanerpos.data.prefs.PosPreferences

/** Decide qué tema se pinta: el de la tienda del teléfono (sin PC) o el que manda el admin del POS (con PC). */
class ThemeManager(private val prefs: PosPreferences, private val settings: SettingsRepository) {
    @Volatile private var lastHeader = "" // el último aplicado: si no cambió, no se repinta nada

    /** Tema del POS: cada respuesta trae "X-Pos-Theme: #43a047 0" (1 = oscuro). Se guarda para abrir ya con esos colores. */
    fun applyPosHeader(header: String?) {
        if (header == null || header == lastHeader) return
        val parts = header.trim().split(' ')
        val accent = runCatching { Color(android.graphics.Color.parseColor(parts[0])) }.getOrNull() ?: return
        applyPosTheme(accent, parts.getOrNull(1) == "1")
        lastHeader = header
        prefs.posTheme = header
    }

    /**
     * El tema de cada modo: sin PC, el de la tienda del teléfono; con PC, el último que mandó el admin.
     * Se aplica antes de dibujar (al abrir o al cambiar de modo), nunca a media pantalla: si no, una parte
     * queda con los colores anteriores (texto oscuro sobre fondo oscuro).
     */
    fun applySaved(mode: String) {
        if (mode == "local") {
            if (settings.get("theme") == "Oscuro") { settings.set("theme", "Verde"); settings.set("theme_dark", "1") } // antes "Oscuro" era un tema
            applyNamedTheme(localTheme, localDark)
        } else {
            lastHeader = "" // para que applyPosHeader no lo salte por ser el mismo de antes
            applyPosHeader(prefs.posTheme ?: "#43a047 0")
        }
    }

    // --- Tema de la tienda del teléfono (Ajustes → Tema)
    val localTheme get() = settings.get("theme", "Verde")
    val localDark get() = settings.get("theme_dark") == "1"
    fun setLocal(theme: String, dark: Boolean) {
        settings.set("theme", theme); settings.set("theme_dark", if (dark) "1" else "0")
        applyNamedTheme(theme, dark)
    }
}
