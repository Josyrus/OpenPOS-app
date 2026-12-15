package com.example.escanerpos.ui.local.users

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.escanerpos.domain.Money
import com.example.escanerpos.domain.model.LocalUser
import com.example.escanerpos.ui.common.appViewModel
import com.example.escanerpos.ui.components.BigButton
import com.example.escanerpos.ui.components.Field
import com.example.escanerpos.ui.components.HideNavigationBar
import com.example.escanerpos.ui.components.Panel
import com.example.escanerpos.ui.components.Switchline
import com.example.escanerpos.ui.theme.PosError
import com.example.escanerpos.ui.theme.PosGreen
import com.example.escanerpos.ui.theme.PosGreenDark
import com.example.escanerpos.ui.theme.PosMuted
import androidx.compose.material3.Switch
import com.example.escanerpos.domain.model.Role

/** Alta o edición de un usuario: datos, rol, activo, contraseña y borrar. */

@Composable
fun UserEditor(me: LocalUser, initial: LocalUser?, onClose: () -> Unit) {
    val vm = appViewModel { UserEditorViewModel(me, initial, it.users) }
    val self = vm.self

    if (vm.confirmDelete) AlertDialog(
        onDismissRequest = { vm.confirmDelete = false },
        title = { Text("¿Borrar a ${initial!!.fullName}?") },
        text = { Text("Solo se puede si no tiene ventas ni cortes.") },
        confirmButton = { HideNavigationBar(); TextButton(onClick = { if (vm.delete()) onClose() }) { Text("Borrar", color = PosError) } },
        dismissButton = { TextButton(onClick = { vm.confirmDelete = false }) { Text("Cancelar") } },
    )

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (initial == null) "Nuevo usuario" else "Editar usuario", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Field(vm.username, { vm.username = it }, "Usuario")
        Field(vm.fullName, { vm.fullName = it }, "Nombre completo")
        // Nadie cambia su propio rol ni se desactiva: evita quedarse sin administrador.
        if (!self) {
            Text("Rol", color = PosMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                me.role.assignable.forEach { r ->
                    if (r == vm.role) Button(onClick = {}, shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(r.label, fontSize = 13.sp) }
                    else OutlinedButton(onClick = { vm.role = r }, shape = RoundedCornerShape(6.dp)) { Text(r.label, fontSize = 13.sp) }
                }
            }
            Switchline("Activo (puede iniciar sesión)", vm.active) { vm.active = it }
        }
        Field(vm.pass, { vm.pass = it }, if (initial == null) "Contraseña (mínimo 6)" else "Nueva contraseña (vacía = no cambiar)",
            KeyboardType.Password, true)
        vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        BigButton("Guardar", vm.canSave) { if (vm.save()) onClose() }
        if (initial != null && !self) TextButton(onClick = { vm.confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Borrar usuario", color = PosError)
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
    }
}
