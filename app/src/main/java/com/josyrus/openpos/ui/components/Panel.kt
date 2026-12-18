package com.josyrus.openpos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosSurface

/** Tarjeta blanca con borde suave, como los paneles del POS. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(PosSurface, RoundedCornerShape(8.dp)).border(1.dp, PosBorder, RoundedCornerShape(8.dp))) { content() }
}
