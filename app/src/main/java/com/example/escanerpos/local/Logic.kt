package com.example.escanerpos.local

import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.roundToLong

// Reglas de la tienda en el teléfono (modo "solo en este teléfono"), sin Android: así se prueban en la PC.

/** Mismos roles y permisos que el POS de escritorio. */
enum class Role(val label: String) {
    Admin("Administrador"), Gerente("Gerente"), Vendedor("Vendedor");

    val canManageProducts get() = this != Vendedor
    val canManageUsers get() = this != Vendedor
    val canEditStore get() = this == Admin
    /** El admin maneja a todos; el gerente solo a vendedores (como UserManagementWidget). */
    fun canManage(target: Role) = this == Admin || (this == Gerente && target == Vendedor)
    /** Roles que puede dar al crear o editar a alguien. */
    val assignable get() = when (this) { Admin -> entries; Gerente -> listOf(Vendedor); Vendedor -> emptyList() }
}

/** Dinero en centavos: con Double, 0.1 + 0.2 no da 0.3 y los cortes no cuadrarían. */
object Money {
    fun format(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val abs = kotlin.math.abs(cents)
        return "$sign$${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }
    /** "12", "12.5", "12,50", "$12.50" → centavos; null si no es un importe válido. */
    fun parse(text: String): Long? {
        val t = text.trim().removePrefix("$").replace(',', '.')
        if (!Regex("^\\d{1,9}(\\.\\d{0,2})?$").matches(t)) return null
        return (t.toBigDecimal() * 100.toBigDecimal()).toLong()
    }
}

/** Cantidad tecleada: piezas enteras o kilos con hasta 3 decimales. */
fun parseQuantity(text: String, byWeight: Boolean): Double? {
    val q = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (q <= 0 || q > 100000) return null
    if (!byWeight && q % 1.0 != 0.0) return null
    return Math.round(q * 1000) / 1000.0
}

fun formatQty(q: Double) = if (q % 1.0 == 0.0) q.toLong().toString() else "%.3f".format(java.util.Locale.US, q).trimEnd('0')

data class CartLine(val productId: Long, val title: String, val priceCents: Long, val byWeight: Boolean, val qty: Double) {
    /** Por peso: el precio es por kilo y la cantidad en kilos. */
    val totalCents get() = (priceCents * qty).roundToLong()
    val unit get() = if (byWeight) "kg" else "pzs"
}

fun cartTotal(lines: List<CartLine>) = lines.sumOf { it.totalCents }

/** Agrega al ticket: si el producto ya está (y es por pieza) suma a su renglón, como el POS. */
fun addToCart(lines: List<CartLine>, line: CartLine): List<CartLine> {
    val i = lines.indexOfFirst { it.productId == line.productId && !it.byWeight }
    if (line.byWeight || i < 0) return lines + line
    return lines.toMutableList().also { it[i] = it[i].copy(qty = it[i].qty + line.qty) }
}

/** Contraseñas con PBKDF2 y sal propia; nunca se guarda la contraseña. */
object Passwords {
    private const val ITERATIONS = 120_000
    // Hex y no Base64: java.util.Base64 no existe en Android 7.
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun derive(alg: String, password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance(alg).generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, 256)).encoded

    fun hash(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        // SHA256 llegó en Android 8; en 7 queda SHA1, que en PBKDF2 sigue siendo seguro.
        val alg = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256"); "PBKDF2WithHmacSHA256" }
                  catch (e: NoSuchAlgorithmException) { "PBKDF2WithHmacSHA1" }
        return "$alg$$ITERATIONS$${hex(salt)}$${hex(derive(alg, password, salt, ITERATIONS))}"
    }

    fun verify(password: String, stored: String): Boolean {
        val p = stored.split('$')
        if (p.size != 4) return false
        val actual = runCatching { derive(p[0], password, unhex(p[2]), p[1].toInt()) }.getOrNull() ?: return false
        return MessageDigest.isEqual(actual, runCatching { unhex(p[3]) }.getOrDefault(ByteArray(0)))
    }
}

