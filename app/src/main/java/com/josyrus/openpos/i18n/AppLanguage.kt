package com.josyrus.openpos.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Idiomas de la app (res/values*). "" = el del teléfono: Android elige values-xx o, si no hay, values/ (español).
 * Lo elegido a mano se guarda en PosPreferences.language y se aplica en attachBaseContext de cada Activity.
 */
object AppLanguage {
    /** Código -> nombre en su propio idioma, para el selector. */
    val choices = linkedMapOf("es" to "Español", "en" to "English", "pt" to "Português", "fr" to "Français", "zh" to "中文")

    /** [base] con el idioma [code]; "" lo deja como está. */
    fun wrap(base: Context, code: String): Context {
        if (code.isEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(code))
        return base.createConfigurationContext(config)
    }
}

/** [AppStrings] con el idioma que diga [language] en cada uso: cambiarlo no pide reiniciar la app. */
class LocalizedStrings(private val app: Context, private val language: () -> String) : AppStrings {
    @Volatile private var cache: Pair<String, Context>? = null

    override fun get(id: Int, args: Array<out Any>): String {
        val code = language()
        val context = cache?.takeIf { it.first == code }?.second ?: AppLanguage.wrap(app, code).also { cache = code to it }
        return context.getString(id, *args)
    }
}
