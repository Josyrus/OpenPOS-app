package com.josyrus.openpos.ui.app

import androidx.compose.runtime.Composable
import com.josyrus.openpos.ui.chooser.ModeChooserScreen
import com.josyrus.openpos.ui.common.ScreenScope
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.local.LocalApp
import com.josyrus.openpos.ui.pc.PcApp

/** Raíz de la app: el modo elegido, o la pregunta de cómo se va a usar. */
@Composable
fun AppRoot() {
    val vm = appViewModel { AppViewModel(it.prefs, it.theme) }
    when (vm.mode) {
        "local" -> ScreenScope("local") { LocalApp(onUsePc = { vm.choose("pc") }) }
        "pc" -> ScreenScope("pc") { PcApp(onUseLocal = { vm.choose("local") }) }
        else -> ModeChooserScreen(onChoose = vm::choose)
    }
}
