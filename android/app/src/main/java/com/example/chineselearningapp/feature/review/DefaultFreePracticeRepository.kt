package com.example.chineselearningapp.feature.review

import com.example.chineselearningapp.domain.model.FreePracticeCountOption
import com.example.chineselearningapp.domain.model.FreePracticeEmptyReason
import com.example.chineselearningapp.domain.model.FreePracticeFilter
import com.example.chineselearningapp.domain.model.FreePracticeWordFilter
import com.example.chineselearningapp.domain.model.PoolResult
import com.example.chineselearningapp.domain.repository.FreePracticeRepository
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import kotlin.math.pow
import kotlin.random.Random

/**
 * Risk-free free-practice word pool and weighted selection.
 * Never mutates SRS due dates, mastery levels, XP, or gold.
 */
class DefaultFreePracticeRepository(
    private val learnedWordsProvider: () -> List<LearnedWord>,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() }
) : FreePracticeRepository {

    override fun pool(filter: FreePracticeFilter): PoolResult {
        val allWords = learnedWordsProvider().distinctBy { it.wordId }
        if (allWords.isEmpty()) {
            return PoolResult(
                words = emptyList(),
                excludedDueCount = 0,
                emptyReason = FreePracticeEmptyReason.NO_WORDS
            )
        }

        val excludedDueCount = allWords.count { it.isDue }
        val nonDueWords = allWords.filterNot { it.isDue }
        if (nonDueWords.isEmpty()) {
            return PoolResult(
                words = emptyList(),
                excludedDueCount = excludedDueCount,
                emptyReason = FreePracticeEmptyReason.ALL_DUE
            )
        }

        val nowMillis = nowMillisProvider()
        val recentCutoff = nowMillis - SEVEN_DAYS_MILLIS
        val filtered = when (filter.wordFilter) {
            FreePracticeWordFilter.ALL -> nonDueWords
            FreePracticeWordFilter.WEAK -> nonDueWords.filter { it.level in 0..2 }
            FreePracticeWordFilter.SAVED -> nonDueWords.filter { LearnedWordSource.SAVED in it.sources }
            FreePracticeWordFilter.RECENT -> nonDueWords.filter { it.learnedAt >= recentCutoff }
        }

        if (filtered.isEmpty()) {
            return PoolResult(
                words = emptyList(),
                excludedDueCount = excludedDueCount,
                emptyReason = FreePracticeEmptyReason.NO_MATCH
            )
        }

        return PoolResult(
            words = filtered,
            excludedDueCount = excludedDueCount,
            emptyReason = FreePracticeEmptyReason.NONE
        )
    }

    override fun selectWords(
        pool: List<LearnedWord>,
        countOption: FreePracticeCountOption,
        random: Random
    ): List<LearnedWord> {
        val unique = pool.distinctBy { it.wordId }
        if (unique.isEmpty()) return emptyList()

        // Sort oldest learnedAt first to compute an age rank bonus (older -> higher weight)
        val sortedByOldest = unique.sortedBy { it.learnedAt }
        val total = sortedByOldest.size.coerceAtLeast(1)

        val weighted = sortedByOldest.mapIndexed { index, word ->
            val masteryWeight = (6 - word.level.coerceIn(0, 5)) * 2.0
            val ageWeight = 1.0 + ((total - index).toDouble() / total.toDouble())
            val weight = (masteryWeight + ageWeight).coerceAtLeast(0.1)
            val u = random.nextDouble().coerceIn(1e-9, 1.0 - 1e-9)
            val sortKey = u.pow(1.0 / weight)
            word to sortKey
        }

        val shuffled = weighted.sortedByDescending { it.second }.map { it.first }
        val limit = countOption.limit
        return if (limit == null) shuffled else shuffled.take(limit)
    }

    companion object {
        const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
    }
}
