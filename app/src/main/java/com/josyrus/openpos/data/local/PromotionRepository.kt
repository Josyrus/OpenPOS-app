package com.josyrus.openpos.data.local

import com.josyrus.openpos.R
import com.josyrus.openpos.domain.Promotion
import com.josyrus.openpos.domain.Voucher
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.i18n.AppStrings

/** Promociones automáticas y vales de despensa. */
class PromotionRepository(private val db: PosDatabase, private val strings: AppStrings) {
    private fun read(where: String, vararg args: Any) = db.query(
        "SELECT id, name, product_id, category, kind, percent, buy, pay, start_date, end_date FROM promotions $where ORDER BY id DESC", *args) {
        Promotion(it.getLong(0), it.getString(1), it.getLong(2), it.getString(3), it.getString(4), it.getDouble(5), it.getInt(6), it.getInt(7),
            it.getString(8), it.getString(9))
    }
    fun all() = read("")
    fun activeToday() = db.now().take(10).let { read("WHERE start_date <= ? AND end_date >= ?", it, it) }

    /** false si algún dato no es válido. */
    fun save(p: Promotion): Boolean {
        if (!p.valid) return false
        val nxm = p.kind == Promotion.NXM
        val v = values("name" to p.name.trim(), "product_id" to p.productId.takeIf { it > 0 }, "category" to p.category, "kind" to p.kind,
            "percent" to if (nxm) 0.0 else p.percent, "buy" to if (nxm) p.buy else 0, "pay" to if (nxm) p.pay else 0,
            "start_date" to p.start, "end_date" to p.end)
        if (p.id == 0L) db.writableDatabase.insertOrThrow("promotions", null, v)
        else db.writableDatabase.update("promotions", v, "id = ?", arrayOf(p.id.toString()))
        return true
    }

    fun delete(p: Promotion, by: LocalUser) = db.transaction { w ->
        w.delete("promotions", "id = ?", arrayOf(p.id.toString()))
        db.logDeletion(w, strings(R.string.promotions_one), p.name, by)
    }

    private fun readVouchers(where: String, vararg args: Any) = db.query("SELECT id, code, percent, value, stackable, created, used FROM vouchers $where", *args) {
        Voucher(it.getLong(0), it.getString(1), it.getInt(2) == 1, it.getLong(3), it.getInt(4) == 1, it.getString(5), it.getString(6))
    }
    fun vouchers() = readVouchers("ORDER BY id DESC LIMIT 500")
    fun voucher(code: String) = readVouchers("WHERE code = ?", code.trim().uppercase()).firstOrNull()

    /** Todos o ninguno. [value]: centavos, o centésimas de %. */
    fun createVouchers(count: Int, percent: Boolean, value: Long, stackable: Boolean): List<Voucher> {
        require(count in 1..500 && value > 0 && (!percent || value <= 10_000))
        return db.transaction { w ->
            List(count) {
                val v = Voucher(0, Voucher.newCode(), percent, value, stackable, db.now(), "")
                v.copy(id = w.insertOrThrow("vouchers", null, values("code" to v.code, "percent" to percent, "value" to value, "stackable" to stackable, "created" to v.created)))
            }
        }
    }
}
