package com.josyrus.openpos.ui.local.settings

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.josyrus.openpos.R
import com.josyrus.openpos.data.hub.CustomerApi
import com.josyrus.openpos.data.local.GameItem
import com.josyrus.openpos.data.local.GameRepository
import com.josyrus.openpos.device.photo.PhotoProcessor
import com.josyrus.openpos.device.printer.QrCode
import com.josyrus.openpos.domain.Returns
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.ui.camera.rememberCameraCapture
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.ConfirmDialog
import com.josyrus.openpos.ui.components.Field
import com.josyrus.openpos.ui.components.Kind
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PanelTitle
import com.josyrus.openpos.ui.components.PosButton
import com.josyrus.openpos.ui.components.PosDialog
import com.josyrus.openpos.ui.components.Switchline
import com.josyrus.openpos.ui.components.Thumb
import com.josyrus.openpos.ui.local.Section
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosMuted
import kotlinx.coroutines.launch

// Ajustes sencillos: cada campo lee y guarda su clave de la tabla settings al cambiarlo, como en el POS ("los cambios se guardan solos").

@Composable
private fun Saved(key: String, label: String, keyboard: KeyboardType = KeyboardType.Text, max: Int = 200, filter: (Char) -> Boolean = { true }) {
    val settings = appContainer().settings
    var v by remember { mutableStateOf(settings.get(key)) }
    Field(v, { v = it.filter(filter).take(max); settings.set(key, v.trim()) }, label, keyboard)
}

@Composable
private fun SavedLines(key: String, label: String) {
    val settings = appContainer().settings
    var v by remember { mutableStateOf(settings.get(key)) }
    OutlinedTextField(v, { v = it.take(500); settings.set(key, v.trim()) }, Modifier.fillMaxWidth(), label = { Text(label) }, minLines = 2, maxLines = 5, shape = RoundedCornerShape(6.dp))
}

@Composable
private fun SavedSwitch(key: String, label: String, default: String = "0") {
    val settings = appContainer().settings
    var on by remember { mutableStateOf(settings.get(key, default) == "1") }
    Switchline(label, on) { on = it; settings.set(key, if (it) "1" else "0") }
}

@Composable
private fun Page(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }

@Composable
private fun Card(title: String, content: @Composable () -> Unit) = Panel(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { PanelTitle(title); content() }
}

@Composable
private fun Hint(text: String) = Text(text, color = PosMuted, fontSize = 13.sp)

/** Lo demás de Tienda: datos del ticket, corte a ciegas y qué secciones se usan. */
@Composable
fun StoreExtras(restaurant: Boolean) {
    val settings = appContainer().settings
    Card(stringResource(R.string.settings_ticket_data)) {
        SavedLines("contact", stringResource(R.string.settings_contact))
        SavedLines("ticket_footer", stringResource(R.string.settings_footer))
    }
    Card(stringResource(R.string.section_cut)) {
        SavedSwitch("blind_cut", stringResource(R.string.settings_blind_cut))
        Hint(stringResource(R.string.settings_blind_cut_hint))
    }
    Card(stringResource(R.string.settings_sections)) {
        Hint(stringResource(R.string.settings_sections_hint))
        var hidden by remember { mutableStateOf(settings.get("hidden_sections").split(',').filter { it.isNotEmpty() }.toSet()) }
        Section.entries.filter { it.key.isNotEmpty() && !(restaurant && it == Section.Returns) }.forEach { s ->
            Switchline(stringResource(s.label), s.key !in hidden) { on -> hidden = if (on) hidden - s.key else hidden + s.key; settings.set("hidden_sections", hidden.joinToString(",")) }
        }
    }
}

/** Cobro por transferencia: lo que se le enseña al cliente al cobrar. */
@Composable
fun PaymentsConfig() = Page {
    val settings = appContainer().settings
    val context = LocalContext.current
    var codi by remember { mutableStateOf(settings.get("codi")) }
    var error by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { val text = readQr(context, uri); error = text == null; if (text != null) { codi = text; settings.set("codi", text) } }
    }
    Card(stringResource(R.string.settings_transfer)) {
        Saved("transfer_clabe", stringResource(R.string.settings_clabe), KeyboardType.Number, 18, Char::isDigit)
        Saved("transfer_holder", stringResource(R.string.settings_holder))
        Saved("transfer_bank", stringResource(R.string.settings_bank))
    }
    Card(stringResource(R.string.pay_codi_qr)) {
        Hint(stringResource(R.string.settings_codi_hint))
        if (codi.isNotEmpty()) Image(remember(codi) { QrCode.bitmap(codi).asImageBitmap() }, stringResource(R.string.pay_codi_qr), Modifier.size(180.dp))
        if (error) Text(stringResource(R.string.settings_codi_not_found), color = PosError)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PosButton(stringResource(R.string.settings_choose_image), Kind.Plain, icon = R.drawable.ic_qrcode) { pick.launch("image/*") }
            if (codi.isNotEmpty()) TextButton(onClick = { codi = ""; settings.set("codi", "") }) { Text(stringResource(R.string.common_remove), color = PosError) }
        }
    }
}

/** El texto del QR de una captura de pantalla; null si no trae ninguno. */
private fun readQr(context: Context, uri: Uri): String? = runCatching {
    val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
    val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(size.outWidth, size.outHeight) / 1600) })
    val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width, b.height, px))), mapOf(DecodeHintType.TRY_HARDER to true)).text
}.getOrNull()

