package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.CalendarDay
import com.example.chineselearningapp.domain.model.CheckInDay
import com.example.chineselearningapp.domain.model.CheckInResult
import com.example.chineselearningapp.domain.model.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

interface CheckInRepository {
    val earliestMonth: Flow<YearMonth> get() = emptyFlow()
    fun observeWeek(): Flow<List<CheckInDay>>
    fun observeMonth(yearMonth: YearMonth): Flow<List<CalendarDay>> = emptyFlow()
    fun goldReceivedInMonth(yearMonth: YearMonth): Flow<Int> = flowOf(0)
    suspend fun refreshMonth(yearMonth: YearMonth) {}
    suspend fun checkInToday(): CheckInResult
}
