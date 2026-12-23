package com.josyrus.openpos.ui.local.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Pending(val perm: Long, val action: String, val then: () -> Unit)

/**
 * Los candados del POS: regresa la función que hace algo que pide [perm]. Sin candado se hace directo; con candado, pide el usuario
 * y la contraseña de alguien que tenga ese permiso y el de Autorizar. Queda en Registros y se avisa por Telegram.
 */
@Composable
fun rememberAuthorizer(user: LocalUser): (perm: Long, action: String, then: () -> Unit) -> Unit {
    var pending by remember { mutableStateOf<Pending?>(null) }
    pending?.let { AuthorizeDialog(user, it) { pending = null } }
    return { perm, action, then ->
        if (!user.role.has(perm)) Unit // la pantalla no lo ofrece; por si acaso, no se hace
        else if (!user.role.needsAuthorization(perm)) then()
        else pending = Pending(perm, action, then)
    }
}

/** Una pantalla con candado: no se ve hasta que alguien la autoriza; al salir de ella se vuelve a cerrar. */
@Composable
fun Gate(user: LocalUser, perm: Long, action: String, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(!user.role.needsAuthorization(perm)) }
    if (open) return content()
    val authorize = rememberAuthorizer(user)
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(48.dp), tint = PosMuted)
        Text(stringResource(R.string.auth_locked_section), color = PosMuted, textAlign = TextAlign.Center)
        PosButton(stringResource(R.string.auth_to_see)) { authorize(perm, action) { open = true } }
    }
}

@Composable
private fun AuthorizeDialog(user: LocalUser, p: Pending, onClose: () -> Unit) {
    val c = appContainer()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var tries by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    PosDialog(stringResource(R.string.auth_title), onClose, stringResource(R.string.auth_button), enabled = !busy && name.isNotBlank() && pass.isNotEmpty(), onConfirm = {
        if (c.loginLock.locked) { error = c.strings(R.string.login_too_many_attempts); return@PosDialog }
        busy = true
        scope.launch {
            val boss = withContext(Dispatchers.Default) { c.users.login(name, pass) } // calcular la contraseña tarda: fuera de la pantalla
            c.loginLock.record(boss != null)
            busy = false
            pass = ""
            if (boss != null && boss.role.has(Perm.AUTHORIZE) && boss.role.has(p.perm)) {
                c.logs.authorized(p.action, user, boss)
                c.telegram.notify(c.strings(R.string.auth_notice), p.action, c.strings(R.string.auth_notice_who, user.fullName, boss.fullName))
                onClose()
                p.then()
            } else if (++tries >= 3) onClose()
            else error = if (boss == null) c.strings(R.string.login_wrong_credentials) else c.strings(R.string.auth_cannot, boss.fullName)
        }
    }) {
        Text(stringResource(R.string.auth_needed, p.action), color = PosMuted)
        Field(name, { name = it }, stringResource(R.string.common_username))
        Field(pass, { pass = it }, stringResource(R.string.common_password), KeyboardType.Password, true)
        error?.let { Text(it, color = PosError) }
    }
}
