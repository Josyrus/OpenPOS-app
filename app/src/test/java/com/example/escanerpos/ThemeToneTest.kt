package com.example.escanerpos

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.escanerpos.ui.theme.PosThemes
import com.example.escanerpos.ui.theme.tone
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeToneTest {
    @Test fun darkAccentsReachSameLuminance() {
        for ((name, accent) in PosThemes) {
            val t = tone(accent, 0.20f)
            assertEquals(name, 0.20f, t.luminance(), 0.01f)
            assertEquals(name, t.luminance(), tone(t, 0.20f).luminance(), 0.005f) // llega del POS ya ajustado: no cambia
        }
        assertEquals(0.5f, tone(Color(0xFF37474F), 0.5f).luminance(), 0.01f)
    }
}
