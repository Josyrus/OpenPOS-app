package com.josyrus.openpos.ui.components

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.josyrus.openpos.ui.common.appContainer

/** El logo de la tienda en pantalla, sobre blanco como en el papel (así un logo negro se ve en modo oscuro). Nada si no hay. */
@Composable
fun LogoImage(size: Dp, modifier: Modifier = Modifier) {
    val logo = appContainer().logo
    val version by logo.version.collectAsState()
    val bmp = remember(version) { logo.bitmap()?.asImageBitmap() } ?: return
    Image(bmp, contentDescription = stringResource(R.string.common_store_logo),
        modifier = modifier.background(Color.White, RoundedCornerShape(6.dp)).padding(4.dp).size(size))
}
