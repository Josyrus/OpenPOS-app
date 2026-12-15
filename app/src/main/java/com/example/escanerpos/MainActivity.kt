package com.example.escanerpos

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.escanerpos.ui.app.AppRoot
import com.example.escanerpos.ui.theme.OpenPOSTheme

/** Única Activity: prepara la ventana y el tema, y dibuja [AppRoot]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Íconos claros sobre la barra verde, como la barra superior del POS.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        // Sin botones de navegación: deslizar desde el borde de abajo los muestra un momento y se vuelven a esconder.
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
        // Antes del primer dibujo: sin parpadeo de colores.
        val container = (application as OpenPosApp).container
        container.theme.applySaved(container.prefs.appMode)
        setContent { OpenPOSTheme { AppRoot() } }
    }
}
