package com.example.escanerpos.ui.components

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** En un panel o diálogo (su propia ventana) también se esconden los botones del sistema, como en la pantalla. */
@Composable
fun HideNavigationBar() {
    val view = LocalView.current
    LaunchedEffect(view) {
        val window = generateSequence<Any>(view) { (it as? View)?.parent }.filterIsInstance<DialogWindowProvider>().firstOrNull()?.window
            ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }
}
