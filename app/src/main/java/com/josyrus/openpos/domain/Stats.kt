package com.josyrus.openpos.domain

data class DishStat(val title: String, val qty: Double, val cents: Long)
data class TableUsage(val name: String, val visits: Int, val guests: Int)
data class WaiterStat(val name: String, val tables: Int, val guests: Int, val ratings: Int, val avgStars: Double, val score: Double = 0.0)
data class WaiterRating(val waiter: String, val stars: Int, val comment: String, val date: String)

/**
 * Puntaje 0-100: mitad estrellas, mitad mesas y clientes contra quien más atendió. Con pocas calificaciones las estrellas
 * cuentan como 3: una sola de 5 no le gana a muchas de 4.8 (RestaurantRepository::scoreWaiters).
 */
fun scoreWaiters(waiters: List<WaiterStat>): List<WaiterStat> {
    val tables = waiters.maxOfOrNull { it.tables } ?: 0
    val guests = waiters.maxOfOrNull { it.guests } ?: 0
    return waiters.map { w ->
        val stars = (5 * 3 + w.avgStars * w.ratings) / (5 + w.ratings)
        w.copy(score = 100 * (0.5 * stars / 5 + (if (tables > 0) 0.25 * w.tables / tables else 0.0) + if (guests > 0) 0.25 * w.guests / guests else 0.0))
    }.sortedByDescending { it.score }
}
