package com.josyrus.openpos.ui.pc.waiter

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.domain.Money
import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.platform.LocalConfiguration
import com.josyrus.openpos.domain.waiter.MenuItem
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.components.rememberImage
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface

/** Cuadro de la carta: foto completa, nombre (2 líneas como máximo) y precio encima; cuántos van, en la esquina. */
@Composable
private fun MenuTile(item: MenuItem, count: Int, onClick: () -> Unit, onLongClick: () -> Unit) {
    val photo = rememberImage(item.thumb)
    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(PosBorder)
        .then(if (count > 0) Modifier.border(3.dp, PosGreen, RoundedCornerShape(8.dp)) else Modifier)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.common_see_details))
        .semantics { contentDescription = "${item.title}, ${Money.formatPesos(item.price)}" }) {
        if (photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(item.title, color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 16.sp)
            Text(Money.formatPesos(item.price), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        if (count > 0) Text("$count", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(PosGreen, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/** Alto de cada renglón de la carta en vertical: todos iguales, con nombre de hasta 2 líneas. */
private val ProductRowHeight = 76.dp

/** La carta: filtro de categoría y platillos en cuadros o renglones; tocar agrega uno, mantener presionado muestra el detalle. */
@Composable
fun MenuList(menu: List<MenuItem>, categories: List<String>, category: String, onCategory: (String) -> Unit, asGrid: Boolean,
             countOf: (MenuItem) -> Int, onPick: (MenuItem) -> Unit, onDetail: (MenuItem) -> Unit) = Column {
    if (categories.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf("") + categories) { c ->
            val padding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            if (c == category) Button(onClick = {}, contentPadding = padding) { Text(c.ifEmpty { stringResource(R.string.waiter_all) }) }
            else OutlinedButton(onClick = { onCategory(c) }, contentPadding = padding) { Text(c.ifEmpty { stringResource(R.string.waiter_all) }) }
        }
    }
    if (menu.isEmpty()) Text(stringResource(R.string.waiter_menu_empty), color = PosMuted, modifier = Modifier.padding(8.dp))
    // Vertical: una sola columna de renglones iguales (alto fijo), fácil de recorrer con el pulgar.
    // shortcut: en horizontal sigue la cuadrícula adaptable de antes; ajustarla cuando se revise esa vista.
    val portrait = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
    LazyVerticalGrid(if (asGrid) GridCells.Adaptive(108.dp) else if (portrait) GridCells.Fixed(1) else GridCells.Adaptive(150.dp),
        Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(menu.filter { category.isEmpty() || it.category == category }, key = { it.code }) { item ->
            val count = countOf(item)
            if (asGrid) MenuTile(item, count, { onPick(item) }) { onDetail(item) } else Row(Modifier.fillMaxWidth().then(if (portrait) Modifier.height(ProductRowHeight) else Modifier)
                .background(PosSurface, RoundedCornerShape(8.dp))
                .border(BorderStroke(if (count > 0) 2.dp else 1.dp, if (count > 0) PosGreen else PosBorder), RoundedCornerShape(8.dp))
                .combinedClickable(onClick = { onPick(item) }, onLongClick = { onDetail(item) }, onLongClickLabel = stringResource(R.string.common_see_details))
                .padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(item.thumb, if (portrait) 56 else 48)
                if (portrait) {
                    Text(item.title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Money.formatPesos(item.price), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        if (count > 0) Text("× $count", color = PosGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                } else Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(item.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(Money.formatPesos(item.price) + if (count > 0) "  · $count" else "", color = PosMuted, fontSize = 13.sp)
                }
            }
        }
    }
}
