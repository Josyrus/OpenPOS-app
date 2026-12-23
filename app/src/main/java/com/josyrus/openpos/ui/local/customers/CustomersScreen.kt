package com.josyrus.openpos.ui.local.customers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import com.josyrus.openpos.R
import com.josyrus.openpos.data.local.CustomerRepository
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.ListRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PanelTitle
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.local.components.rememberAuthorizer
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted

class CustomersViewModel(private val customers: CustomerRepository) : ViewModel() {
    var query by mutableStateOf("")
        private set
    var list by mutableStateOf(customers.search())
        private set
    var editing by mutableStateOf<Customer?>(null)
    var error by mutableStateOf<String?>(null)
        private set

    fun search(q: String) { query = q; list = customers.search(q) }
    fun close() { editing = null; error = null; search(query) }
    fun save(c: Customer) { error = customers.save(c); if (error == null) close() }
    fun delete(c: Customer, by: LocalUser) { customers.delete(c, by); close() }
}

/** Clientes: sus datos y el descuento que se les aplica solo al elegirlos en Ventas. */
@Composable
fun CustomersScreen(user: LocalUser) {
    val vm = appViewModel { CustomersViewModel(it.customers) }
    vm.editing?.let { c -> BackHandler(onBack = vm::close); return CustomerEditor(vm, user, c) }
    Column(Modifier.fillMaxSize().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(vm.query, vm::search, stringResource(R.string.common_search), modifier = Modifier.weight(1f))
            if (user.role.has(Perm.CUSTOMERS)) PosButton(stringResource(R.string.common_new), icon = R.drawable.ic_user_plus) { vm.editing = Customer() }
        }
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.list.isEmpty()) Text(stringResource(R.string.customers_none), Modifier.padding(14.dp), color = PosMuted)
            LazyColumn {
                itemsIndexed(vm.list, key = { _, c -> c.id }) { i, c ->
                    ListRow(c.name, "${c.number} · ${c.phone}", if (c.discount > 0) "−${formatQty(c.discount)}%" else "", index = i) { vm.editing = c }
                }
            }
        }
    }
}

@Composable
private fun CustomerEditor(vm: CustomersViewModel, user: LocalUser, initial: Customer) {
    val authorize = rememberAuthorizer(user)
    var c by remember { mutableStateOf(initial) }
    var discount by remember { mutableStateOf(if (initial.discount > 0) formatQty(initial.discount) else "") }
    var deleting by remember { mutableStateOf(false) }
    val save = stringResource(R.string.customers_save); val delete = stringResource(R.string.customers_delete)
    if (deleting) ConfirmDialog(stringResource(R.string.customers_delete_confirm, initial.name), delete, { deleting = false }) {
        deleting = false
        authorize(Perm.CUSTOMERS_DELETE, "$delete: ${initial.name}") { vm.delete(initial, user) }
    }
    val percent = if (discount.isBlank()) 0.0 else discount.replace(',', '.').toDoubleOrNull()
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PanelTitle(if (initial.id == 0L) stringResource(R.string.customers_new) else initial.name)
        Field(c.name, { c = c.copy(name = it.take(100)) }, stringResource(R.string.common_name))
        Field(c.phone, { c = c.copy(phone = it.take(30)) }, stringResource(R.string.customers_phone), KeyboardType.Phone)
        Field(c.number, { c = c.copy(number = it.filter(Char::isDigit).take(20)) }, stringResource(R.string.customers_number), KeyboardType.Number)
        Text(stringResource(R.string.customers_number_hint), color = PosMuted, fontSize = 13.sp)
        Field(c.email, { c = c.copy(email = it.take(120)) }, stringResource(R.string.customers_email), KeyboardType.Email)
        Field(c.rfc, { c = c.copy(rfc = it.uppercase().take(13)) }, stringResource(R.string.customers_rfc))
        Field(discount, { discount = it }, stringResource(R.string.customers_discount), KeyboardType.Decimal)
        vm.error?.let { Text(it, color = PosError) }
        if (user.role.has(Perm.CUSTOMERS)) PosButton(save, Kind.Success, Modifier.fillMaxWidth(), enabled = percent != null) {
            authorize(Perm.CUSTOMERS, "$save: ${c.name}") { vm.save(c.copy(discount = percent!!)) }
        }
        if (initial.id > 0 && user.role.has(Perm.CUSTOMERS_DELETE)) PosButton(delete, Kind.Danger, Modifier.fillMaxWidth(), R.drawable.ic_trash) { deleting = true }
        TextButton(onClick = vm::close, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}
