package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.GoldReason
import com.example.chineselearningapp.domain.model.GoldTransaction
import kotlinx.coroutines.flow.Flow

interface GoldRepository {
    fun observeBalance(): Flow<Int>
    fun observeTransactions(): Flow<List<GoldTransaction>>
    suspend fun addGold(amount: Int, reason: GoldReason)
    suspend fun spendGold(amount: Int, reason: GoldReason): Boolean
}
