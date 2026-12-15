package com.example.escanerpos.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// Colores del tema que eligió el admin en el POS (llegan en /session). Son estado: al cambiarlos, la app se repinta.
var PosGreen by mutableStateOf(Color(0xFF43A047))          // acento
var PosGreenDark by mutableStateOf(Color(0xFF2E7D32))      // texto en color de acento (títulos, totales)
var PosGreenLight by mutableStateOf(Color(0xFFE8F5E9))     // fondo suave del acento
var PosAccentStrong by mutableStateOf(Color(0xFF2E7D32))   // fondo con texto blanco encima (avisos)
var PosBackground by mutableStateOf(Color(0xFFF4F6F5))
var PosSurface by mutableStateOf(Color.White)              // tarjetas, renglones, paneles
var PosAlt by mutableStateOf(Color(0xFFFAFCFB))            // renglones alternos
var PosBorder by mutableStateOf(Color(0xFFE3E8E5))
var PosText by mutableStateOf(Color(0xFF1F2A24))
var PosMuted by mutableStateOf(Color(0xFF5B6A62))
var PosPending by mutableStateOf(Color(0xFFFFF3CD))        // lo que pide el cliente (amarillo)
var PosDark by mutableStateOf(false)
val PosError = Color(0xFFD32F2F)

/** Los mismos temas que el POS de escritorio (Theme.cpp): nombre, acento y si es oscuro. Para el modo sin PC. */
val PosThemes = listOf(
    Triple("Verde", Color(0xFF43A047), false), Triple("Verde azulado", Color(0xFF0F766E), false),
    Triple("Azul", Color(0xFF1E5AA8), false), Triple("Morado", Color(0xFF5E35B1), false),
    Triple("Vino", Color(0xFF8E2443), false), Triple("Grafito", Color(0xFF37474F), false),
    Triple("Oscuro", Color(0xFF43A047), true),
)
fun applyNamedTheme(name: String) = (PosThemes.firstOrNull { it.first == name } ?: PosThemes[0]).let { applyPosTheme(it.second, it.third) }

/** Mismas reglas que Theme.cpp del POS: los tonos salen del acento; en oscuro se aclaran en vez de oscurecerse. */
fun applyPosTheme(accent: Color, dark: Boolean) {
    PosDark = dark
    PosBackground = if (dark) Color(0xFF141917) else Color(0xFFF4F6F5)
    PosSurface = if (dark) Color(0xFF1D2320) else Color.White
    PosAlt = if (dark) Color(0xFF212825) else Color(0xFFFAFCFB)
    PosBorder = if (dark) Color(0xFF323B36) else Color(0xFFE3E8E5)
    PosText = if (dark) Color(0xFFE4EAE6) else Color(0xFF1F2A24)
    PosMuted = if (dark) Color(0xFF9DABA3) else Color(0xFF5B6A62)
    PosPending = if (dark) Color(0xFF3A3320) else Color(0xFFFFF3CD)
    PosGreen = accent
    PosAccentStrong = lerp(accent, Color.Black, 0.25f)
    PosGreenDark = if (dark) lerp(accent, Color.White, 0.35f) else lerp(accent, Color.Black, 0.25f)
    PosGreenLight = lerp(accent, PosSurface, 0.88f)
}
