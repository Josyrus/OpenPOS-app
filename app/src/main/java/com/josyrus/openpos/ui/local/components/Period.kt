package com.josyrus.openpos.ui.local.components

import androidx.annotation.StringRes
import com.josyrus.openpos.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Periodo para historiales y estadísticas; [from] y [to] en aaaa-mm-dd, incluidos. */
enum class Period(@param:StringRes val label: Int, private val days: Int) {
    Today(R.string.period_today, 0), Week(R.string.period_week, 6), Month(R.string.period_month, 29), All(R.string.period_all, 36500);

    val from get() = day(-days)
    val to get() = day(0)

    companion object {
        fun day(offset: Int): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().apply { add(Calendar.DATE, offset) }.time)
    }
}
