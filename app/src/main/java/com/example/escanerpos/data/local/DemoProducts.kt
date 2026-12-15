package com.example.escanerpos.data.local

import com.example.escanerpos.domain.model.LocalProduct

/** Productos de ejemplo para el botón escondido de Configuración. Códigos 99…: no chocan con códigos reales de México (750). */
val DemoProducts: List<LocalProduct> = listOf(
    Triple("Refresco de cola 600 ml", "Bebidas", 1850), Triple("Agua natural 1 L", "Bebidas", 1200),
    Triple("Jugo de naranja 1 L", "Bebidas", 3200), Triple("Café soluble 120 g", "Abarrotes", 7990),
    Triple("Arroz 1 kg", "Abarrotes", 2950), Triple("Frijol negro 1 kg", "Abarrotes", 3800),
    Triple("Aceite vegetal 900 ml", "Abarrotes", 4500), Triple("Atún en agua 140 g", "Enlatados", 2150),
    Triple("Leche entera 1 L", "Lácteos", 2700), Triple("Papas fritas 45 g", "Botanas", 1700),
    Triple("Galletas de chocolate 300 g", "Botanas", 3450), Triple("Jabón de barra 200 g", "Limpieza", 1600),
    Triple("Papel higiénico 4 rollos", "Limpieza", 3900),
).mapIndexed { i, (title, category, cents) ->
    LocalProduct(barcode = "99000000%04d".format(i + 1), title = title, category = category, priceCents = cents.toLong(), stock = 20.0)
} + listOf(
    LocalProduct(barcode = "9900000001001", title = "Queso Oaxaca", category = "Salchichonería", priceCents = 16500, byWeight = true, stock = 4.5),
    LocalProduct(barcode = "9900000001002", title = "Jitomate", category = "Frutas y verduras", priceCents = 3200, byWeight = true, stock = 8.0),
)
