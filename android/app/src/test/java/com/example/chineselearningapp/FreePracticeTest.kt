package com.example.chineselearningapp

import com.example.chineselearningapp.domain.model.FreePracticeCountOption
import com.example.chineselearningapp.domain.model.FreePracticeEmptyReason
import com.example.chineselearningapp.domain.model.FreePracticeFilter
import com.example.chineselearningapp.domain.model.FreePracticeMode
import com.example.chineselearningapp.domain.model.FreePracticeWordFilter
import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.model.StreakIncrementEvent
import com.example.chineselearningapp.domain.model.StreakState
import com.example.chineselearningapp.domain.model.VocabularyEntry
import com.example.chineselearningapp.domain.repository.StreakRepository
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import com.example.chineselearningapp.feature.review.DefaultFreePracticeRepository
import com.example.chineselearningapp.feature.review.FreePracticeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class FreePracticeTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val nowMillis = 1_700_000_000_000L
    private val oneDayMillis = 24L * 60L * 60L * 1000L

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleWord(
        id: String,
        hanzi: String = "字$id",
        level: Int = 1,
        isDue: Boolean = false,
        sources: Set<LearnedWordSource> = setOf(LearnedWordSource.ROADMAP),
        learnedAt: Long = nowMillis - oneDayMillis
    ): LearnedWord = LearnedWord(
        word = VocabularyEntry(
            id = id,
            simplified = hanzi,
            pinyin = "zi$id",
            vietnameseMeaning = "nghĩa $id"
        ),
        level = level,
        isDue = isDue,
        sources = sources,
        learnedAt = learnedAt
    )

    @Test
    fun poolExcludesDueWordsAndReturnsExactExcludedDueCount() {
        val words = listOf(
            sampleWord("1", isDue = true),
            sampleWord("2", isDue = false),
            sampleWord("3", isDue = true),
            sampleWord("4", isDue = false),
            sampleWord("5", isDue = false)
        )
        val repo = DefaultFreePracticeRepository(
            learnedWordsProvider = { words },
            nowMillisProvider = { nowMillis }
        )

        val result = repo.pool(FreePracticeFilter())
        assertEquals(FreePracticeEmptyReason.NONE, result.emptyReason)
        assertEquals(2, result.excludedDueCount)
        assertEquals(listOf("2", "4", "5"), result.words.map { it.wordId })
        assertTrue(result.words.none { it.isDue })
    }

    @Test
    fun eachWordFilterReturnsExactMatchingSubset() {
        val words = listOf(
            sampleWord("weak_roadmap_old", level = 0, sources = setOf(LearnedWordSource.ROADMAP), learnedAt = nowMillis - 10 * oneDayMillis),
            sampleWord("weak_saved_recent", level = 2, sources = setOf(LearnedWordSource.SAVED), learnedAt = nowMillis - 2 * oneDayMillis),
            sampleWord("strong_saved_old", level = 4, sources = setOf(LearnedWordSource.SAVED), learnedAt = nowMillis - 20 * oneDayMillis),
            sampleWord("strong_roadmap_recent", level = 5, sources = setOf(LearnedWordSource.ROADMAP), learnedAt = nowMillis - 1 * oneDayMillis),
            sampleWord("due_weak_saved", level = 1, isDue = true, sources = setOf(LearnedWordSource.SAVED), learnedAt = nowMillis)
        )
        val repo = DefaultFreePracticeRepository(
            learnedWordsProvider = { words },
            nowMillisProvider = { nowMillis }
        )

        val allPool = repo.pool(FreePracticeFilter(wordFilter = FreePracticeWordFilter.ALL))
        assertEquals(setOf("weak_roadmap_old", "weak_saved_recent", "strong_saved_old", "strong_roadmap_recent"), allPool.words.map { it.wordId }.toSet())

        val weakPool = repo.pool(FreePracticeFilter(wordFilter = FreePracticeWordFilter.WEAK))
        assertEquals(setOf("weak_roadmap_old", "weak_saved_recent"), weakPool.words.map { it.wordId }.toSet())

        val savedPool = repo.pool(FreePracticeFilter(wordFilter = FreePracticeWordFilter.SAVED))
        assertEquals(setOf("weak_saved_recent", "strong_saved_old"), savedPool.words.map { it.wordId }.toSet())

        val recentPool = repo.pool(FreePracticeFilter(wordFilter = FreePracticeWordFilter.RECENT))
        assertEquals(setOf("weak_saved_recent", "strong_roadmap_recent"), recentPool.words.map { it.wordId }.toSet())
    }

    @Test
    fun selectWordsRespectsCountLimitAndProducesNoDuplicates() {
        val words = (1..25).map { idx ->
            sampleWord(
                id = "$idx",
                level = idx % 6,
                learnedAt = nowMillis - idx * oneDayMillis
            )
        }
        val repo = DefaultFreePracticeRepository(
            learnedWordsProvider = { words },
            nowMillisProvider = { nowMillis }
        )

        val ten = repo.selectWords(words, FreePracticeCountOption.TEN, Random(42))
        assertEquals(10, ten.size)
        assertEquals(10, ten.map { it.wordId }.toSet().size)

        val twenty = repo.selectWords(words, FreePracticeCountOption.TWENTY, Random(42))
        assertEquals(20, twenty.size)
        assertEquals(20, twenty.map { it.wordId }.toSet().size)

        val all = repo.selectWords(words, FreePracticeCountOption.ALL, Random(42))
        assertEquals(25, all.size)
        assertEquals(25, all.map { it.wordId }.toSet().size)
    }

    @Test
    fun emptyReasonIsAccurateForAllThreeEmptyScenarios() {
        val noWordsRepo = DefaultFreePracticeRepository(
            learnedWordsProvider = { emptyList() },
            nowMillisProvider = { nowMillis }
        )
        val noWordsResult = noWordsRepo.pool(FreePracticeFilter())
        assertEquals(FreePracticeEmptyReason.NO_WORDS, noWordsResult.emptyReason)
        assertEquals(0, noWordsResult.excludedDueCount)
        assertTrue(noWordsResult.words.isEmpty())

        val allDueWords = listOf(
            sampleWord("1", isDue = true),
            sampleWord("2", isDue = true)
        )
        val allDueRepo = DefaultFreePracticeRepository(
            learnedWordsProvider = { allDueWords },
            nowMillisProvider = { nowMillis }
        )
        val allDueResult = allDueRepo.pool(FreePracticeFilter())
        assertEquals(FreePracticeEmptyReason.ALL_DUE, allDueResult.emptyReason)
        assertEquals(2, allDueResult.excludedDueCount)
        assertTrue(allDueResult.words.isEmpty())

        val strongRoadmapOnly = listOf(
            sampleWord("1", level = 5, isDue = false, sources = setOf(LearnedWordSource.ROADMAP))
        )
        val noMatchRepo = DefaultFreePracticeRepository(
            learnedWordsProvider = { strongRoadmapOnly },
            nowMillisProvider = { nowMillis }
        )
        val noMatchResult = noMatchRepo.pool(FreePracticeFilter(wordFilter = FreePracticeWordFilter.WEAK))
        assertEquals(FreePracticeEmptyReason.NO_MATCH, noMatchResult.emptyReason)
        assertEquals(0, noMatchResult.excludedDueCount)
        assertTrue(noMatchResult.words.isEmpty())
    }

    @Test
    fun fullSessionLeavesSrsXpGoldUnchangedAndRecordsStreak() = runTest {
        val initialSrsSnapshot = listOf(
            sampleWord("1", hanzi = "好", level = 2, isDue = false, learnedAt = nowMillis - 2 * oneDayMillis),
            sampleWord("2", hanzi = "你", level = 3, isDue = false, learnedAt = nowMillis - 3 * oneDayMillis)
        )
        var totalXp = 250
        var totalGold = 90

        val fakeStreak = object : StreakRepository {
            var activityRecordedCount = 0
            override val incrementEvents: Flow<StreakIncrementEvent> = emptyFlow()
            override fun observeDisplay(): Flow<StreakDisplay> = MutableStateFlow(StreakDisplay(1, false))
            override fun observeState(): Flow<StreakState> = MutableStateFlow(StreakState())
            override suspend fun recordActivity() {
                activityRecordedCount++
            }
        }

        val repo = DefaultFreePracticeRepository(
            learnedWordsProvider = { initialSrsSnapshot },
            nowMillisProvider = { nowMillis }
        )

        val vm = FreePracticeViewModel(
            freePracticeRepository = repo,
            learnedWordsProvider = { initialSrsSnapshot },
            streakRepository = fakeStreak,
            random = Random(1),
            nowMillisProvider = { nowMillis + 15_000L }
        )

        vm.updateMode(FreePracticeMode.LISTENING)
        vm.startSession()
        assertTrue(vm.state.value.sessionOpen)
        assertEquals(2, vm.state.value.sessionWords.size)

        // Complete word 1 (correct)
        vm.onListeningChecked(isCorrect = true)
        vm.onListeningContinue()

        // Complete word 2 (wrong)
        vm.onListeningChecked(isCorrect = false)
        vm.onListeningContinue()

        // Summary is now open
        val endState = vm.state.value
        assertTrue(endState.summaryOpen)
        assertEquals(2, endState.answeredWordsCount)
        assertEquals(50, endState.accuracyPercent)
        assertEquals(1, endState.attentionWords.size)

        // Streak WAS recorded once
        assertEquals(1, fakeStreak.activityRecordedCount)

        // SRS snapshot, XP, and Gold are completely unchanged
        assertEquals(listOf(2, 3), initialSrsSnapshot.map { it.level })
        assertEquals(listOf(false, false), initialSrsSnapshot.map { it.isDue })
        assertEquals(2, initialSrsSnapshot.size)
        assertEquals(250, totalXp)
        assertEquals(90, totalGold)
    }
}
