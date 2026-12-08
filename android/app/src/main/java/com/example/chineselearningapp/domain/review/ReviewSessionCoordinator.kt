package com.example.chineselearningapp.domain.review

import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.model.calculateReviewXp
import com.example.chineselearningapp.domain.repository.LevelRepository
import com.example.chineselearningapp.domain.repository.StreakRepository
import kotlin.random.Random

/**
 * Coordinates the lifecycle of a group review session:
 * - Persists/resumes in-progress plans
 * - Records streak activity on first answered question
 * - Tracks first-attempt mistakes (retry round does not rescue SRS)
 * - Updates SRS via [SrsRecorder] and awards idempotent XP only on first node completion
 */
class ReviewSessionCoordinator(
    private val planner: ReviewSessionPlanner,
    private val planStore: ReviewPlanStore,
    private val srsRecorder: SrsRecorder,
    private val streakRepository: StreakRepository? = null,
    private val levelRepository: LevelRepository? = null
) {
    private val failedWordIds = linkedSetOf<String>()
    private val mistakeKeys = linkedSetOf<String>()
    private var streakRecorded = false

    suspend fun startOrResume(
        node: ReviewPlanningNode,
        candidates: List<ReviewWordMetadata>,
        allLearnedWords: Set<String> = candidates.flatMap { listOf(it.wordId, it.simplified) }.toSet(),
        hasMicPermission: Boolean = true,
        distractorPool: List<Word> = emptyList(),
        random: Random = Random.Default
    ): ReviewPlan? {
        resetSessionTracking()
        val existing = planStore.loadPlan(node.nodeId)
        if (existing != null) {
            return existing
        }

        val lastWordIds = planStore.getLastSessionWordIds()
        val lastTypes = planStore.getLastExerciseTypes()
        val plan = planner.planSession(
            node = node,
            candidates = candidates,
            allLearnedWords = allLearnedWords,
            hasMicPermission = hasMicPermission,
            lastReviewSessionWordIds = lastWordIds,
            lastExerciseTypes = lastTypes,
            distractorPool = distractorPool,
            random = random
        ) ?: return null

        planStore.savePlan(plan)
        return plan
    }

    suspend fun recordStepAnswer(
        stepIndex: Int,
        wordId: String,
        correct: Boolean,
        isRetry: Boolean = false
    ) {
        ensureStreakRecorded()
        if (!isRetry && !correct) {
            failedWordIds.add(wordId)
            mistakeKeys.add("step:$stepIndex")
        }
    }

    suspend fun recordMatchPairsMistake(
        stepIndex: Int,
        selectedHanziWordId: String
    ) {
        ensureStreakRecorded()
        if (failedWordIds.add(selectedHanziWordId)) {
            mistakeKeys.add("mp:$stepIndex:$selectedHanziWordId")
        }
    }

    suspend fun recordMatchPairsCompleted() {
        ensureStreakRecorded()
    }

    fun buildRetryRound(
        wordsById: Map<String, ReviewWordMetadata>,
        distractorPool: List<Word> = emptyList(),
        random: Random = Random.Default
    ): List<ReviewStep> = planner.buildRetrySteps(
        failedWordIds = failedWordIds.toList(),
        wordsById = wordsById,
        distractorPool = distractorPool,
        random = random
    )

    suspend fun completeSession(
        plan: ReviewPlan,
        sessionId: String
    ): ReviewSessionResult {
        val outcomes = plan.words.map { rw ->
            val wordId = rw.word.wordId
            val passed = wordId !in failedWordIds
            val levelAfter = srsRecorder.record(wordId, passed)
            ReviewSessionWordOutcome(
                wordId = wordId,
                passed = passed,
                levelBefore = rw.levelBefore,
                levelAfter = levelAfter
            )
        }

        val leveledUp = outcomes.filter { it.levelAfter > it.levelBefore }
        val attention = outcomes.filter { !it.passed || it.levelAfter < it.levelBefore }

        val isReplay = planStore.isNodeCompleted(plan.nodeId)
        val totalMistakes = mistakeKeys.size
        val xpAwarded = if (isReplay) {
            0
        } else {
            val xp = calculateReviewXp(totalMistakes, ReviewNodeConfig.baseXp)
            if (xp > 0) {
                levelRepository?.addXp(xp, sessionId)
            }
            planStore.markNodeCompleted(plan.nodeId)
            xp
        }

        // Update planner memory for future sessions
        planStore.setLastSessionWordIds(plan.words.map { it.word.wordId }.toSet())
        val updatedTypes = planStore.getLastExerciseTypes().toMutableMap()
        for (step in plan.steps) {
            if (!step.isRetry) {
                for (wordId in step.wordIds) {
                    updatedTypes[wordId] = step.type
                }
            }
        }
        planStore.setLastExerciseTypes(updatedTypes)
        planStore.clearPlan(plan.nodeId)

        return ReviewSessionResult(
            nodeId = plan.nodeId,
            sessionId = sessionId,
            wordResults = outcomes,
            leveledUpWords = leveledUp,
            attentionWords = attention,
            mistakeCount = totalMistakes,
            xpAwarded = xpAwarded,
            isReplay = isReplay
        )
    }

    private suspend fun ensureStreakRecorded() {
        if (!streakRecorded) {
            streakRecorded = true
            streakRepository?.recordActivity()
        }
    }

    private fun resetSessionTracking() {
        failedWordIds.clear()
        mistakeKeys.clear()
        streakRecorded = false
    }
}
