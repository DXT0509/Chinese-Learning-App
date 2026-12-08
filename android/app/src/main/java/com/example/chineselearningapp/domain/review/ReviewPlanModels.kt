package com.example.chineselearningapp.domain.review

import com.example.chineselearningapp.domain.model.RoadmapNode
import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.vocabulary.LearnedWord

object ReviewNodeConfig {
    const val lessonsPerReview: Int = 3
    const val sessionSize: Int = 8
    const val minSessionSize: Int = 3
    const val maxRetryWords: Int = 4
    const val minSteps: Int = 10
    const val maxSteps: Int = 14
    const val baseXp: Int = 50
}

enum class ExerciseType {
    LISTENING_CHOICE,
    MEANING_CHOICE,
    MATCH_PAIRS,
    PINYIN_INPUT,
    TONE_CHOICE,
    WRITING_MEMORY,
    PRONUNCIATION,
    FILL_BLANK,
    SENTENCE_ORDER
}

enum class MeaningChoiceDirection {
    HANZI_TO_MEANING,
    MEANING_TO_HANZI
}

enum class MatchPairsMode {
    HANZI_MEANING,
    HANZI_PINYIN,
    AUDIO_HANZI
}

data class MatchPairItem(
    val wordId: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: String
)

sealed interface ReviewStepPayload {
    data class ListeningChoice(
        val answerWordId: String,
        val options: List<Word>
    ) : ReviewStepPayload

    data class MeaningChoice(
        val answerWordId: String,
        val direction: MeaningChoiceDirection,
        val options: List<Word>
    ) : ReviewStepPayload

    data class MatchPairs(
        val mode: MatchPairsMode,
        val pairs: List<MatchPairItem>
    ) : ReviewStepPayload

    data class PinyinInput(
        val wordId: String,
        val expectedPinyin: String
    ) : ReviewStepPayload

    data class ToneChoice(
        val wordId: String,
        val syllable: String,
        val correctTone: Int,
        val options: List<Int> = listOf(1, 2, 3, 4)
    ) : ReviewStepPayload

    data class WritingMemory(
        val wordId: String,
        val targetHanzi: String
    ) : ReviewStepPayload

    data class Pronunciation(
        val wordId: String,
        val targetHanzi: String,
        val expectedPinyin: String
    ) : ReviewStepPayload

    data class FillBlank(
        val wordId: String,
        val sentence: String,
        val blankedSentence: String,
        val pinyin: String,
        val vietnamese: String,
        val options: List<String> = emptyList()
    ) : ReviewStepPayload

    data class SentenceOrder(
        val wordId: String,
        val sentence: String,
        val pinyin: String,
        val vietnamese: String,
        val shuffledTokens: List<String>
    ) : ReviewStepPayload
}

data class ReviewWord(
    val word: LearnedWord,
    val isNew: Boolean,
    val levelBefore: Int
)

data class ReviewStep(
    val type: ExerciseType,
    val wordIds: List<String>,
    val payload: ReviewStepPayload,
    val isRetry: Boolean = false
)

data class ReviewPlan(
    val nodeId: String,
    val words: List<ReviewWord>,
    val steps: List<ReviewStep>
)

data class ReviewExampleSentence(
    val simplified: String,
    val pinyin: String,
    val vietnamese: String,
    val constituentWords: List<String>
)

data class ReviewWordMetadata(
    val learnedWord: LearnedWord,
    val section: String? = null,
    val lessonId: String? = null,
    val lastReviewedAt: Long? = null,
    val hasAudio: Boolean = true,
    val examples: List<ReviewExampleSentence> = emptyList(),
    val lastExerciseType: ExerciseType? = null
) {
    val wordId: String get() = learnedWord.wordId
    val simplified: String get() = learnedWord.simplified
    val pinyin: String get() = learnedWord.pinyin
    val meaning: String get() = learnedWord.meaning
    val level: Int get() = learnedWord.level
    val isDue: Boolean get() = learnedWord.isDue
}

data class ReviewNodePlacement(
    val node: RoadmapNode,
    val coveredLessonIds: List<String> = emptyList()
)

data class ReviewPlanningNode(
    val nodeId: String,
    val section: String,
    val newWordIds: List<String>
)

data class ReviewSessionWordOutcome(
    val wordId: String,
    val passed: Boolean,
    val levelBefore: Int,
    val levelAfter: Int
)

data class ReviewSessionResult(
    val nodeId: String,
    val sessionId: String,
    val wordResults: List<ReviewSessionWordOutcome>,
    val leveledUpWords: List<ReviewSessionWordOutcome>,
    val attentionWords: List<ReviewSessionWordOutcome>,
    val mistakeCount: Int,
    val xpAwarded: Int,
    val isReplay: Boolean
)
