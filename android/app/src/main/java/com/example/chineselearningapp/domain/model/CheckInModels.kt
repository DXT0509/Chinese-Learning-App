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
