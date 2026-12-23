package com.josyrus.openpos

import com.josyrus.openpos.domain.ThemeFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tema personalizado (.opostema): solo colores de la lista, y legible. Mismos casos que ThemeFileTest.cpp del escritorio. */
class ThemeFileTest {
    private fun parse(json: String) = ThemeFile.parse(json.replace('\'', '"'))
    private fun ok(json: String) = parse(json) is ThemeFile.Parsed.Ok

    @Test fun ejemploValido() {
        val r = parse("""{'openpos_tema': 1, 'nombre': 'Terracota', 'acento': '#bf360c',
            'claro': {'fondo': '#fbf5f2', 'superficie': '#ffffff', 'texto': '#2b1a12', 'texto_secundario': '#6d5a50', 'borde': '#ecd9cf'},
            'oscuro': {'acento': '#ff7043', 'fondo': '#16100d', 'superficie': '#211814', 'texto': '#f6ece7', 'texto_secundario': '#c4b0a6', 'borde': '#47362e'}}""")
        val t = (r as ThemeFile.Parsed.Ok).theme
        assertEquals("Terracota", t.name)
        assertEquals(0xFF7043, t.dark.accent)
        assertEquals(0xBF360C, t.light.accent)
    }

    @Test fun soloColores() {
        assertTrue(ok("{'openpos_tema': 1, 'acento': '#1e5aa8'}"))
        assertTrue(!ok("{'openpos_tema': 1}"))
        assertTrue(!ok("{'acento': '#1e5aa8'}"))
        assertEquals(R.string.theme_err_key, (parse("{'openpos_tema': 1, 'acento': '#1e5aa8', 'qss': 'QWidget{}'}") as ThemeFile.Parsed.Bad).message)
        assertTrue(!ok("{'openpos_tema': 1, 'acento': 'url(http://x)'}"))
        assertTrue(!ok("{'openpos_tema': 1, 'acento': 'red'}"))
        assertTrue(!ok("{'openpos_tema': 1, 'acento': '#1e5aa8', 'claro': {'fuente': '#000000'}}"))
        assertTrue(!ok("no es json"))
        assertTrue(!ok(" ".repeat(ThemeFile.MAX_BYTES + 1)))
    }

    @Test fun debeLeerse() {
        assertTrue(!ok("{'openpos_tema': 1, 'acento': '#1e5aa8', 'claro': {'texto': '#f0f0f0'}}"))
        assertTrue(!ok("{'openpos_tema': 1, 'acento': '#ffeb3b'}"))
        assertTrue(!ok("{'openpos_tema': 1, 'acento': '#1e5aa8', 'oscuro': {'fondo': '#ffffff'}}"))
        assertTrue(ok("{'openpos_tema': 1, 'acento': '#1e5aa8', 'oscuro': {'fondo': '#000000'}}"))
    }
}
