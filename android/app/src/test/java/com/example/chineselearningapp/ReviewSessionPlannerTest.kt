package com.example.chineselearningapp

import com.example.chineselearningapp.domain.model.LevelState
import com.example.chineselearningapp.domain.model.LevelUpResult
import com.example.chineselearningapp.domain.model.RoadmapNode
import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.model.StreakState
import com.example.chineselearningapp.domain.model.VocabularyEntry
import com.example.chineselearningapp.domain.repository.LevelRepository
import com.example.chineselearningapp.domain.repository.StreakRepository
import com.example.chineselearningapp.domain.review.ExerciseType
import com.example.chineselearningapp.domain.review.MatchPairsMode
import com.example.chineselearningapp.domain.review.PinyinToneInspector
import com.example.chineselearningapp.domain.review.ReviewExampleSentence
import com.example.chineselearningapp.domain.review.ReviewNodeConfig
import com.example.chineselearningapp.domain.review.ReviewPlan
import com.example.chineselearningapp.domain.review.ReviewPlanStore
import com.example.chineselearningapp.domain.review.ReviewPlanningNode
import com.example.chineselearningapp.domain.review.ReviewSessionCoordinator
import com.example.chineselearningapp.domain.review.ReviewSessionPlanner
import com.example.chineselearningapp.domain.review.ReviewStepPayload
import com.example.chineselearningapp.domain.review.ReviewWordMetadata
import com.example.chineselearningapp.domain.review.SrsRecorder
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ReviewSessionPlannerTest {

    private val planner = ReviewSessionPlanner()

    // ---------------------------------------------------------------------------------------------
    // 1. Roadmap Review Node Placement
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `inserts review node after every 3 lessons and at section end without duplicates`() {
        // Section A: 6 lessons -> review after 3, review after 6 (no extra empty node at end)
        // Section B: 4 lessons -> review after 3, review after 4 (at section end)
        val nodes = listOf(
            lessonNode("a1", "sec-a", 0, status = "COMPLETED"),
            lessonNode("a2", "sec-a", 1, status = "COMPLETED"),
            lessonNode("a3", "sec-a", 2, status = "COMPLETED"),
            lessonNode("a4", "sec-a", 3, status = "COMPLETED"),
            lessonNode("a5", "sec-a", 4, status = "AVAILABLE"),
            lessonNode("a6", "sec-a", 5, status = "LOCKED"),
            lessonNode("b1", "sec-b", 6, status = "LOCKED"),
            lessonNode("b2", "sec-b", 7, status = "LOCKED"),
            lessonNode("b3", "sec-b", 8, status = "LOCKED"),
            lessonNode("b4", "sec-b", 9, status = "LOCKED")
        )

        val placed = planner.buildRoadmapWithReviewNodes(nodes)
        val types = placed.map { it.node.type }
        assertEquals(
            listOf(
                "NEW_WORD", "NEW_WORD", "NEW_WORD", "REVIEW",
                "NEW_WORD", "NEW_WORD", "NEW_WORD", "REVIEW",
                "NEW_WORD", "NEW_WORD", "NEW_WORD", "REVIEW",
                "NEW_WORD", "REVIEW"
            ),
            types
        )

        // First review in sec-a is unlocked because a1, a2, a3 are all COMPLETED
        val reviewA1 = placed[3]
        assertTrue(reviewA1.node.available)
        assertEquals("AVAILABLE", reviewA1.node.status)
        assertEquals(listOf("a1", "a2", "a3"), reviewA1.coveredLessonIds)

        // Second review in sec-a is locked because a5/a6 are not passed
        val reviewA2 = placed[7]
        assertFalse(reviewA2.node.available)
        assertEquals("LOCKED", reviewA2.node.status)
        assertEquals(listOf("a4", "a5", "a6"), reviewA2.coveredLessonIds)

        // End of sec-b review covers only b4
        val reviewB2 = placed.last()
        assertEquals(listOf("b4"), reviewB2.coveredLessonIds)
    }

    @Test
    fun `does not create empty or consecutive review nodes when input already contains review nodes`() {
        val nodes = listOf(
            lessonNode("a1", "sec-a", 0, status = "COMPLETED"),
            lessonNode("a2", "sec-a", 1, status = "COMPLETED"),
            lessonNode("a3", "sec-a", 2, status = "COMPLETED"),
            RoadmapNode("rev1", "rev1", 3, "REVIEW", "Ôn tập", "sec-a", "AVAILABLE", true),
            RoadmapNode("revDup", "revDup", 4, "REVIEW", "Ôn tập", "sec-a", "AVAILABLE", true)
        )

        val placed = planner.buildRoadmapWithReviewNodes(nodes)
        assertEquals(listOf("NEW_WORD", "NEW_WORD", "NEW_WORD", "REVIEW"), placed.map { it.node.type })
        assertEquals("rev1", placed.last().node.id)
    }

    // ---------------------------------------------------------------------------------------------
    // 2. planWords: New words, Priority, Section Spread, Last-session Avoidance, Saved Fallback
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `planWords includes all mandatory new words and prioritizes due plus low mastery old words`() {
        val candidates = listOf(
            wordMeta("new1", "你", "nǐ", "bạn", level = 0, section = "sec-2", lessonId = "l4"),
            wordMeta("new2", "好", "hǎo", "tốt", level = 0, section = "sec-2", lessonId = "l5"),
            wordMeta("new3", "吗", "ma", "không", level = 0, section = "sec-2", lessonId = "l6"),
            // Old words
            wordMeta("old_due_low", "我", "wǒ", "tôi", level = 1, isDue = true, section = "sec-1", lastReviewedAt = 500L),
            wordMeta("old_due_high", "他", "tā", "anh ấy", level = 4, isDue = true, section = "sec-1", lastReviewedAt = 500L),
            wordMeta("old_not_due_low", "是", "shì", "là", level = 0, isDue = false, section = "sec-3", lastReviewedAt = 100L),
            wordMeta("old_not_due_older", "不", "bù", "không", level = 2, isDue = false, section = "sec-4", lastReviewedAt = 50L),
            wordMeta("old_not_due_newer", "很", "hěn", "rất", level = 2, isDue = false, section = "sec-5", lastReviewedAt = 900L),
            wordMeta("old_mastered", "大", "dà", "to", level = 5, isDue = false, section = "sec-6", lastReviewedAt = 950L)
        )

        val node = ReviewPlanningNode("review_sec-2_1", "sec-2", listOf("new1", "new2", "new3"))
        val result = planner.planWords(node, candidates)

        assertEquals(ReviewNodeConfig.sessionSize, result.size)
        assertEquals(listOf("new1", "new2", "new3"), result.filter { it.isNew }.map { it.word.wordId })

        val oldIds = result.filterNot { it.isNew }.map { it.word.wordId }
        assertTrue("Expected due low-mastery word", "old_due_low" in oldIds)
        assertTrue("Expected due high-mastery word", "old_due_high" in oldIds)
        assertTrue("Expected lowest-mastery non-due word", "old_not_due_low" in oldIds)
        assertTrue("Expected older-reviewed word over newer/mastered", "old_not_due_older" in oldIds)
        assertFalse("Mastered recent word should be excluded when 8 reached", "old_mastered" in oldIds)
    }

    @Test
    fun `planWords spreads words across sections and avoids last session words`() {
        val candidates = listOf(
            wordMeta("new1", "一", "yī", "một", level = 0, section = "sec-3"),
            wordMeta("new2", "二", "èr", "hai", level = 0, section = "sec-3"),
            wordMeta("new3", "三", "sān", "ba", level = 0, section = "sec-3"),
            // Many words in sec-1
            wordMeta("s1_a", "四", "sì", "bốn", level = 1, section = "sec-1", lastReviewedAt = 10L),
            wordMeta("s1_b", "五", "wǔ", "năm", level = 1, section = "sec-1", lastReviewedAt = 20L),
            wordMeta("s1_c", "六", "liù", "sáu", level = 1, section = "sec-1", lastReviewedAt = 30L),
            wordMeta("s1_d", "七", "qī", "bảy", level = 1, section = "sec-1", lastReviewedAt = 40L),
            // Words in sec-2 and sec-4
            wordMeta("s2_a", "八", "bā", "tám", level = 2, section = "sec-2", lastReviewedAt = 50L),
            wordMeta("s4_a", "九", "jiǔ", "chín", level = 2, section = "sec-4", lastReviewedAt = 60L),
            // Word in last session
            wordMeta("last_seen", "十", "shí", "mười", level = 0, isDue = true, section = "sec-5", lastReviewedAt = 1L)
        )

        val node = ReviewPlanningNode("rev", "sec-3", listOf("new1", "new2", "new3"))
        val result = planner.planWords(
            node = node,
            candidates = candidates,
            lastReviewSessionWordIds = setOf("last_seen")
        )

        val pickedIds = result.map { it.word.wordId }.toSet()
        assertFalse("Should avoid word from last review session when alternatives exist", "last_seen" in pickedIds)
        assertTrue("Should spread to sec-2", "s2_a" in pickedIds)
        assertTrue("Should spread to sec-4", "s4_a" in pickedIds)
    }

    @Test
    fun `planWords supplements with saved words and respects minSessionSize`() {
        val candidatesWithSaved = listOf(
            wordMeta("new1", "你", "nǐ", "bạn", level = 0, section = "sec-1"),
            wordMeta("new2", "好", "hǎo", "tốt", level = 0, section = "sec-1"),
            wordMeta(
                "saved_high", "书", "shū", "sách", level = 4,
                sources = setOf(LearnedWordSource.SAVED), section = null
            ),
            wordMeta(
                "saved_low", "茶", "chá", "trà", level = 1,
                sources = setOf(LearnedWordSource.SAVED), section = null
            )
        )

        val node = ReviewPlanningNode("rev1", "sec-1", listOf("new1", "new2"))
        val result = planner.planWords(node, candidatesWithSaved)
        assertEquals(4, result.size)
        // saved_low (level 1) should come before saved_high (level 4)
        val savedSelected = result.filterNot { it.isNew }.map { it.word.wordId }
        assertEquals(listOf("saved_low", "saved_high"), savedSelected)

        // Below minSessionSize (only 2 words available) -> emptyList
        val tooFew = planner.planWords(node, candidatesWithSaved.take(2))
        assertTrue(tooFew.isEmpty())
    }

    // ---------------------------------------------------------------------------------------------
    // 3 & 4. Exercise Eligibility Constraints, MatchPairs, Ordering & Length
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `enforces exercise eligibility constraints for tone, mic, audio, and examples`() {
        // Multi-syllable word at level 2 -> must NOT get TONE_CHOICE
        val multiSyllable = wordMeta("w_multi", "学习", "xuéxí", "học tập", level = 2, hasAudio = true)
        assertFalse(planner.isTypeEligible(ExerciseType.TONE_CHOICE, multiSyllable, setOf("w_multi", "学习"), true))

        // Neutral tone single-syllable -> must NOT get TONE_CHOICE
        val neutralTone = wordMeta("w_neutral", "吗", "ma", "không", level = 2, hasAudio = true)
        assertFalse(planner.isTypeEligible(ExerciseType.TONE_CHOICE, neutralTone, setOf("w_neutral", "吗"), true))

        // Single-syllable with tone 3 -> eligible for TONE_CHOICE
        val validTone = wordMeta("w_tone3", "好", "hǎo", "tốt", level = 2, hasAudio = true)
        assertEquals(3, PinyinToneInspector.extractSingleSyllableTone("好", "hǎo"))
        assertTrue(planner.isTypeEligible(ExerciseType.TONE_CHOICE, validTone, setOf("w_tone3", "好"), true))

        // No mic permission -> must NOT get PRONUNCIATION
        val level4Word = wordMeta(
            "w_l4", "我", "wǒ", "tôi", level = 4, hasAudio = true,
            examples = listOf(ReviewExampleSentence("我爱你", "wǒ ài nǐ", "Tôi yêu bạn", listOf("我", "爱", "你")))
        )
        assertFalse(planner.isTypeEligible(ExerciseType.PRONUNCIATION, level4Word, setOf("我", "爱", "你"), hasMicPermission = false))
        assertTrue(planner.isTypeEligible(ExerciseType.PRONUNCIATION, level4Word, setOf("我", "爱", "你"), hasMicPermission = true))

        // Example contains unlearned word "爱" -> must NOT get FILL_BLANK or SENTENCE_ORDER
        assertFalse(planner.isTypeEligible(ExerciseType.FILL_BLANK, level4Word, setOf("我", "你"), hasMicPermission = true))
        assertFalse(planner.isTypeEligible(ExerciseType.SENTENCE_ORDER, level4Word, setOf("我", "你"), hasMicPermission = true))
        assertTrue(planner.isTypeEligible(ExerciseType.FILL_BLANK, level4Word, setOf("我", "爱", "你"), hasMicPermission = true))
        assertTrue(planner.isTypeEligible(ExerciseType.SENTENCE_ORDER, level4Word, setOf("我", "爱", "你"), hasMicPermission = true))

        // No audio -> excludes LISTENING_CHOICE, TONE_CHOICE, PRONUNCIATION
        val noAudio = wordMeta("w_noaudio", "好", "hǎo", "tốt", level = 2, hasAudio = false)
        assertFalse(planner.isTypeEligible(ExerciseType.LISTENING_CHOICE, noAudio, setOf("好"), true))
        assertFalse(planner.isTypeEligible(ExerciseType.TONE_CHOICE, noAudio, setOf("好"), true))
        assertFalse(planner.isTypeEligible(ExerciseType.PRONUNCIATION, noAudio, setOf("好"), true))
    }

    @Test
    fun `planSession produces 10 to 14 steps ordered easy to hard with no 3 consecutive same type`() {
        val candidates = listOf(
            wordMeta("w1", "你", "nǐ", "bạn", level = 0, section = "s1"),
            wordMeta("w2", "好", "hǎo", "tốt", level = 1, section = "s1"),
            wordMeta("w3", "我", "wǒ", "tôi", level = 1, section = "s1"),
            wordMeta("w4", "他", "tā", "anh ấy", level = 0, section = "s2"),
            wordMeta("w5", "学习", "xuéxí", "học tập", level = 2, section = "s2"),
            wordMeta("w6", "中国", "zhōngguó", "Trung Quốc", level = 3, section = "s2"),
            wordMeta("w7", "茶", "chá", "trà", level = 4, section = "s3"),
            wordMeta("w8", "书", "shū", "sách", level = 5, section = "s3")
        )
        val node = ReviewPlanningNode("rev_1", "s1", listOf("w1", "w2", "w3"))
        val plan = planner.planSession(
            node = node,
            candidates = candidates,
            allLearnedWords = candidates.map { it.simplified }.toSet(),
            hasMicPermission = false,
            lastExerciseTypes = mapOf("w5" to ExerciseType.PINYIN_INPUT),
            random = Random(42)
        )

        assertNotNull(plan)
        val steps = plan!!.steps
        assertTrue("Steps should be in 10..14, got ${steps.size}", steps.size in 10..14)

        // No PRONUNCIATION when mic permission is false
        assertTrue(steps.none { it.type == ExerciseType.PRONUNCIATION })

        // Multi-syllable w5/w6 must not get TONE_CHOICE
        assertTrue(steps.none { it.type == ExerciseType.TONE_CHOICE && ("w5" in it.wordIds || "w6" in it.wordIds) })

        // MatchPairs has 4 words with distinct meanings
        val matchStep = steps.firstOrNull { it.type == ExerciseType.MATCH_PAIRS }
        assertNotNull(matchStep)
        val matchPayload = matchStep!!.payload as ReviewStepPayload.MatchPairs
        assertEquals(4, matchPayload.pairs.size)
        assertEquals(4, matchPayload.pairs.map { it.meaning.lowercase() }.distinct().size)
        assertEquals(MatchPairsMode.HANZI_MEANING, matchPayload.mode)

        // No 3 consecutive steps of the same ExerciseType
        for (i in 2 until steps.size) {
            val threeSame = steps[i].type == steps[i - 1].type && steps[i - 1].type == steps[i - 2].type
            assertFalse("Found 3 consecutive steps of ${steps[i].type} at index $i", threeSame)
        }

        // Easy -> Hard tier ordering (non-decreasing tier)
        fun tier(t: ExerciseType) = when (t) {
            ExerciseType.LISTENING_CHOICE, ExerciseType.MEANING_CHOICE, ExerciseType.MATCH_PAIRS -> 1
            ExerciseType.PINYIN_INPUT, ExerciseType.TONE_CHOICE -> 2
            else -> 3
        }
        val tiers = steps.map { tier(it.type) }
        assertEquals(tiers.sorted(), tiers)
    }

    // ---------------------------------------------------------------------------------------------
    // 4c & 5. Retry Round, SRS Updates, Replay Anti-Farm, Streak & Plan Persistence
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `retry round contains only failed words capped at 4 with easier types and does not rescue SRS`() = runBlocking {
        val candidates = (1..8).map { idx ->
            wordMeta("w$idx", "字$idx", "zì", "nghĩa $idx", level = 2, section = "s1")
        }
        val wordsById = candidates.associateBy { it.wordId }
        val store = InMemoryReviewPlanStore()
        val recordedSrs = mutableListOf<Pair<String, Boolean>>()
        val srsRecorder = SrsRecorder { wordId, passed ->
            recordedSrs.add(wordId to passed)
            if (passed) 3 else 1
        }
        val streakRepo = FakeStreakRepository()
        val levelRepo = FakeLevelRepository()

        val coordinator = ReviewSessionCoordinator(
            planner = planner,
            planStore = store,
            srsRecorder = srsRecorder,
            streakRepository = streakRepo,
            levelRepository = levelRepo
        )

        val node = ReviewPlanningNode("rev_retry", "s1", listOf("w1", "w2", "w3"))
        val plan = coordinator.startOrResume(node, candidates, random = Random(1))!!

        // Fail 5 different words on main steps
        for (i in 0 until 5) {
            coordinator.recordStepAnswer(stepIndex = i, wordId = "w${i + 1}", correct = false, isRetry = false)
        }
        // Streak called once on first answer
        assertEquals(1, streakRepo.recordCalls)

        val retrySteps = coordinator.buildRetryRound(wordsById, random = Random(1))
        assertEquals(4, retrySteps.size)
        assertTrue(retrySteps.all { it.isRetry })
        assertTrue(retrySteps.all { it.type == ExerciseType.LISTENING_CHOICE || it.type == ExerciseType.MEANING_CHOICE })

        // Answer all retry steps correctly -> must NOT rescue SRS!
        retrySteps.forEachIndexed { idx, step ->
            coordinator.recordStepAnswer(stepIndex = 100 + idx, wordId = step.wordIds.first(), correct = true, isRetry = true)
        }

        val result = coordinator.completeSession(plan, sessionId = "sess-1")
        // Verify all 5 failed words recorded as passed = false in SRS
        for (i in 1..5) {
            assertTrue(recordedSrs.contains("w$i" to false))
        }
        // 5 mistakes -> 50 * (1 - 0.5) = 25 XP
        assertEquals(25, result.xpAwarded)
        assertEquals(listOf(25 to "sess-1"), levelRepo.addedXp)
        assertFalse(result.isReplay)
        // Plan cleared on completion
        assertNull(store.loadPlan("rev_retry"))
    }

    @Test
    fun `replay node updates SRS but awards zero XP and persists plan until completed`() = runBlocking {
        val candidates = (1..8).map { idx ->
            wordMeta("w$idx", "词$idx", "cí", "từ $idx", level = 2, section = "s1")
        }
        val store = InMemoryReviewPlanStore()
        val recordedSrs = mutableListOf<Pair<String, Boolean>>()
        val srsRecorder = SrsRecorder { wordId, passed ->
            recordedSrs.add(wordId to passed)
            if (passed) 3 else 1
        }
        val levelRepo = FakeLevelRepository()
        val coordinator = ReviewSessionCoordinator(
            planner = planner,
            planStore = store,
            srsRecorder = srsRecorder,
            streakRepository = FakeStreakRepository(),
            levelRepository = levelRepo
        )

        val node = ReviewPlanningNode("rev_node_1", "s1", listOf("w1", "w2", "w3"))

        // Start session -> plan is persisted; resuming returns the exact same plan
        val firstStart = coordinator.startOrResume(node, candidates, random = Random(7))!!
        val resumed = coordinator.startOrResume(node, candidates, random = Random(999))!!
        assertEquals(firstStart, resumed)

        // Complete first time -> awards 50 XP
        val firstResult = coordinator.completeSession(firstStart, sessionId = "sess-first")
        assertFalse(firstResult.isReplay)
        assertEquals(50, firstResult.xpAwarded)
        assertEquals(1, levelRepo.addedXp.size)
        assertEquals(8, firstResult.leveledUpWords.size)

        // Replay the same node -> SRS updated, 0 XP awarded
        recordedSrs.clear()
        val replayPlan = coordinator.startOrResume(node, candidates, random = Random(11))!!
        coordinator.recordMatchPairsMistake(stepIndex = 0, selectedHanziWordId = "w1")
        val replayResult = coordinator.completeSession(replayPlan, sessionId = "sess-replay")

        assertTrue(replayResult.isReplay)
        assertEquals(0, replayResult.xpAwarded)
        assertEquals(1, levelRepo.addedXp.size) // addXp NOT called again
        assertEquals(8, recordedSrs.size) // SRS still updated for all 8 words
        assertTrue(recordedSrs.contains("w1" to false))
        assertTrue(replayResult.attentionWords.any { it.wordId == "w1" })
    }

    // ---------------------------------------------------------------------------------------------
    // Test Helpers & Fakes
    // ---------------------------------------------------------------------------------------------

    private fun lessonNode(id: String, section: String, pos: Int, status: String) = RoadmapNode(
        id = id,
        versionId = id,
        position = pos,
        type = "NEW_WORD",
        title = id,
        section = section,
        status = status,
        available = status != "LOCKED"
    )

    private fun wordMeta(
        id: String,
        simplified: String,
        pinyin: String,
        meaning: String,
        level: Int = 0,
        isDue: Boolean = false,
        sources: Set<LearnedWordSource> = setOf(LearnedWordSource.ROADMAP),
        section: String? = "sec-1",
        lessonId: String? = "l1",
        lastReviewedAt: Long? = 1000L,
        hasAudio: Boolean = true,
        examples: List<ReviewExampleSentence> = emptyList()
    ) = ReviewWordMetadata(
        learnedWord = LearnedWord(
            word = VocabularyEntry(id, simplified, pinyin, meaning),
            level = level,
            isDue = isDue,
            sources = sources,
            learnedAt = 1000L
        ),
        section = section,
        lessonId = lessonId,
        lastReviewedAt = lastReviewedAt,
        hasAudio = hasAudio,
        examples = examples
    )

    private class InMemoryReviewPlanStore : ReviewPlanStore {
        private val plans = mutableMapOf<String, ReviewPlan>()
        private var lastSessionWords = emptySet<String>()
        private var lastTypes = emptyMap<String, ExerciseType>()
        private val completedNodes = mutableSetOf<String>()

        override suspend fun savePlan(plan: ReviewPlan) { plans[plan.nodeId] = plan }
        override suspend fun loadPlan(nodeId: String): ReviewPlan? = plans[nodeId]
        override suspend fun clearPlan(nodeId: String) { plans.remove(nodeId) }
        override suspend fun getLastSessionWordIds(): Set<String> = lastSessionWords
        override suspend fun setLastSessionWordIds(wordIds: Set<String>) { lastSessionWords = wordIds }
        override suspend fun getLastExerciseTypes(): Map<String, ExerciseType> = lastTypes
        override suspend fun setLastExerciseTypes(types: Map<String, ExerciseType>) { lastTypes = types }
        override suspend fun isNodeCompleted(nodeId: String): Boolean = nodeId in completedNodes
        override suspend fun markNodeCompleted(nodeId: String) { completedNodes.add(nodeId) }
    }

    private class FakeStreakRepository : StreakRepository {
        var recordCalls = 0
        override fun observeDisplay(): Flow<StreakDisplay> = MutableStateFlow(StreakDisplay(0, false))
        override fun observeState(): Flow<StreakState> = MutableStateFlow(StreakState())
        override suspend fun recordActivity() { recordCalls++ }
    }

    private class FakeLevelRepository : LevelRepository {
        val addedXp = mutableListOf<Pair<Int, String>>()
        override fun observeLevel(): Flow<LevelState> = MutableStateFlow(LevelState(1, 0, 200, 0))
        override suspend fun addXp(amount: Int, sessionId: String): LevelUpResult {
            addedXp.add(amount to sessionId)
            return LevelUpResult(1, 1, false)
        }
    }
}
