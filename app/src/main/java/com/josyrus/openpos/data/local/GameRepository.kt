package com.josyrus.openpos.data.local

import com.josyrus.openpos.R
import com.josyrus.openpos.domain.model.LocalUser
import com.josyrus.openpos.i18n.AppStrings

/** [kind]: "verdad", "reto" o "personaje" (con foto). */
data class GameItem(val id: Long, val kind: String, val text: String)

/** Lo propio de la tienda para los juegos del menú web: personajes con foto y frases de "Verdad o reto". */
class GameRepository(private val db: PosDatabase, private val strings: AppStrings) {
    fun characters() = db.query("SELECT id, name FROM game_characters ORDER BY name") { GameItem(it.getLong(0), CHARACTER, it.getString(1)) }
    fun photo(id: Long): ByteArray? = db.query("SELECT photo FROM game_characters WHERE id = ?", id) { it.getBlob(0) }.firstOrNull()
    fun prompts() = db.query("SELECT id, kind, text FROM game_prompts ORDER BY kind, id") { GameItem(it.getLong(0), it.getString(1), it.getString(2)) }

    /** false si está vacío, es muy largo o ya no caben más. */
    fun addCharacter(name: String, photo: ByteArray): Boolean {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.length !in 1..30 || characters().size >= MAX_CHARACTERS) return false
        return db.writableDatabase.insert("game_characters", null, values("name" to clean, "photo" to photo)) > 0
    }
    fun addPrompt(kind: String, text: String): Boolean {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.length !in 1..200 || prompts().count { it.kind == kind } >= MAX_PROMPTS) return false
        return db.writableDatabase.insert("game_prompts", null, values("kind" to kind, "text" to clean)) > 0
    }
    fun delete(item: GameItem, by: LocalUser) = db.transaction { w ->
        w.delete(if (item.kind == CHARACTER) "game_characters" else "game_prompts", "id = ?", arrayOf(item.id.toString()))
        db.logDeletion(w, strings(R.string.games_title), item.text, by)
    }

    companion object { const val CHARACTER = "personaje"; const val MAX_CHARACTERS = 48; const val MAX_PROMPTS = 100 }
}
