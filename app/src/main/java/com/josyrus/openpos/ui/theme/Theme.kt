package com.josyrus.openpos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color

// El tema lo elige el admin en el POS (claro u oscuro y el acento); no cambia con el tema del sistema.
@Composable
fun OpenPOSTheme(content: @Composable () -> Unit) {
    val base = if (PosDark) darkColorScheme(
        primary = PosGreen, onPrimary = Color.White, primaryContainer = PosGreenLight, onPrimaryContainer = PosGreenDark,
        secondary = PosGreenDark, background = PosBackground, onBackground = PosText, surface = PosSurface, onSurface = PosText,
        surfaceVariant = PosAlt, onSurfaceVariant = PosMuted, outline = PosBorder, error = PosError,
    ) else lightColorScheme(
        primary = PosGreen, onPrimary = Color.White, primaryContainer = PosGreenLight, onPrimaryContainer = PosGreenDark,
        secondary = PosGreenDark, background = PosBackground, onBackground = PosText, surface = PosSurface, onSurface = PosText,
        onSurfaceVariant = PosMuted, outline = PosBorder, error = PosError,
    )
    // Diálogos, calendario y menús: los de Material traen un tono lila que no es del tema.
    val colors = base.copy(surfaceVariant = PosAlt, outlineVariant = PosBorder, surfaceContainerLow = PosSurface, surfaceContainer = PosSurface,
        surfaceContainerHigh = PosSurface, surfaceContainerHighest = PosAlt)
    // Sin Surface en la raíz, el texto sin color sería negro: en el tema oscuro no se leería.
    MaterialTheme(colorScheme = colors, typography = Typography) {
        CompositionLocalProvider(LocalContentColor provides PosText, content = content)
    }
}
