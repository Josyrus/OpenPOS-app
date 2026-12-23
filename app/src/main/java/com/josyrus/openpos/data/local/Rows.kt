package com.josyrus.openpos.data.local

import android.content.ContentValues
import android.database.Cursor

/** Todas las filas de una consulta, convertidas con [row]. */
internal fun <T> PosDatabase.query(sql: String, vararg args: Any, row: (Cursor) -> T): List<T> =
    readableDatabase.rawQuery(sql, Array(args.size) { args[it].toString() }).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }

internal fun values(vararg pairs: Pair<String, Any?>) = ContentValues().apply {
    for ((k, v) in pairs) when (v) {
        null -> putNull(k)
        is String -> put(k, v)
        is Long -> put(k, v)
        is Int -> put(k, v)
        is Double -> put(k, v)
        is Boolean -> put(k, if (v) 1 else 0)
        is ByteArray -> put(k, v)
        else -> error("tipo no previsto en $k")
    }
}
