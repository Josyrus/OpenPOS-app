package com.josyrus.openpos.ui.components

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.OpenPosApp
import com.josyrus.openpos.i18n.AppLanguage
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Idioma de la app: el del teléfono u otro. Al elegir se vuelve a dibujar todo con el nuevo idioma. */
@Composable
fun LanguageChoice() {
    val context = LocalContext.current
    val prefs = (context.applicationContext as OpenPosApp).container.prefs
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.common_language), fontWeight = FontWeight.Bold, color = PosGreenDark)
            (listOf("" to stringResource(R.string.common_phone_language)) + AppLanguage.choices.toList()).forEach { (code, name) ->
                Pick(prefs.language == code, name) {
                    prefs.language = code
                    (context as? Activity)?.recreate() // attachBaseContext toma el nuevo idioma
                }
            }
            Text(stringResource(R.string.common_language_saved_hint), color = PosMuted, fontSize = 13.sp)
        }
    }
}
