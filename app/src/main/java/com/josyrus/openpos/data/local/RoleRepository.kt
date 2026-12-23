package com.josyrus.openpos.data.local

import android.content.ContentValues
import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.model.Role
import com.josyrus.openpos.i18n.AppStrings

/** Roles personalizados de la tienda del teléfono (solo el administrador los edita). */
class RoleRepository(private val db: PosDatabase, private val strings: AppStrings) {
    fun roles(): List<Role> = db.readableDatabase.rawQuery("SELECT id, name, permissions FROM roles ORDER BY name", null).use {
        buildList { while (it.moveToNext()) add(Role.of(it.getLong(0), it.getString(1), it.getString(2))) }
    }

    /** null si se guardó; si no, el mensaje. id 0 = nuevo. */
    fun save(id: Long, name: String, perms: Long, locked: Long): String? {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || clean.length > 40) return strings(R.string.roles_name_invalid)
        if (clean.equals(strings(R.string.role_admin), true) || clean.equals("Administrador", true)) return strings(R.string.roles_name_admin)
        if (roles().any { it.id != id && it.name.equals(clean, true) }) return strings(R.string.roles_name_taken)
        if (perms == 0L) return strings(R.string.roles_pick_one)
        val v = ContentValues().apply { put("name", clean); put("permissions", Perm.toText(perms, locked)) }
        if (id == 0L) db.writableDatabase.insertOrThrow("roles", null, v)
        else db.writableDatabase.update("roles", v, "id = ?", arrayOf(id.toString()))
        return null
    }

    fun usersWith(id: Long) = db.readableDatabase.rawQuery("SELECT COUNT(*) FROM users WHERE role_id = ?", arrayOf(id.toString()))
        .use { it.moveToFirst(); it.getInt(0) }

    /** null si se borró; nadie se queda sin rol. */
    fun delete(id: Long): String? {
        val n = usersWith(id)
        if (n > 0) return strings(R.string.roles_in_use, n.toString())
        db.writableDatabase.delete("roles", "id = ?", arrayOf(id.toString()))
        return null
    }
}
