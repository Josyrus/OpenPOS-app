package com.josyrus.openpos.ui.local.users

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.camera.rememberCameraCapture
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted

/** Alta o edición de un usuario: datos, rol, activo, contraseña y borrar. */

@Composable
fun UserEditor(me: LocalUser, initial: LocalUser?, onClose: () -> Unit) {
    val vm = appViewModel { UserEditorViewModel(me, initial, it.users, it.roles) }
    val self = vm.self
    val authorize = rememberAuthorizer(me)
    val saveAction = stringResource(R.string.perm_users); val deleteAction = stringResource(R.string.users_delete_user)
    val takePhoto = rememberCameraCapture("usuario.jpg", onResult = { saved, file -> if (saved) vm.onPhoto(file) }, onDenied = {})

    if (vm.confirmDelete) AlertDialog(
        onDismissRequest = { vm.confirmDelete = false },
        title = { Text(stringResource(R.string.users_delete_confirm, initial!!.fullName)) },
        text = { Text(stringResource(R.string.users_delete_hint)) },
        confirmButton = { HideNavigationBar(); TextButton(onClick = { vm.confirmDelete = false; authorize(Perm.USERS_DELETE, "$deleteAction: ${initial!!.fullName}") { if (vm.delete()) onClose() } }) { Text(stringResource(R.string.users_delete), color = PosError) } },
        dismissButton = { TextButton(onClick = { vm.confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
    )

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (initial == null) stringResource(R.string.users_new_user) else stringResource(R.string.users_edit_user), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PosGreenDark)
        Field(vm.username, { vm.username = it }, stringResource(R.string.common_username))
        Field(vm.fullName, { vm.fullName = it }, stringResource(R.string.users_full_name))
        // Nadie cambia su propio rol ni se desactiva: evita quedarse sin administrador.
        if (!self) {
            Text(stringResource(R.string.users_role), color = PosMuted)
            if (vm.choices.isEmpty()) Text(stringResource(R.string.roles_none), color = PosError, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.choices.forEach { r ->
                    if (r == vm.role) Button(onClick = {}, shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(roleTitle(r), fontSize = 13.sp) }
                    else OutlinedButton(onClick = { vm.role = r }, shape = RoundedCornerShape(6.dp)) { Text(roleTitle(r), fontSize = 13.sp) }
                }
            }
            Switchline(stringResource(R.string.users_active), vm.active) { vm.active = it }
        }
        Field(vm.pass, { vm.pass = it }, if (initial == null) stringResource(R.string.common_password_min) else stringResource(R.string.users_new_password),
            KeyboardType.Password, true)
        vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        if (initial != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            vm.photo?.let { Thumb(it, 64) }
            PosButton(stringResource(if (vm.photo == null) R.string.common_take_photo else R.string.common_change_photo), Kind.Plain, onClick = takePhoto)
        }
        // Lo propio (nombre y contraseña) no es administrar usuarios: no pide ese permiso.
        BigButton(stringResource(R.string.common_save), vm.canSave) { if (self) { if (vm.save()) onClose() } else authorize(Perm.USERS, "$saveAction: ${vm.fullName}") { if (vm.save()) onClose() } }
        if (initial != null && !self && me.role.has(Perm.USERS_DELETE)) TextButton(onClick = { vm.confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.users_delete_user), color = PosError)
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}