data class Ticket(val store: String, val saleId: Long, val date: String, val seller: String,
                  val lines: List<CartLine>, val receivedCents: Long) {
    val totalCents get() = cartTotal(lines)
    val changeCents get() = receivedCents - totalCents
}

/** Ticket en ESC/POS, el lenguaje de casi todas las impresoras térmicas Bluetooth. [width]: 32 (58 mm) o 48 (80 mm). */
object Receipt {
    // Muchas impresoras baratas no traen tabla con acentos: "Jamón" sale como "Jamon" en vez de basura.
    private fun ascii(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        .replace('ñ', 'n').replace('Ñ', 'N').filter { it.code in 32..126 }

    private fun row(left: String, right: String, width: Int): String {
        val l = ascii(left).take(width - right.length - 1)
        return l + " ".repeat(width - l.length - right.length) + right
    }

    fun text(t: Ticket, width: Int): String = buildString {
        appendLine(ascii(t.store).take(width))
        appendLine("Venta ${t.saleId}  ${t.date}")
        appendLine(ascii("Atendió: ${t.seller}").take(width))
        appendLine("-".repeat(width))
        for (l in t.lines) {
            appendLine(ascii(l.title).take(width))
            appendLine(row("  ${formatQty(l.qty)} ${l.unit} x ${Money.format(l.priceCents)}", Money.format(l.totalCents), width))
        }
        appendLine("-".repeat(width))
        appendLine(row("TOTAL", Money.format(t.totalCents), width))
        appendLine(row("Efectivo", Money.format(t.receivedCents), width))
        appendLine(row("Cambio", Money.format(t.changeCents), width))
        appendLine()
        appendLine("Gracias por su compra")
    }

    /** Para otras impresiones (etiquetas): mismo texto sin acentos que el ticket. */
    internal fun plain(s: String) = ascii(s)

    fun escPos(t: Ticket, width: Int): ByteArray {
        val init = byteArrayOf(0x1B, 0x40)                       // reinicia la impresora
        val feedAndCut = byteArrayOf(0x1B, 0x64, 4, 0x1D, 0x56, 1) // avanza 4 renglones y corta (si tiene cuchilla)
        return init + text(t, width).toByteArray(Charsets.US_ASCII) + feedAndCut
    }
}

/**
 * Etiqueta de anaquel en ESC/POS: nombre, precio grande y código de barras CODE128, que lee cualquier lector.
 * Una por copia, separadas por unos renglones; corta al final (si la impresora tiene cuchilla).
 */
object Label {
    fun escPos(title: String, price: String, barcode: String, width: Int, copies: Int = 1): ByteArray {
        val code = Receipt.plain(barcode).take(40)
        require(code.isNotEmpty()) { "Sin código de barras" }
        val one = ArrayList<Byte>()
        fun add(vararg b: Int) = b.forEach { one.add(it.toByte()) }
        fun add(s: String) = s.toByteArray(Charsets.US_ASCII).forEach { one.add(it) }
        add(0x1B, 0x61, 1)                         // centrado
        add(0x1B, 0x45, 1); add(Receipt.plain(title).take(width) + "\n"); add(0x1B, 0x45, 0) // nombre en negritas
        add(0x1D, 0x21, 0x11); add(Receipt.plain(price) + "\n"); add(0x1D, 0x21, 0x00)    // precio a doble tamaño
        add(0x1D, 0x68, 80)                         // alto de las barras (puntos)
        add(0x1D, 0x77, if (code.length > 14 && width < 48) 1 else 2) // ancho: en 58 mm, códigos largos más delgados
        add(0x1D, 0x48, 2)                          // números legibles debajo
        add(0x1D, 0x6B, 73, code.length + 2, '{'.code, 'B'.code); add(code) // GS k 73 = CODE128, juego B
        add(0x1B, 0x64, 3)                          // separación entre etiquetas
        val body = one.toByteArray()
        val init = byteArrayOf(0x1B, 0x40)
        val cut = byteArrayOf(0x1B, 0x64, 2, 0x1D, 0x56, 1)
        return init + (1..copies.coerceIn(1, 50)).fold(ByteArray(0)) { acc, _ -> acc + body } + cut
    }
}
