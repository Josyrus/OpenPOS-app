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
import androidx.activity.compose.BackHandler
import com.example.escanerpos.ui.common.ScreenScope

/** Usuarios: la lista y su editor. Solo se abre a quien este rol puede manejar. */

@Composable
fun UsersScreen(me: LocalUser) {
    val vm = appViewModel { UsersViewModel(it.users) }
    if (vm.editorOpen) {
        BackHandler { vm.closeEditor() }
        ScreenScope("user-${vm.editing?.id ?: 0}") { UserEditor(me, vm.editing, onClose = vm::closeEditor) }
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton("+ Nuevo usuario", onClick = vm::create)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(vm.list) { u ->
                    // Solo se abre a quien este rol puede manejar (el admin a todos, el gerente a vendedores).
                    val editable = u.id == me.id || me.role.canManage(u.role)
                    Row(Modifier.fillMaxWidth().clickable(enabled = editable) { vm.edit(u) }.padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(u.fullName + if (u.id == me.id) " (tú)" else "", fontWeight = FontWeight.Bold,
                                color = if (u.active) Color.Unspecified else PosMuted)
                            Text("${u.username} · ${u.role.label}" + if (!u.active) " · inactivo" else "", color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
