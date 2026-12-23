package com.josyrus.openpos.data.local

import android.database.sqlite.SQLiteConstraintException
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.customerProblem
import com.josyrus.openpos.domain.model.Customer
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.i18n.AppStrings

/** Clientes de la tienda del teléfono. */
class CustomerRepository(private val db: PosDatabase, private val strings: AppStrings) {
    private fun read(where: String, vararg args: Any) = db.query(
        "SELECT id, number, name, phone, email, rfc, discount FROM customers $where", *args) {
        Customer(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4), it.getString(5), it.getDouble(6))
    }

    fun search(text: String = "") = "%${text.trim().lowercase()}%".let {
        read("WHERE lower(name) LIKE ? OR phone LIKE ? OR number LIKE ? ORDER BY lower(name) LIMIT 300", it, it, it)
    }
    fun find(id: Long) = read("WHERE id = ?", id).firstOrNull()
    fun byNumber(number: String) = read("WHERE number = ?", number.trim()).firstOrNull()

    /** null si se guardó. Sin número se le asignan los segundos UNIX del alta, como en el POS. */
    fun save(c: Customer): String? {
        val clean = c.copy(number = c.number.trim().ifEmpty { newNumber() }, name = c.name.trim(), phone = c.phone.trim(),
            email = c.email.trim(), rfc = c.rfc.trim().uppercase())
        customerProblem(clean)?.let { return strings(it) }
        val v = values("number" to clean.number, "name" to clean.name, "phone" to clean.phone, "email" to clean.email, "rfc" to clean.rfc, "discount" to clean.discount)
        return try {
            if (c.id == 0L) db.writableDatabase.insertOrThrow("customers", null, v)
            else db.writableDatabase.update("customers", v, "id = ?", arrayOf(c.id.toString()))
            null
        } catch (e: SQLiteConstraintException) { strings(R.string.customers_number_taken, clean.number) }
    }

    private fun newNumber(): String {
        var n = System.currentTimeMillis() / 1000
        while (byNumber(n.toString()) != null) n++
        return n.toString()
    }

    /** En Registros queda su número, no su nombre: pidió que se borraran sus datos. */
    fun delete(c: Customer, by: LocalUser) = db.transaction { w ->
        w.delete("customers", "id = ?", arrayOf(c.id.toString()))
        db.logDeletion(w, strings(R.string.customers_one), c.number, by)
    }
}
