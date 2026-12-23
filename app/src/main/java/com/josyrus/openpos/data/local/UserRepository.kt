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

    private val select = "SELECT u.id, u.username, u.full_name, u.role, u.active, r.id, r.name, r.permissions, u.password " +
        "FROM users u LEFT JOIN roles r ON r.id = u.role_id"

    private fun user(c: Cursor) = LocalUser(c.getLong(0), c.getString(1), c.getString(2),
        if (c.getString(3) == ADMIN) Role.Admin
        else if (c.isNull(5)) Role(0, "", 0) // sin rol: no puede nada
        else Role.of(c.getLong(5), c.getString(6), c.getString(7)), c.getInt(4) == 1)

    fun users(): List<LocalUser> = db.readableDatabase.rawQuery("$select ORDER BY u.active DESC, u.full_name", null).use {
        buildList { while (it.moveToNext()) add(user(it)) }
    }

    /** El usuario activo con ese id, o null (se borró o desactivó). */
    fun activeUser(id: Long): LocalUser? = users().firstOrNull { it.id == id && it.active }

    /** Usuario activo con esa contraseña, o null. */
    fun login(username: String, password: String): LocalUser? = db.readableDatabase.rawQuery(
        "$select WHERE u.username = ? AND u.active = 1", arrayOf(username.trim())).use {
        if (it.moveToFirst() && Passwords.verify(password, it.getString(8))) user(it) else null
    }

    /** null si salió bien; si no, el mensaje para mostrar. [password] vacía al editar = no cambiarla. */
    fun save(id: Long, username: String, fullName: String, role: Role, active: Boolean, password: String): String? {
        val v = ContentValues().apply {
            put("username", username.trim()); put("full_name", fullName.trim()); put("active", if (active) 1 else 0)
            put("role", if (role.isAdmin) ADMIN else role.name)
            if (role.isAdmin) putNull("role_id") else put("role_id", role.id)
            if (password.isNotEmpty()) put("password", Passwords.hash(password))
        }
        return try {
            if (id == 0L) db.writableDatabase.insertOrThrow("users", null, v)
            else db.writableDatabase.update("users", v, "id = ?", arrayOf(id.toString()))
            null
        } catch (e: SQLiteConstraintException) { strings(R.string.users_username_exists, username.trim()) }
    }

    /** Como está guardada: solo para notar que cambió. */
    fun passwordHash(id: Long): String = db.query("SELECT password FROM users WHERE id = ?", id) { it.getString(0) }.firstOrNull().orEmpty()

    /** Foto del mesero, para el menú de clientes. */
    fun photo(id: Long): ByteArray? = db.readableDatabase.rawQuery("SELECT photo FROM users WHERE id = ?", arrayOf(id.toString()))
        .use { if (it.moveToFirst() && !it.isNull(0)) it.getBlob(0) else null }
    fun setPhoto(id: Long, jpeg: ByteArray) {
        db.writableDatabase.update("users", ContentValues().apply { put("photo", jpeg) }, "id = ?", arrayOf(id.toString()))
    }

    /** Solo sin historial (ventas o cortes); si tiene, se desactiva en su lugar, igual que en la PC. Queda en Registros. */
    fun delete(user: LocalUser, by: LocalUser): String? = try {
        db.transaction { w ->
            w.delete("users", "id = ?", arrayOf(user.id.toString()))
            db.logDeletion(w, strings(R.string.logs_user), "${user.fullName} (${user.username})", by)
        }
        null
    } catch (e: SQLiteConstraintException) { strings(R.string.users_has_sales_cannot_delete) }

    private companion object { const val ADMIN = "Admin" } // users.role del administrador (no es un rol de la tabla)
}
