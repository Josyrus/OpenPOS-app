package com.josyrus.openpos.data.local

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/** Configuración de la tienda del teléfono: nombre, tema, impresoras, logo… (tabla settings, clave → valor). */
class SettingsRepository(private val db: PosDatabase, private val strings: AppStrings) {
    fun get(key: String, default: String = ""): String =
        db.readableDatabase.rawQuery("SELECT value FROM settings WHERE key = ?", arrayOf(key)).use { if (it.moveToFirst()) it.getString(0) else default }

    fun set(key: String, value: String) {
        db.writableDatabase.insertWithOnConflict("settings", null, ContentValues().apply { put("key", key); put("value", value) },
            SQLiteDatabase.CONFLICT_REPLACE)
    }

    val storeName get() = get("store_name", strings(R.string.store_my_store))
}
