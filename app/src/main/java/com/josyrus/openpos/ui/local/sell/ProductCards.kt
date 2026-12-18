package com.josyrus.openpos.ui.local.sell

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalProduct
import com.josyrus.openpos.ui.components.DetailSheet
import com.josyrus.openpos.ui.local.components.Badge
import com.josyrus.openpos.ui.local.components.tint
import kotlin.math.roundToLong
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosSurface

@Composable
fun ProductTile(p: LocalProduct, photo: ImageBitmap?, inCart: Double?, onClick: () -> Unit, onLongClick: () -> Unit) {
    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(tint(p))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.common_see_details))
        .semantics { contentDescription = "${p.title}, ${Money.format(p.priceCents)}" }) {
        if (photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Badge(p, 96.dp, Modifier.fillMaxWidth().fillMaxHeight(0.7f))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(p.title, color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 16.sp)
            Text(Money.format(p.priceCents) + if (p.byWeight) "/kg" else "", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        // Cuántos van en el ticket: cada toque se nota al momento.
        if (inCart != null) Text(formatQty(inCart), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(PosGreen, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/** Renglón de la vista en lista: alto fijo, el nombre se corta en una línea. */
@Composable
fun ProductRow(p: LocalProduct, photo: ImageBitmap?, inCart: Double?, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(8.dp)).background(PosSurface)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.common_see_details)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(tint(p))) {
            if (photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Badge(p, 48.dp, Modifier.fillMaxSize())
        }
        Text(p.title, Modifier.weight(1f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (inCart != null) Text(formatQty(inCart), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.background(PosGreen, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp))
        Text(Money.format(p.priceCents) + if (p.byWeight) "/kg" else "", fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ProductSheet(p: LocalProduct, photo: ImageBitmap?, onDismiss: () -> Unit, onAdd: (Double) -> Unit) =
    DetailSheet(photo, tint(p), p.title, p.category, p.description,
        Money.format(p.priceCents) + if (p.byWeight) stringResource(R.string.sell_per_kilo) else "", p.byWeight,
        total = { Money.format((p.priceCents * it).roundToLong()) }, onDismiss = onDismiss, onAdd = onAdd,
        placeholder = { Badge(p, 160.dp, Modifier.fillMaxSize()) })
