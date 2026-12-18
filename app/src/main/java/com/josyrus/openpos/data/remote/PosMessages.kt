package com.josyrus.openpos.data.remote

import com.josyrus.openpos.i18n.AppStrings
import java.net.URLDecoder

/**
 * Avisos del POS en el idioma de la app. El POS manda "X-Msg: key=CLAVE&arg=dato&arg=dato" (datos con %-encoding)
 * y el texto en español en el cuerpo; aquí se busca la clave en [POS_MESSAGE_TEXTS].
 */
object PosMessages {
    /** El aviso traducido, o null si no trae cabecera o la clave es nueva para esta versión (se usa el texto del POS). */
    fun translate(header: String?, strings: AppStrings): String? {
        if (header.isNullOrEmpty()) return null
        val pairs = header.split('&').map { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }
        val id = POS_MESSAGE_TEXTS[pairs.firstOrNull { it.first == "key" }?.second] ?: return null
        return strings(id, *pairs.filter { it.first == "arg" }.map { it.second }.toTypedArray())
    }
}
