package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import kotlinx.coroutines.flow.Flow

interface LearnedWordsRepository {
    fun observeAll(): Flow<List<LearnedWord>>
    suspend fun refresh()
    suspend fun saveWord(wordId: String)
    suspend fun unsaveWord(wordId: String)
}
