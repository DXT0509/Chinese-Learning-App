package com.example.chineselearningapp.domain.model

object CheckInConfig {
    const val CHECK_IN_GOLD = 200
}

enum class CheckInDayState {
    CHECKED,
    MISSED,
    TODAY_AVAILABLE,
    TODAY_DONE,
    FUTURE,
}

data class CheckInDay(
    val date: LocalDate,
    val state: CheckInDayState,
)

sealed interface CheckInResult {
    data class CheckedIn(val date: LocalDate, val goldAwarded: Int) : CheckInResult
    data class AlreadyCheckedIn(val date: LocalDate) : CheckInResult
    data class RejectedClockRollback(val today: LocalDate, val latestCheckIn: LocalDate) : CheckInResult
}

enum class CalendarDayState {
    CHECKED,
    MISSED,
    TODAY_AVAILABLE,
    TODAY_DONE,
    FUTURE,
    BEFORE_ACCOUNT,
}

data class CalendarDay(
    val date: LocalDate,
    val state: CalendarDayState,
)

fun buildCalendarDays(
    yearMonth: YearMonth,
    today: LocalDate,
    accountCreatedDate: LocalDate?,
    checkedDates: Set<LocalDate>,
): List<CalendarDay> {
    val totalDays = yearMonth.lengthOfMonth()
    return (1..totalDays).map { day ->
        val date = yearMonth.atDay(day)
        val state = when {
            accountCreatedDate != null && date < accountCreatedDate -> CalendarDayState.BEFORE_ACCOUNT
            date < today -> if (date in checkedDates) CalendarDayState.CHECKED else CalendarDayState.MISSED
            date == today -> if (date in checkedDates) CalendarDayState.TODAY_DONE else CalendarDayState.TODAY_AVAILABLE
            else -> CalendarDayState.FUTURE
        }
        CalendarDay(date = date, state = state)
    }
}
