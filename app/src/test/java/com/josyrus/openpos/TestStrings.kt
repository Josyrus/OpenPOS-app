package com.josyrus.openpos

import com.josyrus.openpos.i18n.AppStrings
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Lee res/values<suffix>/strings.xml: nombre -> texto ya sin el escape de Android (\', \", \n, comillas de fuera). */
fun readStrings(suffix: String = ""): Map<String, String> {
    val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/values$suffix/strings.xml")).getElementsByTagName("string")
    return (0 until nodes.length).map { nodes.item(it) }.associate { n ->
        val raw = n.textContent.let { if (it.length > 1 && it.startsWith('"') && it.endsWith('"')) it.drop(1).dropLast(1) else it }
        n.attributes.getNamedItem("name").nodeValue to raw.replace("\\n", "\n").replace("\\'", "'").replace("\\\"", "\"").replace("\\@", "@")
    }
}

/** [AppStrings] en español para pruebas sin teléfono: busca el nombre de cada R.string en values/strings.xml. */
object TestStrings : AppStrings {
    private val spanish = readStrings()
    private val names = R.string::class.java.fields.associate { it.getInt(null) to it.name }

    override fun get(id: Int, args: Array<out Any>): String {
        val text = spanish.getValue(names.getValue(id))
        return if (args.isEmpty()) text else String.format(text, *args)
    }
}
