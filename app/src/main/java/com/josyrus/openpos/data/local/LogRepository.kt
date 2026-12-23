package com.josyrus.openpos.data.local

import com.josyrus.openpos.domain.formatQty
import com.josyrus.openpos.domain.model.LocalUser

/** Un renglón de Registros: cuándo, qué, y quién. */
data class LogEntry(val date: String, val title: String, val detail: String)

/** Autorizaciones, borrados y entradas de inventario. Lo demás de Registros sale de sus propias tablas. */
class LogRepository(private val db: PosDatabase) {
    fun authorized(action: String, user: LocalUser, authorizer: LocalUser) {
        db.writableDatabase.insertOrThrow("authorizations", null, values("ts" to db.now(), "action" to action, "user_name" to user.fullName, "authorizer" to authorizer.fullName))
    }
    fun authorizations() = db.query("SELECT ts, action, user_name, authorizer FROM authorizations ORDER BY id DESC LIMIT 200") {
        LogEntry(it.getString(0), it.getString(1), "${it.getString(2)} ← ${it.getString(3)}")
    }
    fun deletions() = db.query("SELECT ts, what, detail, user_name FROM deletions ORDER BY id DESC LIMIT 200") {
        LogEntry(it.getString(0), "${it.getString(1)}: ${it.getString(2)}", it.getString(3))
    }
    fun stockEntries() = db.query("SELECT ts, title, qty, by_weight, user_name FROM stock_entries ORDER BY id DESC LIMIT 200") {
        LogEntry(it.getString(0), it.getString(1), "+${formatQty(it.getDouble(2))}${if (it.getInt(3) == 1) " kg" else ""} · ${it.getString(4)}")
    }
}
