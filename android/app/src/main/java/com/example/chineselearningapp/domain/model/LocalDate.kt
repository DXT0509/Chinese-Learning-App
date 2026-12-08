package com.example.chineselearningapp.domain.model

/**
 * Pure-Kotlin calendar date (year, month 1..12, dayOfMonth 1..31) without java.time API-26+ dependency.
 */
data class LocalDate(
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
) : Comparable<LocalDate> {

    init {
        require(month in 1..12) { "Invalid month: $month" }
        val maxDay = daysInMonth(year, month)
        require(dayOfMonth in 1..maxDay) { "Invalid dayOfMonth: $dayOfMonth for $year-$month" }
    }

    /** ISO-8601 day of week: 1 = Monday .. 7 = Sunday. */
    val dayOfWeek: Int
        get() = ((toEpochDay() + 3L).mod(7L) + 1L).toInt()

    override fun compareTo(other: LocalDate): Int =
        compareValuesBy(this, other, LocalDate::year, LocalDate::month, LocalDate::dayOfMonth)

    fun plusDays(days: Int): LocalDate = fromEpochDay(toEpochDay() + days)

    fun minusDays(days: Int): LocalDate = plusDays(-days)

    fun toEpochDay(): Long {
        val y = year.toLong() - if (month <= 2) 1L else 0L
        val era = (if (y >= 0L) y else y - 399L) / 400L
        val yoe = y - era * 400L
        val doy = (153L * (month + if (month > 2) -3 else 9) + 2L) / 5L + dayOfMonth - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }

    fun toIsoString(): String {
        val y = year.toString().padStart(4, '0')
        val m = month.toString().padStart(2, '0')
        val d = dayOfMonth.toString().padStart(2, '0')
        return "$y-$m-$d"
    }

    companion object {
        fun fromEpochDay(epochDay: Long): LocalDate {
            val z = epochDay + 719468L
            val era = (if (z >= 0L) z else z - 146096L) / 146097L
            val doe = z - era * 146097L
            val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
            val y = yoe + era * 400L
            val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
            val mp = (5L * doy + 2L) / 153L
            val d = doy - (153L * mp + 2L) / 5L + 1L
            val m = mp + if (mp < 10L) 3L else -9L
            val actualYear = y + if (m <= 2L) 1L else 0L
            return LocalDate(actualYear.toInt(), m.toInt(), d.toInt())
        }

        fun parse(iso: String): LocalDate {
            val parts = iso.split('-')
            require(parts.size == 3) { "Invalid ISO date: $iso" }
            return LocalDate(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        }

        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> throw IllegalArgumentException("Invalid month: $month")
        }
    }
}

fun interface LocalDateProvider {
    fun today(): LocalDate
}

fun interface TimeProvider {
    fun nowMillis(): Long
}

val LocalDate.yearMonth: YearMonth
    get() = YearMonth(year, month)

data class YearMonth(
    val year: Int,
    val month: Int,
) : Comparable<YearMonth> {
    init {
        require(month in 1..12) { "Invalid month: $month" }
    }

    override fun compareTo(other: YearMonth): Int =
        compareValuesBy(this, other, YearMonth::year, YearMonth::month)

    fun lengthOfMonth(): Int = LocalDate.daysInMonth(year, month)

    fun atDay(dayOfMonth: Int): LocalDate = LocalDate(year, month, dayOfMonth)

    fun plusMonths(monthsToAdd: Int): YearMonth {
        if (monthsToAdd == 0) return this
        val totalMonths = year * 12 + (month - 1) + monthsToAdd
        val newYear = totalMonths.floorDiv(12)
        val newMonth = totalMonths.mod(12) + 1
        return YearMonth(newYear, newMonth)
    }

    fun minusMonths(monthsToSubtract: Int): YearMonth = plusMonths(-monthsToSubtract)
}
