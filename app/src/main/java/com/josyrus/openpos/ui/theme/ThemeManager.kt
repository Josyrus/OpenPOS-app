package com.josyrus.openpos.ui.theme

import androidx.compose.ui.graphics.Color
import com.josyrus.openpos.domain.ThemeColors
import com.josyrus.openpos.domain.ThemeFile
import com.josyrus.openpos.data.local.SettingsRepository
import com.josyrus.openpos.data.prefs.PosPreferences

/** Decide qué tema se pinta: el de la tienda del teléfono (sin PC) o el que manda el admin del POS (con PC). */
class ThemeManager(private val prefs: PosPreferences, private val settings: SettingsRepository) {
    @Volatile private var lastHeader = "" // el último aplicado: si no cambió, no se repinta nada

    /**
     * Tema del POS: cada respuesta trae "X-Pos-Theme: #43a047 0" (1 = oscuro). Con tema personalizado siguen
     * fondo, superficie, texto, secundario y borde. Se guarda para abrir ya con esos colores.
     */
    fun applyPosHeader(header: String?) {
        if (header == null || header == lastHeader) return
        val parts = header.trim().split(' ')
        val hex = parts.map { p -> p.takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) }?.substring(1)?.toInt(16) }
        val accent = hex.getOrNull(0)?.let { Color(0xFF000000.toInt() or it) } ?: return
        val custom = if (hex.size >= 7 && hex.drop(2).all { it != null })
            ThemeColors(window = hex[2], surface = hex[3], text = hex[4], muted = hex[5], border = hex[6]) else null
        applyPosTheme(accent, parts.getOrNull(1) == "1", custom)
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
            if (settings.get("theme") == "Oscuro") { settings.set("theme", "Naranja"); settings.set("theme_dark", "1") } // antes "Oscuro" era un tema
            applyLocal(localTheme, localDark)
        } else {
            lastHeader = "" // para que applyPosHeader no lo salte por ser el mismo de antes
            applyPosHeader(prefs.posTheme?.takeIf { prefs.config.isComplete } ?: "#ef6c00 0") // sin conectar aún: el predeterminado
        }
    }

    // --- Tema de la tienda del teléfono (Ajustes → Tema)
    val localTheme get() = settings.get("theme", "Naranja") // el mismo predeterminado que el POS
    val localDark get() = settings.get("theme_dark") == "1"
    fun setLocal(theme: String, dark: Boolean) {
        settings.set("theme", theme); settings.set("theme_dark", if (dark) "1" else "0")
        applyLocal(theme, dark)
    }

    // --- Tema personalizado: un archivo .opostema que solo cambia colores (ver ThemeFile). Se guarda una copia.
    val custom: ThemeFile? get() = (ThemeFile.parse(settings.get("theme_custom")) as? ThemeFile.Parsed.Ok)?.theme

    /** Lo revisa, lo guarda y lo deja puesto. Devuelve el error si no sirve. */
    fun loadCustom(json: String): ThemeFile.Parsed {
        val parsed = ThemeFile.parse(json)
        if (parsed is ThemeFile.Parsed.Ok) { settings.set("theme_custom", json); setLocal(CUSTOM, localDark) }
        return parsed
    }

    private fun applyLocal(theme: String, dark: Boolean) {
        val file = if (theme == CUSTOM) custom else null
        if (file == null) return applyNamedTheme(theme, dark)
        val c = if (dark) file.dark.or(ThemeFile.DARK) else file.light.or(ThemeFile.LIGHT)
        applyPosTheme(Color(0xFF000000.toInt() or c.accent!!), dark, c)
    }

    companion object { const val CUSTOM = "Personalizado" } // el mismo nombre que en el POS de escritorio
}
