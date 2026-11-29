package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.LevelState
import com.example.chineselearningapp.domain.model.LevelUpResult
import kotlinx.coroutines.flow.Flow

interface LevelRepository {
    fun observeLevel(): Flow<LevelState>
    suspend fun addXp(amount: Int, sessionId: String): LevelUpResult
}
