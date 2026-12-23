package com.josyrus.openpos.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.josyrus.openpos.ui.theme.PosAlt
import com.josyrus.openpos.ui.theme.PosBorder
import com.josyrus.openpos.ui.theme.PosCustomer
import com.josyrus.openpos.ui.theme.PosDanger
import com.josyrus.openpos.ui.theme.PosGreen
import com.josyrus.openpos.ui.theme.PosGreenDark
import com.josyrus.openpos.ui.theme.PosMuted
import com.josyrus.openpos.ui.theme.PosOnWarning
import com.josyrus.openpos.ui.theme.PosOrder
import com.josyrus.openpos.ui.theme.PosSuccess
import com.josyrus.openpos.ui.theme.PosSurface
import com.josyrus.openpos.ui.theme.PosText
import com.josyrus.openpos.ui.theme.PosWarning

/** Los botones del POS de escritorio: el color dice qué hace. Plain = blanco con borde. */
enum class Kind { Primary, Success, Danger, Warning, Customer, Order, Plain }

@Composable
fun PosButton(text: String, kind: Kind = Kind.Primary, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val back = when (kind) {
        Kind.Primary -> PosGreen
        Kind.Success -> PosSuccess
        Kind.Danger -> PosDanger
        Kind.Warning -> PosWarning
        Kind.Customer -> PosCustomer
        Kind.Order -> PosOrder
        Kind.Plain -> PosSurface
    }
    val front = when (kind) { Kind.Plain -> PosText; Kind.Warning -> PosOnWarning; else -> Color.White }
    Button(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = RoundedCornerShape(6.dp), contentPadding = PaddingValues(horizontal = 14.dp),
        border = if (kind == Kind.Plain) BorderStroke(1.dp, PosBorder) else null,
        colors = ButtonDefaults.buttonColors(containerColor = back, contentColor = front, disabledContainerColor = PosBorder, disabledContentColor = PosMuted)) {
        icon?.let { Icon(painterResource(it), null, Modifier.padding(end = 8.dp).size(20.dp)) }
        Text(text, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Una de varias opciones en fila, que se desliza si no caben: categorías, periodos, pestañas. */
@Composable
fun <T> Chips(options: List<T>, selected: T, modifier: Modifier = Modifier, label: @Composable (T) -> String, wrap: Boolean = false, onPick: (T) -> Unit) {
    val space = Arrangement.spacedBy(6.dp)
    val chips = @Composable {
        options.forEach { o ->
            val on = o == selected
            Text(label(o), color = if (on) Color.White else PosText, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, maxLines = 1,
                modifier = Modifier.clip(CircleShape).background(if (on) PosGreen else PosSurface).border(1.dp, if (on) PosGreen else PosBorder, CircleShape)
                    .selectable(on, role = Role.Tab) { onPick(o) }.padding(horizontal = 14.dp, vertical = 11.dp))
        }
    }
    // En renglones cuando todas deben verse (formas de pago); en fila que se desliza cuando pueden ser muchas.
    if (wrap) FlowRow(modifier, horizontalArrangement = space, verticalArrangement = space) { chips() }
    else Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = space) { chips() }
}

/** Dos [Kpi] lado a lado, de la misma altura. */
@Composable
fun KpiRow(content: @Composable RowScope.() -> Unit) = Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** Tarjeta con un número importante, como las de Estadísticas y Devoluciones del POS. */
@Composable
fun Kpi(title: String, value: String, modifier: Modifier = Modifier, note: String = "", color: Color = PosGreenDark) =
    Panel(modifier.fillMaxHeight()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = PosMuted, fontSize = 13.sp)
            Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (note.isNotEmpty()) Text(note, color = PosMuted, fontSize = 12.sp)
        }
    }

/** Título de un panel, en el color del tema. */
@Composable
fun PanelTitle(text: String) = Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PosGreenDark)

/** Renglón de una lista: título, detalle y algo a la derecha; alterno en gris, como las tablas del POS. */
@Composable
fun ListRow(title: String, detail: String = "", right: String = "", rightColor: Color = PosText, index: Int = 0, onClick: (() -> Unit)? = null) =
    Row(Modifier.background(if (index % 2 == 1) PosAlt else PosSurface).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            if (detail.isNotEmpty()) Text(detail, color = PosMuted, fontSize = 13.sp)
        }
        if (right.isNotEmpty()) Text(right, color = rightColor, fontWeight = FontWeight.Bold)
    }
