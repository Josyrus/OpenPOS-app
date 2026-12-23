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
import com.josyrus.openpos.domain.waiter.CustomerRequest
import com.josyrus.openpos.domain.waiter.DraftLine
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosPending

/** − / + del pedido: redondos, grandes para el pulgar y con color (rojo quita, verde agrega). */
@Composable
private fun Stepper(symbol: String, description: String, color: Color, onClick: () -> Unit) {
    Button(onClick = onClick, shape = CircleShape, contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier.size(44.dp).semantics { contentDescription = description }) {
        Text(symbol, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

/** Ticket de la mesa: lo que pide el cliente, el pedido por enviar (con − / + y nota) y lo que ya está en cocina. */
@Composable
fun WaiterTicketList(requests: List<CustomerRequest>, draft: List<DraftLine>, sent: List<String>, thumbs: Map<String, ByteArray?>,
                     onRequestNote: (CustomerRequest, Int) -> Unit, onRemoveRequestLine: (CustomerRequest, Int) -> Unit,
                     onAttend: (CustomerRequest, Boolean) -> Unit, onDraftNote: (Int) -> Unit,
                     onDecrement: (Int) -> Unit, onIncrement: (Int) -> Unit) = LazyColumn {
    if (requests.isNotEmpty()) item { Text(stringResource(R.string.waiter_customer_requests), fontWeight = FontWeight.Bold) }
    items(requests, key = { it.id }) { r ->
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(PosPending, RoundedCornerShape(8.dp)).padding(10.dp)) {
            Text(requestLabel(r), fontSize = 15.sp, fontWeight = if (r.lines.isEmpty()) FontWeight.Normal else FontWeight.Bold)
            // Cada platillo en su renglón: foto, nombre (y nota), precio y, hasta la derecha, cuántos pidió.
            r.lines.forEachIndexed { i, l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumb(thumbs[l.code], 48)
                    // Tocar el nombre edita la nota, como en "Por enviar".
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp).clickable { onRequestNote(r, i) }) {
                        Text(l.title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(l.note.ifEmpty { stringResource(R.string.waiter_tap_to_add_note) }, color = PosMuted, fontSize = 13.sp)
                    }
                    Text(Money.formatPesos(l.price), fontSize = 14.sp, color = PosMuted)
                    Text("× ${l.qty}", Modifier.width(52.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    // El cliente cambió de opinión: se quita solo ese platillo, después de confirmar.
                    val removeLabel = stringResource(R.string.waiter_remove_from_preorder, l.title)
                    TextButton(onClick = { onRemoveRequestLine(r, i) }, modifier = Modifier.semantics { contentDescription = removeLabel }) {
                        Text(stringResource(R.string.common_remove), color = PosError, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                // Se ve hecho al tocar (sin esperar al POS ni la impresora); si el POS lo rechaza, avisa y la tarjeta regresa.
                if (r.kind == "preorden") {
                    // Amarillo como la mesa que pide servicio: se relaciona con el aviso a simple vista.
                    Button(onClick = { onAttend(r, true) }, colors = ButtonDefaults.buttonColors(containerColor = Yellow, contentColor = Color(0xFF1F2A24))) {
                        Text(stringResource(R.string.waiter_confirm_and_send), fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { onAttend(r, false) }) { Text(stringResource(R.string.waiter_discard)) }
                } else if (r.kind == "cliente") {
                    // Se identificó antes de tener mesero: el mesero confirma con él que sí está en esta mesa.
                    Button(onClick = { onAttend(r, true) }, colors = ButtonDefaults.buttonColors(containerColor = Yellow, contentColor = Color(0xFF1F2A24))) {
                        Text(stringResource(R.string.waiter_confirm_customer), fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { onAttend(r, false) }) { Text(stringResource(R.string.waiter_discard)) }
                } else Button(onClick = { onAttend(r, false) }) { Text(stringResource(R.string.waiter_done)) }
            }
        }
    }
    if (draft.isEmpty() && sent.isEmpty() && requests.isEmpty()) item { Text(stringResource(R.string.waiter_nothing_ordered_yet), color = PosMuted, modifier = Modifier.padding(8.dp)) }
    if (draft.isNotEmpty()) item { Text(stringResource(R.string.waiter_to_send), fontWeight = FontWeight.Bold) }
    itemsIndexed(draft) { i, line ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Thumb(thumbs[line.code], 48)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp).clickable { onDraftNote(i) }) {
                Text(line.title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(line.note.ifEmpty { stringResource(R.string.waiter_tap_to_add_note) }, color = PosMuted, fontSize = 13.sp)
            }
            Stepper("−", stringResource(R.string.waiter_remove_one, line.title), PosError) { onDecrement(i) }
            Text("${line.qty}", Modifier.width(40.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Stepper("+", stringResource(R.string.waiter_add_another, line.title), PosGreen) { onIncrement(i) }
        }
    }
    if (sent.isNotEmpty()) item {
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(stringResource(R.string.waiter_in_kitchen), fontWeight = FontWeight.Bold)
    }
    items(sent) { Text(it, Modifier.padding(vertical = 4.dp), fontSize = 15.sp) }
}

/** Qué pide el cliente, en el idioma de la app: preorden, retirar platos, confirmar al cliente frecuente o complementos con su nota. */
@Composable
private fun requestLabel(r: CustomerRequest) = when (r.kind) {
    "preorden" -> stringResource(R.string.waiter_request_preorder)
    "platos" -> stringResource(R.string.waiter_request_plates)
    "cliente" -> stringResource(R.string.waiter_request_customer, r.note)
    else -> stringResource(R.string.waiter_request_extras) + if (r.note.isEmpty()) "" else ": ${r.note}"
}
