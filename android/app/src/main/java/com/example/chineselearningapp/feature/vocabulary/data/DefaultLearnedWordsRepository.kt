package com.example.chineselearningapp.feature.vocabulary.data

import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import com.example.chineselearningapp.domain.model.VocabularyEntry
import com.example.chineselearningapp.domain.vocabulary.mergeLearnedWords
import com.example.chineselearningapp.domain.repository.LearnedWordsRepository
import com.example.chineselearningapp.domain.repository.PersonalVocabularyRepository
import com.example.chineselearningapp.domain.repository.ReviewProgress
import com.example.chineselearningapp.domain.repository.ReviewRepository
import com.example.chineselearningapp.domain.repository.SavedWord
import com.example.chineselearningapp.feature.auth.data.SessionExpired
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

/**
 * Merges saved vocabulary entries and SRS due/mastery status into a single deduplicated stream.
 * Backend enqueues completed roadmap NEW_WORD entries into personal vocabulary, and any additional
 * roadmap-sourced entries passed via [updateRoadmapWords] are merged without duplicates.
 */
class DefaultLearnedWordsRepository @Inject constructor(
    private val personalVocabularyRepository: PersonalVocabularyRepository,
    private val reviewRepository: ReviewRepository? = null
) : LearnedWordsRepository {

    private val mutex = Mutex()
    private val mergedFlow = MutableStateFlow<List<LearnedWord>>(emptyList())
    private val savedIdByEntryId = mutableMapOf<String, String>()
    private var latestSaved: List<LearnedWord> = emptyList()
    private var latestRoadmap: List<LearnedWord> = emptyList()

    override fun observeAll(): Flow<List<LearnedWord>> = mergedFlow.asStateFlow()

    override suspend fun refresh() {
        val allSaved = fetchAllSavedWords()
        val dueBySavedId = fetchDueBySavedId()
        val nowMillis = System.currentTimeMillis()

        val activeSaved = allSaved.filter { it.active }
        val mappedSaved = activeSaved.map { saved ->
            val dueInfo = dueBySavedId[saved.id]
            val nextReviewMillis = parseIsoTimestampMillis(dueInfo?.nextReviewAt ?: saved.nextReviewAt)
            val isDue = dueInfo != null || (nextReviewMillis != null && nextReviewMillis <= nowMillis)
            val level = maxOf(saved.masteryLevel, dueInfo?.mastery ?: 0).coerceIn(0, 5)
            mapSavedWordToLearned(saved, level = level, isDue = isDue)
        }

        mutex.withLock {
            savedIdByEntryId.clear()
            activeSaved.forEach { savedIdByEntryId[it.entryId] = it.id }
            latestSaved = mappedSaved
            mergedFlow.value = mergeLearnedWords(latestSaved, latestRoadmap)
        }
    }

    override suspend fun saveWord(wordId: String) {
        val saved = personalVocabularyRepository.save(wordId)
        val nowMillis = System.currentTimeMillis()
        val nextReviewMillis = parseIsoTimestampMillis(saved.nextReviewAt)
        val isDue = nextReviewMillis == null || nextReviewMillis <= nowMillis
        val mapped = mapSavedWordToLearned(
            saved = saved,
            level = saved.masteryLevel.coerceIn(0, 5),
            isDue = isDue,
            fallbackLearnedAt = nowMillis
        )
        mutex.withLock {
            savedIdByEntryId[saved.entryId] = saved.id
            latestSaved = latestSaved.filterNot { it.wordId == saved.entryId } + mapped
            mergedFlow.value = mergeLearnedWords(latestSaved, latestRoadmap)
        }
    }

    override suspend fun unsaveWord(wordId: String) {
        val cachedSavedId = mutex.withLock { savedIdByEntryId[wordId] }
        val savedId = cachedSavedId ?: personalVocabularyRepository.status(wordId)
        if (savedId != null) {
            personalVocabularyRepository.remove(savedId)
        }
        mutex.withLock {
            savedIdByEntryId.remove(wordId)
            latestSaved = latestSaved.filterNot { it.wordId == wordId }
            mergedFlow.value = mergeLearnedWords(latestSaved, latestRoadmap)
        }
    }

    private fun mapSavedWordToLearned(
        saved: SavedWord,
        level: Int,
        isDue: Boolean,
        fallbackLearnedAt: Long = 0L
    ): LearnedWord {
        val learnedAt = parseIsoTimestampMillis(saved.savedAt)
            ?: parseIsoTimestampMillis(saved.lastReviewedAt)
            ?: fallbackLearnedAt
        val meaning = saved.vietnamese?.takeIf { it.isNotBlank() }
            ?: saved.english?.takeIf { it.isNotBlank() }
            ?: ""
        return LearnedWord(
            word = VocabularyEntry(
                id = saved.entryId,
                simplified = saved.simplified,
                pinyin = saved.pinyin,
                vietnameseMeaning = meaning
            ),
            level = level,
            isDue = isDue,
            sources = setOf(LearnedWordSource.SAVED),
            learnedAt = learnedAt
        )
    }

    suspend fun updateRoadmapWords(words: List<LearnedWord>) {
        mutex.withLock {
            latestRoadmap = words.map { it.copy(sources = it.sources + LearnedWordSource.ROADMAP) }
            mergedFlow.value = mergeLearnedWords(latestSaved, latestRoadmap)
        }
    }

    private suspend fun fetchAllSavedWords(): List<SavedWord> {
        val collected = mutableListOf<SavedWord>()
        val seenCursors = mutableSetOf<String>()
        var cursor: String? = null
        var pages = 0
        while (pages < MAX_PAGES) {
            val page = personalVocabularyRepository.list(query = "", cursor = cursor)
            collected += page.items
            pages++
            val next = page.nextCursor ?: break
            if (!seenCursors.add(next)) break
            cursor = next
        }
        return collected
    }

    private suspend fun fetchDueBySavedId(): Map<String, ReviewProgress> {
        val repo = reviewRepository ?: return emptyMap()
        return try {
            repo.due().associateBy { it.savedId }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (error is SessionExpired || (error is HttpException && error.code() == 401)) {
                throw error
            }
            emptyMap()
        }
    }

    private companion object {
        const val MAX_PAGES = 20
    }
}

internal fun parseIsoTimestampMillis(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    val normalized = raw.trim()
        .replace(Regex("\\.\\d+"), "")
        .let { if (it.endsWith("Z")) it.dropLast(1) + "+0000" else it }
        .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")

    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mm:ss")
    for (pattern in patterns) {
        try {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val parsed = fmt.parse(normalized)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
            // Try next pattern
        }
    }
    return null
}
