package com.josyrus.openpos.data.local

import com.josyrus.openpos.domain.DishStat
import com.josyrus.openpos.domain.TableUsage
import com.josyrus.openpos.domain.WaiterRating
import com.josyrus.openpos.domain.WaiterStat
import com.josyrus.openpos.domain.model.Perm
import com.josyrus.openpos.domain.scoreWaiters

/** Estadísticas del restaurante entre dos fechas (aaaa-mm-dd, incluidas). */
class StatsRepository(private val db: PosDatabase, private val users: UserRepository) {
    private fun end(to: String) = "$to 23:59:59"

    fun tableUsage(from: String, to: String): List<TableUsage> = db.query(
        """SELECT t.name, COUNT(s.id), COALESCE(SUM(s.guests), 0) FROM dining_tables t LEFT JOIN table_sessions s
           ON s.table_id = t.id AND s.opened >= ? AND s.opened <= ? WHERE t.removed = 0 GROUP BY t.id ORDER BY t.id""", from, end(to)) {
        TableUsage(it.getString(0), it.getInt(1), it.getInt(2))
    }

    fun topDishes(from: String, to: String): List<DishStat> = db.query(
        """SELECT i.title, SUM(i.qty), SUM(CAST(i.qty AS INTEGER) * i.price_cents) FROM table_items i JOIN table_sessions s ON s.id = i.session_id
           WHERE s.opened >= ? AND s.opened <= ? GROUP BY i.title ORDER BY 2 DESC, 3 DESC LIMIT 10""", from, end(to)) {
        DishStat(it.getString(0), it.getDouble(1), it.getLong(2))
    }

    /** Meseros activos aunque no hayan atendido, y quien haya atendido en el periodo. */
    fun waiters(from: String, to: String): List<WaiterStat> {
        val sessions = db.query("""SELECT user_id, SUM(CASE WHEN merged_into IS NULL THEN 1 ELSE 0 END), SUM(guests) FROM table_sessions
            WHERE opened >= ? AND opened <= ? GROUP BY user_id""", from, end(to)) { it.getLong(0) to (it.getInt(1) to it.getInt(2)) }.toMap()
        val rated = db.query("SELECT waiter_id, COUNT(*), AVG(stars) FROM waiter_ratings WHERE created >= ? AND created <= ? GROUP BY waiter_id", from, end(to)) {
            it.getLong(0) to (it.getInt(1) to it.getDouble(2))
        }.toMap()
        return scoreWaiters(users.users().filter { it.id in sessions || it.id in rated || (it.active && !it.role.isAdmin && it.role.has(Perm.TABLES)) }.map { u ->
            WaiterStat(u.fullName, sessions[u.id]?.first ?: 0, sessions[u.id]?.second ?: 0, rated[u.id]?.first ?: 0, rated[u.id]?.second ?: 0.0)
        })
    }

    fun ratings(from: String, to: String): List<WaiterRating> = db.query(
        """SELECT u.full_name, r.stars, r.comment, r.created FROM waiter_ratings r JOIN users u ON u.id = r.waiter_id
           WHERE r.created >= ? AND r.created <= ? ORDER BY r.id DESC LIMIT 200""", from, end(to)) {
        WaiterRating(it.getString(0), it.getInt(1), it.getString(2), it.getString(3))
    }
}
