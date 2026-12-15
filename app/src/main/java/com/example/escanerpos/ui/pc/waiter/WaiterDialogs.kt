package com.example.escanerpos.ui.pc.waiter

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
import com.example.escanerpos.domain.waiter.CustomerRequest
import com.example.escanerpos.domain.waiter.WaiterTable
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.theme.PosError

/** Abrir una mesa libre: cuántos comensales (hasta sus lugares). */
@Composable
fun GuestsDialog(t: WaiterTable, onDismiss: () -> Unit, onOpen: (guests: String) -> Unit) {
    var guests by remember(t.id) { mutableStateOf("") }
    val n = guests.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Abrir ${t.name}") },
        text = {
            OutlinedTextField(guests, { guests = it.filter(Char::isDigit).take(2) }, label = { Text("Comensales (máx. ${t.seats})") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { HideNavigationBar()
            Button(enabled = n != null && n in 1..t.seats, onClick = { onOpen(guests) }) { Text("Abrir y avisar a cocina") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Confirma quitar el renglón [i] de una preorden del cliente. */
@Composable
fun RemoveRequestLineDialog(r: CustomerRequest, i: Int, onDismiss: () -> Unit, onRemove: () -> Unit) {
    val l = r.lines.getOrNull(i)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Quitar de la preorden?") },
        text = { Text(l?.let { "${it.qty} × ${it.title}" + (if (it.note.isEmpty()) "" else " (${it.note})") +
            (if (r.lines.size == 1) "\nEs el único platillo: se descarta la preorden." else "") }.orEmpty()) },
        confirmButton = { HideNavigationBar()
            Button(colors = ButtonDefaults.buttonColors(containerColor = PosError), onClick = onRemove) { Text("Quitar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Nota para cocina de un platillo (del pedido o de una preorden). */
@Composable
fun KitchenNoteDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var note by remember(title, initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(note, { note = it.take(100) }, placeholder = { Text("sin cebolla, término medio…") }) },
        confirmButton = { HideNavigationBar(); Button(onClick = { onSave(note) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
