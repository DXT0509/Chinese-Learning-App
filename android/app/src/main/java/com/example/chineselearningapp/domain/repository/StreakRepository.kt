package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.model.StreakIncrementEvent
import com.example.chineselearningapp.domain.model.StreakState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface StreakRepository {
    val incrementEvents: Flow<StreakIncrementEvent> get() = emptyFlow()
    fun observeDisplay(): Flow<StreakDisplay>
    fun observeState(): Flow<StreakState>
    suspend fun recordActivity()
}
