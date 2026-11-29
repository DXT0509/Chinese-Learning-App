package com.example.chineselearningapp.domain.model

data class StreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastActiveDate: LocalDate? = null,
)

data class StreakDisplay(
    val count: Int,
    val isActiveToday: Boolean,
    val activeDaysCount: Int = 0,
)

data class StreakIncrementEvent(
    val oldStreak: Int,
    val newStreak: Int,
)
