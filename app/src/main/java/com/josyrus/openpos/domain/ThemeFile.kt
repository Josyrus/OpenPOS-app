package com.josyrus.openpos.domain

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import org.json.JSONObject
import kotlin.math.pow

/** Colores de un modo como 0xRRGGBB; null = el archivo no lo trae y se usa el de siempre. */
data class ThemeColors(val accent: Int? = null, val window: Int? = null, val surface: Int? = null,
                       val text: Int? = null, val muted: Int? = null, val border: Int? = null) {
    fun or(base: ThemeColors) = ThemeColors(accent ?: base.accent, window ?: base.window, surface ?: base.surface,
        text ?: base.text, muted ?: base.muted, border ?: base.border)
}

/**
 * Tema personalizado (.opostema): JSON que solo trae colores de una lista fija, nada de código, imágenes ni direcciones.
 * Mismo formato y reglas que el POS de escritorio (ThemeFile.cpp):
 * {"openpos_tema": 1, "nombre": "Mi tema", "acento": "#d84315", "claro": {"fondo": "#fff8f5", …}, "oscuro": {…}}
 */
class ThemeFile(val name: String, val light: ThemeColors, val dark: ThemeColors) {
    sealed interface Parsed {
        data class Ok(val theme: ThemeFile) : Parsed
        data class Bad(@param:StringRes val message: Int, val arg: String = "") : Parsed
    }

    companion object {
        const val MAX_BYTES = 16 * 1024
        /** Los neutros de siempre (Color.kt / Theme.cpp), para lo que el archivo no trae. */
        val LIGHT = ThemeColors(0x43A047, 0xF4F6F5, 0xFFFFFF, 0x1F2A24, 0x5B6A62, 0xE3E8E5)
        val DARK = ThemeColors(0x43A047, 0x0F1311, 0x181D1B, 0xF1F5F2, 0xB4C2BA, 0x36403B)
        private val ROOT_KEYS = setOf("openpos_tema", "nombre", "acento", "claro", "oscuro")
        private val COLOR_KEYS = listOf("acento", "fondo", "superficie", "texto", "texto_secundario", "borde")
        private val HEX = Regex("^#[0-9A-Fa-f]{6}$")

        fun luminance(rgb: Int): Double {
            fun f(c: Int) = (c / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * f(rgb shr 16 and 255) + 0.7152 * f(rgb shr 8 and 255) + 0.0722 * f(rgb and 255)
        }
        /** 1 … 21, como WCAG. */
        fun contrast(a: Int, b: Int): Double { val la = luminance(a); val lb = luminance(b); return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05) }

        fun parse(json: String): Parsed {
            if (json.length > MAX_BYTES) return Parsed.Bad(R.string.theme_err_too_big)
            val root = runCatching { JSONObject(json) }.getOrNull() ?: return Parsed.Bad(R.string.theme_err_not_theme)
            if (root.opt("openpos_tema") != 1) return Parsed.Bad(R.string.theme_err_not_theme)
            root.keys().forEach { if (it !in ROOT_KEYS) return Parsed.Bad(R.string.theme_err_key, it) }

            fun color(o: JSONObject, key: String): Result<Int?> {
                if (!o.has(key)) return Result.success(null)
                val v = o.opt(key) as? String
                return if (v != null && HEX.matches(v)) Result.success(v.substring(1).toInt(16)) else Result.failure(Exception(key))
            }
            fun mode(key: String): Result<ThemeColors> {
                if (!root.has(key)) return Result.success(ThemeColors())
                val o = root.opt(key) as? JSONObject ?: return Result.failure(Exception(key))
                o.keys().forEach { if (it !in COLOR_KEYS) return Result.failure(IllegalArgumentException(it)) }
                val c = COLOR_KEYS.map { k -> color(o, k).getOrElse { return Result.failure(it) } }
                return Result.success(ThemeColors(c[0], c[1], c[2], c[3], c[4], c[5]))
            }
            fun bad(e: Throwable) = if (e is IllegalArgumentException) Parsed.Bad(R.string.theme_err_key, e.message.orEmpty())
                                    else Parsed.Bad(R.string.theme_err_color, e.message.orEmpty())

            val accent = color(root, "acento").getOrElse { return bad(it) }
            var light = mode("claro").getOrElse { return bad(it) }
            var dark = mode("oscuro").getOrElse { return bad(it) }
            light = light.copy(accent = light.accent ?: accent)
            dark = dark.copy(accent = dark.accent ?: accent ?: light.accent)
            if (light.accent == null) return Parsed.Bad(R.string.theme_err_accent)

            // Que no deje la app ilegible: texto sobre fondo y tarjetas, y texto blanco sobre los botones.
            for ((c, isDark) in listOf(light.or(LIGHT) to false, dark.or(DARK) to true)) {
                val unreadable = contrast(c.text!!, c.window!!) < 4.5 || contrast(c.text, c.surface!!) < 4.5 ||
                    contrast(c.muted!!, c.surface) < 3 || (!isDark && contrast(0xFFFFFF, c.accent!!) < 3)
                if (unreadable) return Parsed.Bad(if (isDark) R.string.theme_err_unreadable_dark else R.string.theme_err_unreadable_light)
            }
            val name = (root.opt("nombre") as? String)?.trim()?.replace(Regex("\\s+"), " ")?.take(40).orEmpty()
            return Parsed.Ok(ThemeFile(name, light, dark))
        }
    }
}
