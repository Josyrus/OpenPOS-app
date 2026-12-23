package com.josyrus.openpos.ui.pc.cook

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.data.remote.PosApi
import com.josyrus.openpos.domain.waiter.KitchenItem
import com.josyrus.openpos.domain.waiter.WaiterTable
import com.josyrus.openpos.ui.common.appViewModel
import com.josyrus.openpos.ui.components.ToastHost
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosError
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosSurface
import com.josyrus.openpos.ui.theme.PosText

private val Gray = Color(0xFF9E9E9E)
private val Red = Color(0xFFE53935)
private val Amber = Color(0xFFF9A825)

/** Rojo ↔ ámbar mientras haya platillos sin terminar; el estado también va escrito. */
@Composable
private fun blink(): State<Color> = rememberInfiniteTransition(label = "pendiente")
    .animateColor(Red, Amber, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "pendiente")

/**
 * Cocina: gris = vacía, rojo = sin pendientes, parpadeando = tiene platillos que cocina no ha terminado.
 * Tocar una abre su ticket; deslizar un platillo a la derecha lo marca listo (se queda opaco).
 */
@Composable
fun CookScreen(api: PosApi, onLoggedOut: () -> Unit) {
    val vm = appViewModel { CookViewModel(api, onLoggedOut, it.strings) }
    val blinking by blink()
    fun colorOf(t: WaiterTable) = when {
        t.status == "libre" -> Gray
        t.kitchenPending > 0 -> blinking
        else -> Red
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).navigationBarsPadding()) {
            if (vm.offline) Text(stringResource(R.string.waiter_pos_offline, vm.ip), color = PosError, fontWeight = FontWeight.Bold)
            val table = vm.table
            if (table == null) {
                Text(stringResource(R.string.cook_legend), color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(vm.tables, key = { it.id }) { t ->
                        Column(Modifier.height(100.dp).background(colorOf(t), RoundedCornerShape(10.dp))
                            .clickable(enabled = t.status != "libre") { vm.select(t) }.padding(8.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(t.name, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(when {
                                t.status == "libre" -> stringResource(R.string.cook_empty)
                                t.joinedTo >= 0 -> stringResource(R.string.waiter_with, t.joinedToName)
                                t.kitchenPending > 0 -> stringResource(R.string.cook_pending, t.kitchenPending)
                                else -> stringResource(R.string.cook_nothing_pending)
                            }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                BackHandler(onBack = vm::back)
                // Pestañas: salir del ticket, o cambiar a otra mesa ocupada.
                LazyRow(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Tab(stringResource(R.string.cook_tables_tab), PosSurface, PosText, false, vm::back) }
                    items(vm.tabs, key = { it.id }) { t ->
                        Tab(t.name + if (t.kitchenPending > 0) " · ${t.kitchenPending}" else "", colorOf(t), Color.White, t.id == table.id) { vm.select(t) }
                    }
                }
                Text(table.name + " · " + table.waiter, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.cook_swipe_hint), color = PosMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(vm.items, key = { it.id }) { item ->
                        if (item.done) Dish(item, Modifier.alpha(0.35f))
                        else {
                            val state = rememberSwipeToDismissBoxState()
                            val label = stringResource(R.string.cook_mark_done)
                            SwipeToDismissBox(state, enableDismissFromEndToStart = false, onDismiss = { vm.markDone(item) },
                                backgroundContent = {
                                    Box(Modifier.fillMaxSize().background(PosGreen).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                                        Text("✓ $label", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }) {
                                // Sin deslizar (lector de pantalla): la misma acción en el menú de acciones.
                                Dish(item, Modifier.semantics { customActions = listOf(CustomAccessibilityAction(label) { vm.markDone(item); true }) })
                            }
                        }
                        HorizontalDivider(color = PosBorder)
                    }
                }
            }
        }
        ToastHost(vm.toast, onGone = { vm.toast = null }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun Tab(label: String, color: Color, ink: Color, selected: Boolean, onClick: () -> Unit) =
    Text(label, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.background(color, RoundedCornerShape(8.dp))
            .then(if (selected) Modifier.border(3.dp, PosText, RoundedCornerShape(8.dp)) else Modifier.border(1.dp, PosBorder, RoundedCornerShape(8.dp)))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp))

/** Renglón del ticket de cocina: cantidad grande, platillo y su nota. */
@Composable
private fun Dish(item: KitchenItem, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth().background(PosSurface).padding(vertical = 14.dp, horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${item.qty}×", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (item.note.isNotEmpty()) Text(item.note, color = PosError, fontSize = 15.sp)
        }
        if (item.done) Text("✓", fontSize = 22.sp, color = PosGreen, fontWeight = FontWeight.Bold)
    }
