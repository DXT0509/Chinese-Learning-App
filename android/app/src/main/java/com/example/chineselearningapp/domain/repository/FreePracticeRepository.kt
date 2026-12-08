package com.example.chineselearningapp.domain.repository

import com.example.chineselearningapp.domain.model.FreePracticeCountOption
import com.example.chineselearningapp.domain.model.FreePracticeFilter
import com.example.chineselearningapp.domain.model.PoolResult
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import kotlin.random.Random

interface FreePracticeRepository {
    fun pool(filter: FreePracticeFilter): PoolResult

    fun selectWords(
        pool: List<LearnedWord>,
        countOption: FreePracticeCountOption,
        random: Random = Random.Default
    ): List<LearnedWord>
}
