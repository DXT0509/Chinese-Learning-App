package com.example.chineselearningapp.domain.review

/**
 * Delegates SRS mastery updates to the existing SRS logic without duplicating level-up/down rules.
 */
fun interface SrsRecorder {
    /**
     * Records a word's review result (`passed`) and returns the resulting mastery level (0..5).
     */
    suspend fun record(wordId: String, passed: Boolean): Int
}

/**
 * Persistence contract for in-progress group review plans and cross-session planner memory.
 */
interface ReviewPlanStore {
    suspend fun savePlan(plan: ReviewPlan)
    suspend fun loadPlan(nodeId: String): ReviewPlan?
    suspend fun clearPlan(nodeId: String)

    suspend fun getLastSessionWordIds(): Set<String>
    suspend fun setLastSessionWordIds(wordIds: Set<String>)

    suspend fun getLastExerciseTypes(): Map<String, ExerciseType>
    suspend fun setLastExerciseTypes(types: Map<String, ExerciseType>)

    suspend fun isNodeCompleted(nodeId: String): Boolean
    suspend fun markNodeCompleted(nodeId: String)
}
