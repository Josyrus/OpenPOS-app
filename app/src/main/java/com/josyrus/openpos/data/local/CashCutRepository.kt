package com.josyrus.openpos.data.local

import com.josyrus.openpos.domain.model.CashMovement
import com.josyrus.openpos.domain.model.CutRecord
import com.josyrus.openpos.domain.model.CutSummary
import com.josyrus.openpos.domain.model.LocalUser

/** La caja de cada usuario: apertura, entradas, salidas y corte, como en el POS. */
class CashCutRepository(private val db: PosDatabase) {
    private class Last(val ts: String, val saleId: Long, val movementId: Long)

    // Los cortes de antes de la versión 7 (all_users) cerraban lo de todos.
    private fun last(user: LocalUser): Last? = db.query(
        "SELECT ts, last_sale_id, last_movement_id FROM cash_cuts WHERE user_id = ? OR all_users = 1 ORDER BY id DESC LIMIT 1", user.id) {
        Last(it.getString(0), it.getLong(1), it.getLong(2))
    }.firstOrNull()

    /** Tras un corte la caja queda cerrada hasta abrirla contando el dinero. Sin cortes propios, está abierta. */
    fun isOpen(user: LocalUser): Boolean = db.query("""SELECT NOT EXISTS (SELECT 1 FROM cash_cuts WHERE user_id = ? AND all_users = 0)
        OR EXISTS (SELECT 1 FROM cash_movements WHERE user_id = ? AND kind = 'apertura'
            AND id > (SELECT MAX(last_movement_id) FROM cash_cuts WHERE user_id = ? AND all_users = 0))""", user.id, user.id, user.id) { it.getInt(0) == 1 }.single()

    fun move(user: LocalUser, kind: String, cents: Long, reason: String) {
        require(kind in setOf("apertura", "entrada", "salida") && cents >= 0)
        db.writableDatabase.insertOrThrow("cash_movements", null, values("ts" to db.now(), "user_id" to user.id, "kind" to kind, "cents" to cents, "reason" to reason.trim()))
    }

    /** Desde el corte anterior ("" si nunca ha hecho uno: todo lo suyo). Por número y no por hora: no falla si cambia el reloj. */
    fun pending(user: LocalUser): CutSummary {
        val cut = last(user)
        val m = db.query("SELECT kind, SUM(cents) FROM cash_movements WHERE user_id = ? AND id > ? GROUP BY kind", user.id, cut?.movementId ?: 0) { it.getString(0) to it.getLong(1) }.toMap()
        val lastMovement = db.query("SELECT COALESCE(MAX(id), 0) FROM cash_movements") { it.getLong(0) }.single()
        val lastSale = db.query("SELECT COALESCE(MAX(id), 0) FROM sales") { it.getLong(0) }.single()
        return db.query("""SELECT COUNT(*), COALESCE(SUM(total_cents - card_cents - transfer_cents - vale_cents), 0), COALESCE(SUM(card_cents), 0),
            COALESCE(SUM(transfer_cents), 0), COALESCE(SUM(vale_cents), 0) FROM sales WHERE user_id = ? AND id > ?""", user.id, cut?.saleId ?: 0) {
            CutSummary(cut?.ts ?: "", it.getInt(0), m["apertura"] ?: 0, it.getLong(1), m["entrada"] ?: 0, m["salida"] ?: 0, it.getLong(2), it.getLong(3), it.getLong(4),
                lastSale, lastMovement)
        }.single()
    }

    fun save(user: LocalUser, s: CutSummary, countedCents: Long, notes: String) {
        db.writableDatabase.insertOrThrow("cash_cuts", null, values("ts" to db.now(), "user_id" to user.id, "last_sale_id" to s.lastSaleId,
            "last_movement_id" to s.lastMovementId, "sales_count" to s.salesCount, "expected_cents" to s.expectedCents, "counted_cents" to countedCents,
            "card_cents" to s.cardCents, "transfer_cents" to s.transferCents, "vale_cents" to s.valeCents, "notes" to notes.trim()))
    }

    /** [user] null = los de todos (Registros). */
    fun history(user: LocalUser? = null): List<CutRecord> = db.query(
        """SELECT c.ts, u.full_name, c.expected_cents, c.counted_cents, c.sales_count, c.card_cents, c.transfer_cents, c.vale_cents, c.notes
           FROM cash_cuts c JOIN users u ON u.id = c.user_id ${if (user == null) "" else "WHERE c.user_id = ${user.id}"} ORDER BY c.id DESC LIMIT 200""") {
        CutRecord(it.getString(0), it.getString(1), it.getLong(2), it.getLong(3), it.getInt(4), it.getLong(5), it.getLong(6), it.getLong(7), it.getString(8))
    }

    fun movements(): List<CashMovement> = db.query(
        "SELECT m.ts, u.full_name, m.kind, m.cents, m.reason FROM cash_movements m JOIN users u ON u.id = m.user_id ORDER BY m.id DESC LIMIT 200") {
        CashMovement(it.getString(0), it.getString(1), it.getString(2), it.getLong(3), it.getString(4))
    }
}
