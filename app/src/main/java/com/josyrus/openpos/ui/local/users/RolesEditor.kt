package com.josyrus.openpos.ui.local.users

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Roles personalizados: la lista y, al tocar uno, su nombre y permisos. El administrador no aparece: no se edita. */
@Composable
fun RolesEditor(me: LocalUser, onClose: () -> Unit) {
    val vm = appViewModel { RolesViewModel(me, it.roles, it.strings) }
    val authorize = rememberAuthorizer(me)
    val action = stringResource(R.string.perm_roles)
    val editing = vm.editing
    if (editing == null) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.roles_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
            BigButton(stringResource(R.string.roles_new), onClick = vm::create)
            Panel(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn {
                    items(vm.list) { r ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = vm.canEdit(r)) { vm.edit(r) }.padding(12.dp)) {
                            Text(r.name, fontWeight = FontWeight.Bold)
                            Text(Perm.defs.filter { r.perms and it.bit != 0L }.map { stringResource(it.label) }.joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = PosMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
            Text(stringResource(R.string.roles_hint), color = PosMuted, fontSize = 13.sp)
            TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
        }
        return
    }
    BackHandler { vm.close() }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Field(vm.name, { vm.name = it }, stringResource(R.string.roles_name))
        Text(stringResource(R.string.roles_permissions), color = PosMuted)
        Text(stringResource(R.string.roles_lock_hint), color = PosMuted, fontSize = 13.sp)
        Perm.defs.groupBy { it.group }.forEach { (group, defs) ->
            Text(stringResource(group), fontWeight = FontWeight.Bold, color = PosGreenDark)
            defs.filter { vm.canGive(it.bit) }.forEach { d ->
                val on = vm.perms and d.bit != 0L
                Switchline(stringResource(d.label), on) { vm.toggle(d.bit) }
                if (on && d.bit and Perm.LOCKABLE != 0L) Row(Modifier.clickable { vm.toggleLock(d.bit) }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(vm.locked and d.bit != 0L, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(18.dp), tint = PosMuted)
                    Text(stringResource(R.string.roles_ask_authorization), Modifier.padding(start = 6.dp), color = PosMuted, fontSize = 13.sp)
                }
            }
        }
        vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        BigButton(stringResource(R.string.common_save)) { authorize(Perm.ROLES, "$action: ${vm.name}", vm::save) }
        if (editing.id != 0L) TextButton(onClick = { authorize(Perm.ROLES, "$action: ${vm.name}", vm::delete) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.roles_delete), color = PosError) }
        TextButton(onClick = vm::close, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}
