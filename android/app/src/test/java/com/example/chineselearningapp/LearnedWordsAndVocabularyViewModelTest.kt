package com.example.chineselearningapp

import androidx.lifecycle.SavedStateHandle
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import com.example.chineselearningapp.domain.model.VocabularyEntry
import com.example.chineselearningapp.domain.vocabulary.mergeLearnedWords
import com.example.chineselearningapp.domain.repository.LearnedWordsRepository
import com.example.chineselearningapp.domain.repository.PersonalVocabularyRepository
import com.example.chineselearningapp.domain.repository.ReviewProgress
import com.example.chineselearningapp.domain.repository.ReviewRepository
import com.example.chineselearningapp.domain.repository.SavedWord
import com.example.chineselearningapp.domain.repository.WordbookPage
import com.example.chineselearningapp.feature.vocabulary.VocabularyFilter
import com.example.chineselearningapp.feature.vocabulary.VocabularySort
import com.example.chineselearningapp.feature.vocabulary.VocabularyViewModel
import com.example.chineselearningapp.feature.vocabulary.data.DefaultLearnedWordsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LearnedWordsAndVocabularyViewModelTest {

    private fun learnedWord(
        id: String,
        hanzi: String,
        pinyin: String,
        meaning: String,
        level: Int = 0,
        isDue: Boolean = false,
        sources: Set<LearnedWordSource> = setOf(LearnedWordSource.SAVED),
        learnedAt: Long = 1000L
    ) = LearnedWord(
        word = VocabularyEntry(id = id, simplified = hanzi, pinyin = pinyin, vietnameseMeaning = meaning),
        level = level,
        isDue = isDue,
        sources = sources,
        learnedAt = learnedAt
    )

    @Test
    fun mergeLearnedWordsDeduplicatesByWordIdAndHanziAndKeepsHigherMastery() {
        val saved = listOf(
            learnedWord("w1", "你好", "nǐ hǎo", "xin chào", level = 1, isDue = false, sources = setOf(LearnedWordSource.SAVED), learnedAt = 100L),
            learnedWord("w2", "谢谢", "xiè xie", "cảm ơn", level = 5, isDue = false, sources = setOf(LearnedWordSource.SAVED), learnedAt = 200L)
        )
        val roadmap = listOf(
            learnedWord("w1", "你好", "nǐ hǎo", "xin chào", level = 4, isDue = true, sources = setOf(LearnedWordSource.ROADMAP), learnedAt = 300L),
            learnedWord("w2-alt", "谢谢", "xiè xie", "cảm ơn", level = 2, isDue = false, sources = setOf(LearnedWordSource.ROADMAP), learnedAt = 250L),
            learnedWord("w3", "再见", "zài jiàn", "tạm biệt", level = 0, isDue = false, sources = setOf(LearnedWordSource.ROADMAP), learnedAt = 400L)
        )

        val merged = mergeLearnedWords(saved, roadmap)
        assertEquals(3, merged.size)

        val w1 = merged.first { it.wordId == "w1" }
        assertEquals(4, w1.level)
        assertTrue(w1.isDue)
        assertEquals(setOf(LearnedWordSource.SAVED, LearnedWordSource.ROADMAP), w1.sources)
        assertEquals(300L, w1.learnedAt)

        val w2 = merged.first { it.simplified == "谢谢" }
        assertEquals(5, w2.level)
        assertEquals(setOf(LearnedWordSource.SAVED, LearnedWordSource.ROADMAP), w2.sources)
    }

    @Test
    fun defaultLearnedWordsRepositoryMergesSavedPagesDueAndRoadmap() = runTest {
        val personalRepo = object : PersonalVocabularyRepository {
            override suspend fun status(entryId: String): String? = null
            override suspend fun save(entryId: String) = throw UnsupportedOperationException()
            override suspend fun remove(savedId: String) = Unit
            override suspend fun list(query: String, cursor: String?): WordbookPage {
                return if (cursor == null) {
                    WordbookPage(
                        items = listOf(
                            SavedWord(
                                id = "s1",
                                entryId = "e1",
                                simplified = "水",
                                pinyin = "shuǐ",
                                vietnamese = "nước",
                                english = "water",
                                active = true,
                                savedAt = "2026-11-20T10:00:00Z",
                                lastReviewedAt = "2026-11-26T10:00:00Z",
                                masteryLevel = 2
                            )
                        ),
                        total = 2,
                        nextCursor = "p2"
                    )
                } else {
                    WordbookPage(
                        items = listOf(
                            SavedWord(
                                id = "s2",
                                entryId = "e2",
                                simplified = "火",
                                pinyin = "huǒ",
                                vietnamese = "lửa",
                                english = "fire",
                                active = true,
                                savedAt = "2026-11-21T10:00:00Z",
                                masteryLevel = 5
                            )
                        ),
                        total = 2,
                        nextCursor = null
                    )
                }
            }
        }

        val reviewRepo = object : ReviewRepository {
            override suspend fun dashboard() = throw UnsupportedOperationException()
            override suspend fun due() = listOf(ReviewProgress("s1", mastery = 3, nextReviewAt = "2026-11-25T10:00:00Z"))
            override suspend fun targets() = throw UnsupportedOperationException()
            override suspend fun progress(savedId: String) = throw UnsupportedOperationException()
            override suspend fun start(savedId: String, requestId: String) = throw UnsupportedOperationException()
            override suspend fun question(attemptId: String) = throw UnsupportedOperationException()
            override suspend fun submit(attemptId: String, submission: com.example.chineselearningapp.domain.repository.ReviewSubmission) = Unit
            override suspend fun finalize(attemptId: String) = throw UnsupportedOperationException()
        }

        val repo = DefaultLearnedWordsRepository(personalRepo, reviewRepo)
        repo.updateRoadmapWords(
            listOf(
                learnedWord("e1", "水", "shuǐ", "nước", level = 1, isDue = false, sources = setOf(LearnedWordSource.ROADMAP), learnedAt = 100L)
            )
        )
        repo.refresh()

        val result = repo.observeAll().first()
        assertEquals(2, result.size)
        val water = result.first { it.wordId == "e1" }
        val fire = result.first { it.wordId == "e2" }
        assertTrue(fire.learnedAt > water.learnedAt)
        assertEquals(3, water.level)
        assertTrue(water.isDue)
        assertEquals(setOf(LearnedWordSource.SAVED, LearnedWordSource.ROADMAP), water.sources)
    }

    @Test
    fun viewModelSortsBySavedTimeAndMasteryAndFiltersCorrectly() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val flow = MutableStateFlow(
                listOf(
                    learnedWord("1", "一", "yī", "một", level = 5, isDue = false, learnedAt = 500L),
                    learnedWord("2", "二", "èr", "hai", level = 2, isDue = true, learnedAt = 100L),
                    learnedWord("3", "三", "sān", "ba", level = 0, isDue = false, learnedAt = 900L),
                    learnedWord("4", "你好", "nǐ hǎo", "xin chào", level = 3, isDue = true, learnedAt = 300L),
                    learnedWord("5", "绿", "lǜ", "màu xanh lá", level = 4, isDue = false, learnedAt = 700L)
                )
            )
            val repo = object : LearnedWordsRepository {
                override fun observeAll(): Flow<List<LearnedWord>> = flow
                override suspend fun refresh() = Unit
                override suspend fun saveWord(wordId: String) = Unit
                override suspend fun unsaveWord(wordId: String) = Unit
            }

            val vm = VocabularyViewModel(repo, SavedStateHandle())
            advanceUntilIdle()

            // Default sort (RECENT): by learnedAt descending (does NOT leak due words to top)
            assertEquals(listOf("3", "5", "1", "4", "2"), vm.state.value.items.map { it.wordId })
            assertEquals(5, vm.state.value.totalCount)

            // Sort: MASTERY_ASC (0 -> 5)
            vm.onSortChange(VocabularySort.MASTERY_ASC)
            assertEquals(listOf("3", "2", "4", "5", "1"), vm.state.value.items.map { it.wordId })

            // Sort: MASTERY_DESC (5 -> 0)
            vm.onSortChange(VocabularySort.MASTERY_DESC)
            assertEquals(listOf("1", "5", "4", "2", "3"), vm.state.value.items.map { it.wordId })

            // Filter: LEARNING (0..4)
            vm.onSortChange(VocabularySort.RECENT)
            vm.onFilterChange(VocabularyFilter.LEARNING)
            assertEquals(listOf("3", "5", "4", "2"), vm.state.value.items.map { it.wordId })

            // Filter: MASTERED (5)
            vm.onFilterChange(VocabularyFilter.MASTERED)
            assertEquals(listOf("1"), vm.state.value.items.map { it.wordId })

            // Level filter: 3 (resets filter to ALL and filters exact mastery level)
            vm.onLevelFilterChange(3)
            assertEquals(3, vm.state.value.levelFilter)
            assertEquals(VocabularyFilter.ALL, vm.state.value.filter)
            assertEquals(listOf("4"), vm.state.value.items.map { it.wordId })
            vm.onLevelFilterChange(null)
            assertEquals(null, vm.state.value.levelFilter)
            assertEquals(5, vm.state.value.items.size)

            // Search: tone-insensitive & spaceless pinyin, case-insensitive, Vietnamese accent-insensitive
            vm.onFilterChange(VocabularyFilter.ALL)
            vm.onQueryChange("NIHAO")
            assertEquals(listOf("4"), vm.state.value.items.map { it.wordId })

            vm.onQueryChange("xin chao")
            assertEquals(listOf("4"), vm.state.value.items.map { it.wordId })

            vm.onQueryChange("lu")
            assertEquals(listOf("5"), vm.state.value.items.map { it.wordId })

            vm.onQueryChange("你好")
            assertEquals(listOf("4"), vm.state.value.items.map { it.wordId })

            vm.onQueryChange("không tồn tại")
            assertTrue(vm.state.value.items.isEmpty())

            vm.clearFilters()
            assertEquals(5, vm.state.value.items.size)
            assertFalse(vm.state.value.error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun viewModelSetsErrorOnlyWhenEmptyAndRefreshFails() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = object : LearnedWordsRepository {
                override fun observeAll(): Flow<List<LearnedWord>> = MutableStateFlow(emptyList())
                override suspend fun refresh() { throw IOException("offline") }
                override suspend fun saveWord(wordId: String) = Unit
                override suspend fun unsaveWord(wordId: String) = Unit
            }
            val vm = VocabularyViewModel(repo, SavedStateHandle())
            advanceUntilIdle()
            assertTrue(vm.state.value.error)
            assertFalse(vm.state.value.loading)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun saveWordAndUnsaveWordUpdateStreamWithoutDuplicatesAndPreserveRoadmapSource() = runTest {
        var savedCalls = 0
        var removedId: String? = null
        val personalRepo = object : PersonalVocabularyRepository {
            override suspend fun status(entryId: String): String? = null
            override suspend fun save(entryId: String): SavedWord {
                savedCalls++
                return SavedWord(
                    id = "saved-$entryId",
                    entryId = entryId,
                    simplified = if (entryId == "e1") "水" else "山",
                    pinyin = if (entryId == "e1") "shuǐ" else "shān",
                    vietnamese = if (entryId == "e1") "nước" else "núi",
                    english = null,
                    active = true,
                    masteryLevel = 0,
                    nextReviewAt = null
                )
            }
            override suspend fun remove(savedId: String) {
                removedId = savedId
            }
            override suspend fun list(query: String, cursor: String?) =
                WordbookPage(emptyList(), 0, null)
        }

        val repo = DefaultLearnedWordsRepository(personalRepo, null)
        repo.updateRoadmapWords(
            listOf(
                learnedWord("e1", "水", "shuǐ", "nước", level = 2, sources = setOf(LearnedWordSource.ROADMAP))
            )
        )

        // Save new word e2 -> appears once with level 0, due immediately
        repo.saveWord("e2")
        repo.saveWord("e2")
        val afterSave = repo.observeAll().first()
        assertEquals(2, afterSave.size)
        val mountain = afterSave.first { it.wordId == "e2" }
        assertEquals(0, mountain.level)
        assertTrue(mountain.isDue)
        assertEquals(setOf(LearnedWordSource.SAVED), mountain.sources)

        // Unsave e2 -> removed completely
        repo.unsaveWord("e2")
        assertEquals("saved-e2", removedId)
        assertEquals(listOf("e1"), repo.observeAll().first().map { it.wordId })

        // Save then unsave e1 -> ROADMAP source is preserved
        repo.saveWord("e1")
        assertEquals(
            setOf(LearnedWordSource.SAVED, LearnedWordSource.ROADMAP),
            repo.observeAll().first().first { it.wordId == "e1" }.sources
        )
        repo.unsaveWord("e1")
        val afterUnsaveRoadmap = repo.observeAll().first()
        assertEquals(1, afterUnsaveRoadmap.size)
        assertEquals(setOf(LearnedWordSource.ROADMAP), afterUnsaveRoadmap.first().sources)
        assertEquals(3, savedCalls)
    }
}
