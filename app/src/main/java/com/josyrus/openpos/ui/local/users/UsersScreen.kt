package com.josyrus.openpos.ui.local.users

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.Role
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.theme.PosMuted

/** Usuarios: la lista y su editor. Solo se abre a quien este rol puede manejar. */

@Composable
fun UsersScreen(me: LocalUser) {
    val vm = appViewModel { UsersViewModel(it.users) }
    var rolesOpen by rememberSaveable { mutableStateOf(false) }
    if (rolesOpen) {
        BackHandler { rolesOpen = false }
        ScreenScope("roles") { RolesEditor(me) { rolesOpen = false; vm.closeEditor() } }
        return
    }
    if (vm.editorOpen) {
        BackHandler { vm.closeEditor() }
        ScreenScope("user-${vm.editing?.id ?: 0}") { UserEditor(me, vm.editing, onClose = vm::closeEditor) }
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (me.role.has(Perm.USERS)) PosButton(stringResource(R.string.users_new_user), Kind.Primary, Modifier.weight(1f), R.drawable.ic_user_plus, onClick = vm::create)
            if (me.role.has(Perm.ROLES)) PosButton(stringResource(R.string.roles_title), Kind.Plain, Modifier.weight(1f), R.drawable.ic_lock) { rolesOpen = true }
        }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn {
                items(vm.list) { u ->
                    // Solo se abre a quien este rol puede manejar (el admin a todos, el gerente a vendedores).
                    val editable = u.id == me.id || me.role.canAssign(u.role) || me.role.has(Perm.USERS_DELETE) && !u.role.isAdmin && u.role.perms and me.role.perms.inv() == 0L
                    Row(Modifier.fillMaxWidth().clickable(enabled = editable) { vm.edit(u) }.padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(u.fullName + if (u.id == me.id) stringResource(R.string.users_you) else "", fontWeight = FontWeight.Bold,
                                color = if (u.active) Color.Unspecified else PosMuted)
                            Text("${u.username} · ${roleTitle(u.role)}" + if (!u.active) " · " + stringResource(R.string.users_inactive) else "", color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Nombre del rol para mostrar: el del administrador, en el idioma de la app. */
@Composable
fun roleTitle(r: Role) = if (r.isAdmin) stringResource(R.string.role_admin) else r.name.ifEmpty { "—" }
