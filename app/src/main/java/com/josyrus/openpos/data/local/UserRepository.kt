package com.josyrus.openpos.data.local

import com.josyrus.openpos.i18n.AppStrings
import com.josyrus.openpos.R
import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import com.josyrus.openpos.domain.Passwords
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.domain.model.Role

/** Usuarios de la tienda del teléfono. */
class UserRepository(private val db: PosDatabase, private val strings: AppStrings) {
    fun hasUsers() = db.readableDatabase.rawQuery("SELECT 1 FROM users LIMIT 1", null).use { it.moveToFirst() }

    private fun user(c: Cursor) = LocalUser(c.getLong(0), c.getString(1), c.getString(2),
        runCatching { Role.valueOf(c.getString(3)) }.getOrDefault(Role.Vendedor), c.getInt(4) == 1)

    fun users(): List<LocalUser> = db.readableDatabase.rawQuery(
        "SELECT id, username, full_name, role, active FROM users ORDER BY active DESC, full_name", null).use {
        buildList { while (it.moveToNext()) add(user(it)) }
    }

    /** El usuario activo con ese id, o null (se borró o desactivó). */
    fun activeUser(id: Long): LocalUser? = users().firstOrNull { it.id == id && it.active }

    /** Usuario activo con esa contraseña, o null. */
    fun login(username: String, password: String): LocalUser? = db.readableDatabase.rawQuery(
        "SELECT id, username, full_name, role, active, password FROM users WHERE username = ? AND active = 1", arrayOf(username.trim())).use {
        if (it.moveToFirst() && Passwords.verify(password, it.getString(5))) user(it) else null
    }

    /** null si salió bien; si no, el mensaje para mostrar. [password] vacía al editar = no cambiarla. */
    fun save(id: Long, username: String, fullName: String, role: Role, active: Boolean, password: String): String? {
        val v = ContentValues().apply {
            put("username", username.trim()); put("full_name", fullName.trim()); put("role", role.name); put("active", if (active) 1 else 0)
            if (password.isNotEmpty()) put("password", Passwords.hash(password))
        }
        return try {
            if (id == 0L) db.writableDatabase.insertOrThrow("users", null, v)
            else db.writableDatabase.update("users", v, "id = ?", arrayOf(id.toString()))
            null
        } catch (e: SQLiteConstraintException) { strings(R.string.users_username_exists, username.trim()) }
    }

    /** Solo sin historial (ventas o cortes); si tiene, se desactiva en su lugar, igual que en la PC. */
    fun delete(id: Long): String? = try {
        db.writableDatabase.delete("users", "id = ?", arrayOf(id.toString()))
        null
    } catch (e: SQLiteConstraintException) { strings(R.string.users_has_sales_cannot_delete) }
}
