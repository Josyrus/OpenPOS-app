package com.example.escanerpos.domain

private val smallWords = setOf("de", "del", "la", "las", "el", "los", "y", "e", "en", "con", "a", "al", "para", "sin", "o")

/** Iniciales para el cuadro del producto sin foto: dos palabras importantes ("Refresco de cola 600 ml" → "RC"). */
fun initials(title: String): String {
    val words = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() && it[0].isLetter() }
    val main = words.filter { it.lowercase() !in smallWords }.ifEmpty { words }
    return main.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { title.trim().take(1).uppercase() }
}
