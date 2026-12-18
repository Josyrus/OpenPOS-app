package com.josyrus.openpos

import com.josyrus.openpos.data.remote.POS_MESSAGE_TEXTS
import com.josyrus.openpos.data.remote.PosMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class I18nTest {
    private val placeholders = Regex("%\\d\\$[sd]")

    /** values-en, -pt, -fr y -zh tienen las mismas claves que values/ (español), con los mismos %1$s. */
    @Test fun everyLanguageHasEveryText() {
        val spanish = readStrings() - setOf("app_name", "unit_kg", "unit_g") // translatable="false"
        for (suffix in listOf("-en", "-pt", "-fr", "-zh")) {
            val other = readStrings(suffix)
            assertEquals("claves de values$suffix", spanish.keys.sorted(), other.keys.sorted())
            for ((key, es) in spanish) {
                assertEquals("$suffix $key", placeholders.findAll(es).map { it.value }.sorted().toList(),
                    placeholders.findAll(other.getValue(key)).map { it.value }.sorted().toList())
            }
        }
    }

    @Test fun posMessagesAreTranslatedByKey() {
        // Los datos llegan con %-encoding: "+" es %2B y no un espacio.
        assertEquals("Mesa 3 ya está ocupada (la atiende Luis)",
            PosMessages.translate("key=TABLE_TAKEN&arg=Mesa%203&arg=Luis", TestStrings))
        assertEquals("Agregado al ticket: Coca 1+1 & más", PosMessages.translate("key=ADDED_TO_TICKET&arg=Coca%201%2B1%20%26%20m%C3%A1s", TestStrings))
        assertEquals("Sesión cerrada", PosMessages.translate("key=LOGGED_OUT", TestStrings))
        assertNull(PosMessages.translate("key=AVISO_NUEVO", TestStrings)) // clave de un POS más nuevo: se usa su texto
        assertNull(PosMessages.translate(null, TestStrings))
    }

    /** Cada clave que manda el POS de escritorio a la app tiene su texto (si no, el aviso sale en español). */
    @Test fun everyPosMessageHasText() {
        val pos = File("../../OpenPOS/src")
        assumeTrue("sin el código del POS junto a esta carpeta", pos.isDirectory)
        val sent = listOf("services/PhoneApi.cpp", "services/ScannerServer.cpp", "database/RestaurantRepository.cpp").flatMap { f ->
            Regex("""(?:text|message)\(\d+, "([A-Z][A-Z0-9_]+)"|OrderProblem\{"([A-Z][A-Z0-9_]+)"""")
                .findAll(File(pos, f).readText()).map { m -> m.groupValues.drop(1).first { it.isNotEmpty() } }
        }.toSet()
        assertTrue("no se encontraron avisos", sent.size > 40)
        assertEquals("avisos sin texto en strings.xml", emptySet<String>(), sent - POS_MESSAGE_TEXTS.keys)
    }
}
