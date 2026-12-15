package com.example.escanerpos.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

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

/** Colores de acento, los mismos que el POS de escritorio (Theme.cpp). Claro u oscuro va aparte: cualquier color sirve en los dos. */
val PosThemes = listOf(
    "Verde" to Color(0xFF43A047), "Verde azulado" to Color(0xFF0F766E), "Azul" to Color(0xFF1E5AA8),
    "Morado" to Color(0xFF5E35B1), "Vino" to Color(0xFF8E2443), "Grafito" to Color(0xFF37474F),
)
fun applyNamedTheme(name: String, dark: Boolean) = applyPosTheme((PosThemes.firstOrNull { it.first == name } ?: PosThemes[0]).second, dark)

/**
 * El acento con la luminancia [target] (0 negro … 1 blanco), mismo tono y saturación. En oscuro todos los acentos
 * quedan igual de visibles: 0.20 se ve sobre el fondo (4.5:1) y deja leer texto blanco encima (4.2:1). Como Theme.cpp.
 */
fun tone(c: Color, target: Float): Color {
    val max = maxOf(c.red, c.green, c.blue); val min = minOf(c.red, c.green, c.blue); val d = max - min
    val l0 = (max + min) / 2
    val sat = if (d == 0f) 0f else d / (1 - kotlin.math.abs(2 * l0 - 1))
    val hue = when {
        d == 0f -> 0f
        max == c.red -> 60 * (((c.green - c.blue) / d).mod(6f))
        max == c.green -> 60 * ((c.blue - c.red) / d + 2)
        else -> 60 * ((c.red - c.green) / d + 4)
    }
    var lo = 0f; var hi = 1f
    repeat(20) { val m = (lo + hi) / 2; if (Color.hsl(hue, sat.coerceIn(0f, 1f), m).luminance() < target) lo = m else hi = m }
    return Color.hsl(hue, sat.coerceIn(0f, 1f), (lo + hi) / 2)
}

/** Mismas reglas que Theme.cpp del POS: los tonos salen del acento; en oscuro, por luminancia (ver [tone]). */
// Todo de una vez (también desde el hilo de red): ningún cuadro se dibuja con la mitad de los colores nuevos.
fun applyPosTheme(accent: Color, dark: Boolean) = Snapshot.withMutableSnapshot {
    PosDark = dark
    PosBackground = if (dark) Color(0xFF0F1311) else Color(0xFFF4F6F5)
    PosSurface = if (dark) Color(0xFF181D1B) else Color.White
    PosAlt = if (dark) Color(0xFF1C2220) else Color(0xFFFAFCFB)
    PosBorder = if (dark) Color(0xFF36403B) else Color(0xFFE3E8E5)
    PosText = if (dark) Color(0xFFF1F5F2) else Color(0xFF1F2A24)
    PosMuted = if (dark) Color(0xFFB4C2BA) else Color(0xFF5B6A62)
    PosPending = if (dark) Color(0xFF4A3F1C) else Color(0xFFFFF3CD)
    PosGreen = if (dark) tone(accent, 0.20f) else accent
    PosAccentStrong = if (dark) tone(accent, 0.12f) else lerp(accent, Color.Black, 0.25f)
    PosGreenDark = if (dark) tone(accent, 0.50f) else lerp(accent, Color.Black, 0.25f)
    PosGreenLight = if (dark) lerp(PosGreen, PosSurface, 0.75f) else lerp(accent, PosSurface, 0.88f)
}
