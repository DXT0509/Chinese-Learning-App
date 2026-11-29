package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.MascotCharacter
import kotlinx.coroutines.flow.Flow

interface MascotRepository {
    val current: Flow<MascotCharacter>
    suspend fun select(character: MascotCharacter)
    suspend fun syncFromAccount(character: MascotCharacter)
    suspend fun flushPendingSync(): Boolean
    suspend fun clearLocal()
}
