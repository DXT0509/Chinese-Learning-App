package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.CheckInDay
import com.example.chineselearningapp.domain.model.CheckInResult
import kotlinx.coroutines.flow.Flow

interface CheckInRepository {
    fun observeWeek(): Flow<List<CheckInDay>>
    suspend fun checkInToday(): CheckInResult
}
