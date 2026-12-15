package com.example.escanerpos.ui.pc.scan

/**
 * Qué hace un código escaneado. Todo se registra en el POS a nombre de quien tenga la sesión abierta allá.
 * [managersOnly]: solo gerente y administrador, como la pantalla Productos del POS; al vendedor ni se le muestra.
 */
enum class ScanMode(val label: String, val hint: String, val managersOnly: Boolean = false) {
    Sell("Vender", "Toca ESCANEAR y apunta al código de barras.\nEl producto aparece en el ticket del POS."),
    Refund("Devolución", "Escanea el producto devuelto.\nSe registra igual que en Devoluciones del POS."),
    Stock("Inventario", "Escanea un producto para sumar existencias.\nQueda registrado en el POS a nombre de la sesión abierta.", true),
    Edit("Editar", "Escanea o busca un producto para cambiar su nombre, precio, categoría o tomarle foto.", true),
    Label("Etiqueta", "Escanea o busca un producto para imprimir su etiqueta\n(impresora Bluetooth en Configuración)."),
}
