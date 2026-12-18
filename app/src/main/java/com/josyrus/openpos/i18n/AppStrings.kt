package com.josyrus.openpos.i18n

import androidx.annotation.StringRes

/**
 * Textos de strings.xml para lo que no es pantalla (ViewModels, impresión, red), en el idioma elegido en la app.
 * En pantallas se usa stringResource. Las pruebas pasan una versión propia (ver TestStrings).
 */
fun interface AppStrings {
    fun get(@StringRes id: Int, args: Array<out Any>): String

    operator fun invoke(@StringRes id: Int, vararg args: Any): String = get(id, args)
}
