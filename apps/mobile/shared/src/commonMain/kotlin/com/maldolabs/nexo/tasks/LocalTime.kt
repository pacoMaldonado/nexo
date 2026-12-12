package com.maldolabs.nexo.tasks

/** The device's offset from UTC at an instant, in milliseconds (DST aware on the platform side). */
fun interface ZoneOffsets { fun offsetAt(utcMillis: Long): Long }

/** A local calendar day. */
data class LocalDay(val year: Int, val month: Int, val day: Int) : Comparable<LocalDay> {
    val epochDay: Long get() = epochDayOf(year, month, day)
    /** 0 = Monday … 6 = Sunday. */
    val weekday: Int get() = Math.floorMod(epochDay + 3, 7L).toInt()
    fun plusDays(days: Int) = fromEpochDay(epochDay + days)
    override fun compareTo(other: LocalDay) = epochDay.compareTo(other.epochDay)

    companion object {
        fun fromEpochDay(epochDay: Long): LocalDay {
            // Howard Hinnant's civil_from_days.
            val z = epochDay + 719468
            val era = Math.floorDiv(z, 146097L)
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
            return LocalDay((yoe + era * 400 + if (m <= 2) 1 else 0).toInt(), m, d)
        }
        fun epochDayOf(year: Int, month: Int, day: Int): Long {
            val y = (if (month <= 2) year - 1 else year).toLong()
            val era = Math.floorDiv(y, 400L)
            val yoe = y - era * 400
            val mp = (month + 9) % 12
            val doy = (153 * mp + 2) / 5 + day - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return era * 146097 + doe - 719468
        }
        fun daysIn(year: Int, month: Int): Int = when (month) {
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}

/** Local day and minute-of-day conversions for one time zone. */
class LocalClock(private val zone: ZoneOffsets) {
    fun day(utc: Long): LocalDay = LocalDay.fromEpochDay(Math.floorDiv(utc + zone.offsetAt(utc), DAY))
    fun minuteOfDay(utc: Long): Int = (Math.floorMod(utc + zone.offsetAt(utc), DAY) / MINUTE).toInt()

    /** The instant of [minute] on local [day]; the offset is looked up twice so DST edges land on the right side. */
    fun at(day: LocalDay, minute: Int): Long {
        val local = day.epochDay * DAY + minute * MINUTE
        val guess = local - zone.offsetAt(local)
        return local - zone.offsetAt(guess)
    }
    fun startOf(day: LocalDay) = at(day, 0)

    companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
    }
}

private object Math {
    fun floorDiv(a: Long, b: Long): Long { val q = a / b; return if ((a % b != 0L) && ((a xor b) < 0)) q - 1 else q }
    fun floorMod(a: Long, b: Long): Long = a - floorDiv(a, b) * b
}
