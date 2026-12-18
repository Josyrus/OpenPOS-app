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
import com.josyrus.openpos.domain.waiter.WaiterTable
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosText

// Mismos colores que el plano de mesas del POS; el estado también va escrito.
internal val Yellow = Color(0xFFF9A825)
private val Blue = Color(0xFF1E88E5)
private fun statusColor(t: WaiterTable) = when {
    t.waiting -> Blue
    t.requests > 0 && t.joinedTo < 0 -> Yellow
    else -> statusColor(t.status)
}
private fun statusColor(status: String) = when (status) {
    "cuenta" -> Color(0xFF43A047) // verde fijo, como en Mesas del POS: es un estado, no el tema
    "ocupada" -> PosError
    else -> Color(0xFF9E9E9E)
}
@Composable
internal fun statusText(status: String) = when (status) {
    "cuenta" -> stringResource(R.string.waiter_wants_bill)
    "ocupada" -> stringResource(R.string.waiter_occupied)
    else -> stringResource(R.string.waiter_free)
}

/** Mesas: tocar una la elige; una libre se abre con sus comensales; una juntada lleva a la que tiene la cuenta. */
@Composable
fun TableStrip(tables: List<WaiterTable>, selectedId: Int?, onTap: (WaiterTable) -> Unit) {
    LazyRow(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tables, key = { it.id }) { t ->
            val selected = t.id == selectedId || (t.joinedTo >= 0 && t.joinedTo == selectedId)
            val ink = if (t.requests > 0 && t.joinedTo < 0) Color(0xFF1F2A24) else Color.White // oscuro sobre amarillo
            Column(Modifier.width(96.dp).background(statusColor(t), RoundedCornerShape(10.dp))
                .then(if (selected) Modifier.border(3.dp, PosText, RoundedCornerShape(10.dp)) else Modifier)
                .clickable { onTap(t) }.padding(8.dp)) {
                Text(t.name, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(when {
                    t.joinedTo >= 0 -> stringResource(R.string.waiter_with, t.joinedToName)
                    t.waiting -> stringResource(R.string.waiter_waiting_for_waiter)
                    t.requests > 0 -> stringResource(R.string.waiter_asks_for_service)
                    t.status == "libre" -> stringResource(R.string.waiter_free) + " · ${t.seats}"
                    else -> (if (t.mine) stringResource(R.string.waiter_yours) + " · " else "") + Money.formatPesos(t.total + t.pendingTotal)
                }, color = ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