/** Política de devoluciones: por falla la marca la ley; sin falla, los días que quiera la tienda. */
@Composable
fun ReturnsConfig() = Page {
    Card(stringResource(R.string.settings_returns)) {
        Hint(stringResource(R.string.returns_defect_hint, Returns.DEFECT_DAYS))
        Saved("return_days", stringResource(R.string.settings_return_days), KeyboardType.Number, 3, Char::isDigit)
        Hint(stringResource(R.string.settings_return_days_hint))
        SavedSwitch("notify_returns", stringResource(R.string.settings_notify_returns), "1")
        Hint(stringResource(R.string.settings_notify_returns_hint))
    }
}

/** Avisos al administrador por Telegram, con su propio bot. */
@Composable
fun TelegramConfig() = Page {
    val telegram = appContainer().telegram
    val strings = appContainer().strings
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(telegram.enabled) }
    var token by remember { mutableStateOf(telegram.token) }
    var chat by remember { mutableStateOf(telegram.chatId) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    Card(stringResource(R.string.settings_telegram)) {
        Hint(stringResource(R.string.telegram_hint))
        Switchline(stringResource(R.string.telegram_enable), on) { on = it; telegram.enabled = it }
        Field(token, { token = it; telegram.token = it }, stringResource(R.string.telegram_token), KeyboardType.Password, true)
        Field(chat, { chat = it; telegram.chatId = it }, stringResource(R.string.telegram_chat))
        PosButton(stringResource(R.string.telegram_test), Kind.Plain, icon = R.drawable.ic_send, enabled = !busy && token.isNotBlank() && chat.isNotBlank()) {
            busy = true
            scope.launch {
                val error = telegram.send(strings(R.string.telegram_test_message))
                result = (error ?: strings(R.string.telegram_sent)) to (error != null)
                busy = false
            }
        }
        result?.let { (text, bad) -> Text(text, color = if (bad) PosError else PosMuted) }
    }
}

/** El menú web de los clientes: su diseño, el wifi que se imprime en el QR y los juegos. */
@Composable
fun MenuConfig(user: LocalUser) = Page {
    val settings = appContainer().settings
    if (user.role.has(Perm.CFG_STORE)) {
        Card(stringResource(R.string.settings_menu)) {
            Hint(stringResource(R.string.settings_menu_hint))
            val names = listOf(R.string.design_classic, R.string.design_elegant, R.string.design_drawn, R.string.design_bar, R.string.design_orange)
            var design by remember { mutableStateOf(settings.get("menu_design", CustomerApi.DESIGNS[0])) }
            Chips(CustomerApi.DESIGNS, design, label = { stringResource(names[CustomerApi.DESIGNS.indexOf(it)]) }) { design = it; settings.set("menu_design", it) }
        }
        Card(stringResource(R.string.settings_guest_wifi)) {
            Hint(stringResource(R.string.settings_guest_wifi_hint))
            Saved("wifi_ssid", stringResource(R.string.settings_wifi_name), max = 32)
            Saved("wifi_password", stringResource(R.string.settings_wifi_password), max = 63)
        }
    }
    if (user.role.has(Perm.CFG_GAMES)) {
        Card(stringResource(R.string.games_title)) {
            SavedSwitch("game_truth", stringResource(R.string.games_truth))
            SavedSwitch("game_guess", stringResource(R.string.games_guess))
        }
        GameItems(user)
    }
}

@Composable
private fun GameItems(user: LocalUser) {
    val games = appContainer().games
    var version by remember { mutableStateOf(0) }
    var adding by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<GameItem?>(null) }
    val items = remember(version) { games.characters() + games.prompts() }
    deleting?.let { i -> ConfirmDialog(i.text, stringResource(R.string.users_delete), { deleting = null }) { games.delete(i, user); deleting = null; version++ } }
    adding?.let { kind -> AddGameItem(kind, { adding = null }) { adding = null; version++ } }
    listOf(GameRepository.CHARACTER to R.string.games_characters, "verdad" to R.string.games_truths, "reto" to R.string.games_dares).forEach { (kind, title) ->
        Card(stringResource(title)) {
            Hint(stringResource(R.string.games_default_hint))
            items.filter { it.kind == kind }.forEach { i ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (kind == GameRepository.CHARACTER) Thumb(remember(i.id) { games.photo(i.id) })
                    Text(i.text, Modifier.weight(1f))
                    TextButton(onClick = { deleting = i }) { Text("✕", color = PosError) }
                }
            }
            PosButton(stringResource(R.string.common_add), Kind.Plain, icon = R.drawable.ic_plus) { adding = kind }
        }
    }
}

@Composable
private fun AddGameItem(kind: String, onDismiss: () -> Unit, onAdded: () -> Unit) {
    val games = appContainer().games
    val character = kind == GameRepository.CHARACTER
    var text by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<ByteArray?>(null) }
    var full by remember { mutableStateOf(false) }
    val takePhoto = rememberCameraCapture("personaje.jpg", onResult = { saved, file -> if (saved) photo = PhotoProcessor.productPhoto(file) }, onDenied = {})
    PosDialog(stringResource(R.string.common_add), onDismiss, stringResource(R.string.common_save), text.isNotBlank() && (!character || photo != null), onConfirm = {
        if (if (character) games.addCharacter(text, photo!!) else games.addPrompt(kind, text)) onAdded() else full = true
    }) {
        Field(text, { text = it.take(if (character) 30 else 200) }, stringResource(if (character) R.string.common_name else R.string.games_phrase))
        if (character) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            photo?.let { Thumb(it, 64) }
            PosButton(stringResource(R.string.common_take_photo), Kind.Plain, onClick = takePhoto)
        }
        if (full) Text(stringResource(R.string.games_full), color = PosError)
    }
}
