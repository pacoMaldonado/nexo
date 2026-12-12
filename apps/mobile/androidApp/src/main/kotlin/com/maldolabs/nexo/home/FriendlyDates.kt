package com.maldolabs.nexo.home

import android.content.Context
import android.text.format.DateUtils
import com.allient.folio.R
import java.util.Calendar

/** Short dates for library cards: "Today, 10:05", "Yesterday, 18:30", "12 Dec" or "12 Dec 2025". Display only. */
object FriendlyDates {
    fun format(context: Context, time: Long, now: Long = System.currentTimeMillis()): String {
        if (time <= 0) return ""
        val clock = DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_TIME)
        return when (daysBetween(time, now)) {
            0 -> context.getString(R.string.nexo_date_today, clock)
            1 -> context.getString(R.string.nexo_date_yesterday, clock)
            else -> {
                val sameYear = year(time) == year(now)
                DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or
                    if (sameYear) DateUtils.FORMAT_NO_YEAR else DateUtils.FORMAT_SHOW_YEAR)
            }
        }
    }

    private fun startOfDay(time: Long): Long = Calendar.getInstance().apply {
        timeInMillis = time; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun daysBetween(time: Long, now: Long): Int = Math.round((startOfDay(now) - startOfDay(time)) / 86_400_000.0).toInt()

    private fun year(time: Long): Int = Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.YEAR)
}
