package com.josyrus.openpos.ui.local.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Money
import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.ui.common.appContainer
import com.josyrus.openpos.ui.components.Chips
import com.josyrus.openpos.ui.components.Kpi
import com.josyrus.openpos.ui.components.KpiRow
import com.josyrus.openpos.ui.components.Panel
import com.josyrus.openpos.ui.components.PanelTitle
import com.josyrus.openpos.ui.local.components.Period
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosDanger
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosMuted

/** Estadísticas: en restaurante, mesas, platillos y meseros; en comercio, las devoluciones. */
@Composable
fun StatsScreen(restaurant: Boolean) {
    var period by rememberSaveable { mutableStateOf(Period.Week) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Chips(Period.entries, period, label = { stringResource(it.label) }) { period = it }
        if (restaurant) RestaurantStats(period) else ReturnStats(period)
    }
}

@Composable
private fun RestaurantStats(p: Period) {
    val stats = appContainer().stats
    val usage = remember(p) { stats.tableUsage(p.from, p.to) }
    val dishes = remember(p) { stats.topDishes(p.from, p.to) }
    val waiters = remember(p) { stats.waiters(p.from, p.to) }
    val ratings = remember(p) { stats.ratings(p.from, p.to) }
    KpiRow {
        Kpi(stringResource(R.string.stats_tables_served), usage.sumOf { it.visits }.toString(), Modifier.weight(1f))
        Kpi(stringResource(R.string.stats_guests), usage.sumOf { it.guests }.toString(), Modifier.weight(1f))
    }
    KpiRow {
        Kpi(stringResource(R.string.stats_avg_rating), if (ratings.isEmpty()) "—" else "%.1f ★".format(ratings.map { it.stars }.average()), Modifier.weight(1f),
            stringResource(R.string.stats_ratings, ratings.size))
        Kpi(stringResource(R.string.stats_top_dish), dishes.firstOrNull()?.title ?: "—", Modifier.weight(1f), dishes.firstOrNull()?.let { "×${formatQty(it.qty)}" }.orEmpty())
    }
    Bars(stringResource(R.string.stats_most_used_tables), usage.sortedByDescending { it.visits }.map { Triple(it.name, it.visits.toDouble(), it.visits.toString()) })
    Bars(stringResource(R.string.stats_top_dishes), dishes.map { Triple(it.title, it.qty, "${formatQty(it.qty)} · ${Money.format(it.cents)}") })
    Bars(stringResource(R.string.stats_waiters), waiters.map { w ->
        Triple(w.name, w.score, "%.0f".format(w.score) + " · " + stringResource(R.string.stats_waiter_line, w.tables, w.guests, if (w.ratings > 0) "%.1f ★".format(w.avgStars) else "—"))
    }, stringResource(R.string.stats_waiters_hint), max = 100.0)
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PanelTitle(stringResource(R.string.stats_comments))
            val comments = ratings.filter { it.comment.isNotEmpty() }
            if (comments.isEmpty()) Text(stringResource(R.string.stats_no_comments), color = PosMuted)
            comments.take(30).forEach { Text("${"★".repeat(it.stars)}  ${it.waiter} · ${it.date.take(10)}\n${it.comment}") }
        }
    }
}

@Composable
private fun ReturnStats(p: Period) {
    val sales = appContainer().sales
    val list = remember(p) { sales.returns(p.from, p.to) }
    val sold = remember(p) { sales.countSales(p.from, p.to) }
    KpiRow {
        Kpi(stringResource(R.string.section_returns), list.size.toString(), Modifier.weight(1f), stringResource(R.string.stats_of_sales, sold))
        Kpi(stringResource(R.string.returns_amount), Money.format(list.sumOf { it.refundCents }), Modifier.weight(1f))
    }
    KpiRow {
        Kpi(stringResource(R.string.stats_waste), Money.format(list.filter { !it.restock }.sumOf { it.refundCents }), Modifier.weight(1f), stringResource(R.string.stats_waste_hint), PosDanger)
        val defects = list.count { it.defect }
        Kpi(stringResource(R.string.stats_by_defect), if (list.isEmpty()) "—" else "${defects * 100 / list.size}%", Modifier.weight(1f),
            stringResource(R.string.stats_defect_policy, defects, list.size - defects))
    }
    Bars(stringResource(R.string.stats_most_returned), list.groupBy { it.title }.map { (t, l) -> Triple(t, l.size.toDouble(), "${l.size} · ${Money.format(l.sumOf { it.refundCents })}") }.top(),
        stringResource(R.string.stats_most_returned_hint))
    Bars(stringResource(R.string.stats_reasons), list.groupBy { it.reason }.map { (r, l) -> Triple(r, l.size.toDouble(), l.size.toString()) }.top())
    Bars(stringResource(R.string.stats_by_cashier), list.groupBy { it.seller }.map { (s, l) -> Triple(s, l.size.toDouble(), "${l.size} · ${Money.format(l.sumOf { it.refundCents })}") }.top())
}

private fun List<Triple<String, Double, String>>.top() = sortedByDescending { it.second }.take(10)

/** Barras horizontales: nombre y valor escritos arriba de cada barra, para leerlos sin depender del color. */
@Composable
private fun Bars(title: String, rows: List<Triple<String, Double, String>>, hint: String = "", max: Double = rows.maxOfOrNull { it.second } ?: 0.0) =
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelTitle(title)
            if (hint.isNotEmpty()) Text(hint, color = PosMuted, fontSize = 13.sp)
            if (rows.isEmpty()) Text(stringResource(R.string.stats_no_data), color = PosMuted)
            rows.forEach { (name, value, text) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row { Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold); Text(text, fontSize = 13.sp) }
                    Box(Modifier.fillMaxWidth().height(8.dp).background(PosBorder, RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxWidth(if (max > 0) (value / max).toFloat().coerceIn(0f, 1f) else 0f).height(8.dp).background(PosGreen, RoundedCornerShape(4.dp)))
                    }
                }
            }
        }
    }
