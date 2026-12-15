package com.example.escanerpos.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.escanerpos.ui.theme.PosAccentStrong
import com.example.escanerpos.ui.theme.PosError

/** Aviso corto que entra deslizándose y se va solo; rojo si es error. */
data class Toast(val text: String, val error: Boolean, val id: Long = System.nanoTime())

@Composable
fun ToastHost(toast: Toast?, onGone: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(toast) }
    if (toast != null) shown = toast
    LaunchedEffect(toast?.id) { if (toast != null) { delay(if (toast.error) 3500 else 2000); onGone() } }
    AnimatedVisibility(toast != null, modifier, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        shown?.let { t ->
            Text(t.text, color = Color.White, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                    .background(if (t.error) PosError else PosAccentStrong, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}
