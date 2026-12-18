package com.josyrus.openpos.ui.local.users

import androidx.compose.ui.res.stringResource
import com.josyrus.openpos.R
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
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.BigButton
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.HideNavigationBar
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import androidx.compose.material3.Switch
import com.josyrus.openpos.domain.model.Role

/** Alta o edición de un usuario: datos, rol, activo, contraseña y borrar. */

@Composable
fun UserEditor(me: LocalUser, initial: LocalUser?, onClose: () -> Unit) {
    val vm = appViewModel { UserEditorViewModel(me, initial, it.users) }
    val self = vm.self

    if (vm.confirmDelete) AlertDialog(
        onDismissRequest = { vm.confirmDelete = false },
        title = { Text(stringResource(R.string.users_delete_confirm, initial!!.fullName)) },
        text = { Text(stringResource(R.string.users_delete_hint)) },
        confirmButton = { HideNavigationBar(); TextButton(onClick = { if (vm.delete()) onClose() }) { Text(stringResource(R.string.users_delete), color = PosError) } },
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                me.role.assignable.forEach { r ->
                    if (r == vm.role) Button(onClick = {}, shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosGreen)) { Text(stringResource(r.label), fontSize = 13.sp) }
                    else OutlinedButton(onClick = { vm.role = r }, shape = RoundedCornerShape(6.dp)) { Text(stringResource(r.label), fontSize = 13.sp) }
                }
            }
            Switchline(stringResource(R.string.users_active), vm.active) { vm.active = it }
        }
        Field(vm.pass, { vm.pass = it }, if (initial == null) stringResource(R.string.common_password_min) else stringResource(R.string.users_new_password),
            KeyboardType.Password, true)
        vm.error?.let { Text(it, color = PosError, fontSize = 13.sp) }
        BigButton(stringResource(R.string.common_save), vm.canSave) { if (vm.save()) onClose() }
        if (initial != null && !self) TextButton(onClick = { vm.confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.users_delete_user), color = PosError)
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}
