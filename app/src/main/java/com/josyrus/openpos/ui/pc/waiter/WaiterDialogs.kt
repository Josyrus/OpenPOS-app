package com.josyrus.openpos.ui.pc.waiter

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.josyrus.openpos.domain.waiter.CustomerRequest
import com.josyrus.openpos.domain.waiter.WaiterTable
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.theme.PosDanger

/** Abrir una mesa libre: cuántos comensales (hasta sus lugares). */
@Composable
fun GuestsDialog(t: WaiterTable, onDismiss: () -> Unit, onOpen: (guests: String) -> Unit) {
    var guests by remember(t.id) { mutableStateOf("") }
    val n = guests.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.waiter_open, t.name)) },
        text = {
            OutlinedTextField(guests, { guests = it.filter(Char::isDigit).take(2) }, label = { Text(stringResource(R.string.waiter_guests_max, t.seats)) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { HideNavigationBar()
            Button(enabled = n != null && n in 1..t.seats, onClick = { onOpen(guests) }) { Text(stringResource(R.string.waiter_open_table)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Confirma quitar el renglón [i] de una preorden del cliente. */
@Composable
fun RemoveRequestLineDialog(r: CustomerRequest, i: Int, onDismiss: () -> Unit, onRemove: () -> Unit) {
    val l = r.lines.getOrNull(i)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.waiter_remove_from_preorder_confirm)) },
        text = { Text(l?.let { "${it.qty} × ${it.title}" + (if (it.note.isEmpty()) "" else " (${it.note})") +
            (if (r.lines.size == 1) stringResource(R.string.waiter_last_dish_hint) else "") }.orEmpty()) },
        confirmButton = { HideNavigationBar()
            Button(colors = ButtonDefaults.buttonColors(containerColor = PosDanger), onClick = onRemove) { Text(stringResource(R.string.common_remove)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Nota para cocina de un platillo (del pedido o de una preorden). */
@Composable
fun KitchenNoteDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var note by remember(title, initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(note, { note = it.take(100) }, placeholder = { Text(stringResource(R.string.waiter_note_placeholder)) }) },
        confirmButton = { HideNavigationBar(); Button(onClick = { onSave(note) }) { Text(stringResource(R.string.common_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
