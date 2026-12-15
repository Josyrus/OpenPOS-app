package com.example.escanerpos.ui.pc.waiter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.escanerpos.domain.waiter.DraftLine

/**
 * Pedidos del mesero sin enviar a cocina (por mesa) y la mesa elegida. Viven en la sesión, no en la pantalla:
 * sobreviven a abrir Configuración y volver; al cambiar de sesión se crea otro.
 */
class WaiterOrders {
    var drafts by mutableStateOf(mapOf<Int, List<DraftLine>>())
    var selectedTable by mutableStateOf<Int?>(null)
    val unsentCount get() = drafts.values.sumOf { lines -> lines.sumOf { it.qty } }
}
