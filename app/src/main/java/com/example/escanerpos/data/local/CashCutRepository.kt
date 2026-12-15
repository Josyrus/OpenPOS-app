package com.example.escanerpos.data.local

import android.content.ContentValues
import com.example.escanerpos.domain.model.CutRecord
import com.example.escanerpos.domain.model.CutSummary
import com.example.escanerpos.domain.model.LocalUser

/** Corte de caja: lo vendido desde el corte anterior, y el historial de cortes. */
class CashCutRepository(private val db: PosDatabase) {
    fun pending(): CutSummary {
        val r = db.readableDatabase
        val from = r.rawQuery("SELECT COALESCE(MAX(last_sale_id), 0) FROM cash_cuts", null).use { it.moveToFirst(); it.getLong(0) }
        return r.rawQuery("SELECT COUNT(*), COALESCE(SUM(total_cents), 0), COALESCE(MAX(id), ?) FROM sales WHERE id > ?",
            arrayOf(from.toString(), from.toString())).use { it.moveToFirst(); CutSummary(it.getInt(0), it.getLong(1), it.getLong(2)) }
    }

    fun save(user: LocalUser, summary: CutSummary, countedCents: Long) {
        db.writableDatabase.insertOrThrow("cash_cuts", null, ContentValues().apply {
            put("ts", db.now()); put("user_id", user.id); put("last_sale_id", summary.lastSaleId); put("sales_count", summary.salesCount)
            put("expected_cents", summary.expectedCents); put("counted_cents", countedCents)
        })
    }

    fun history(): List<CutRecord> = db.readableDatabase.rawQuery(
        "SELECT c.ts, u.full_name, c.expected_cents, c.counted_cents, c.sales_count FROM cash_cuts c JOIN users u ON u.id = c.user_id " +
            "ORDER BY c.id DESC LIMIT 30", null).use {
        buildList { while (it.moveToNext()) add(CutRecord(it.getString(0), it.getString(1), it.getLong(2), it.getLong(3), it.getInt(4))) }
    }
}
