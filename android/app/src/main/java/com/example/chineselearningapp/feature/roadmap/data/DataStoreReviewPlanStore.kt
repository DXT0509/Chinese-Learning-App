package com.example.chineselearningapp.feature.roadmap.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.chineselearningapp.core.datastore.appPreferences
import com.example.chineselearningapp.domain.model.VocabularyEntry
import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.review.ExerciseType
import com.example.chineselearningapp.domain.review.MatchPairItem
import com.example.chineselearningapp.domain.review.MatchPairsMode
import com.example.chineselearningapp.domain.review.MeaningChoiceDirection
import com.example.chineselearningapp.domain.review.ReviewPlan
import com.example.chineselearningapp.domain.review.ReviewPlanStore
import com.example.chineselearningapp.domain.review.ReviewStep
import com.example.chineselearningapp.domain.review.ReviewStepPayload
import com.example.chineselearningapp.domain.review.ReviewWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore-backed implementation of [ReviewPlanStore] for persisting in-progress
 * group review plans, last session word IDs, last exercise types, and completed node IDs.
 */
@Singleton
class DataStoreReviewPlanStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ReviewPlanStore {

    private val gson = Gson()

    private val lastSessionWordsKey = stringSetPreferencesKey("review_last_session_word_ids")
    private val lastExerciseTypesKey = stringPreferencesKey("review_last_exercise_types")
    private val completedNodesKey = stringSetPreferencesKey("review_completed_node_ids")

    private fun planKey(nodeId: String) = stringPreferencesKey("review_active_plan_$nodeId")

    override suspend fun savePlan(plan: ReviewPlan) {
        val dto = plan.toDto()
        val json = gson.toJson(dto)
        context.appPreferences.edit { prefs ->
            prefs[planKey(plan.nodeId)] = json
        }
    }

    override suspend fun loadPlan(nodeId: String): ReviewPlan? {
        val prefs = context.appPreferences.data.first()
        val json = prefs[planKey(nodeId)] ?: return null
        return runCatching {
            gson.fromJson(json, ReviewPlanDto::class.java)?.toDomain()
        }.getOrNull()
    }

    override suspend fun clearPlan(nodeId: String) {
        context.appPreferences.edit { prefs ->
            prefs.remove(planKey(nodeId))
        }
    }

    override suspend fun getLastSessionWordIds(): Set<String> {
        return context.appPreferences.data.first()[lastSessionWordsKey].orEmpty()
    }

    override suspend fun setLastSessionWordIds(wordIds: Set<String>) {
        context.appPreferences.edit { prefs ->
            prefs[lastSessionWordsKey] = wordIds
        }
    }

    override suspend fun getLastExerciseTypes(): Map<String, ExerciseType> {
        val json = context.appPreferences.data.first()[lastExerciseTypesKey] ?: return emptyMap()
        val type = object : TypeToken<Map<String, String>>() {}.type
        val raw: Map<String, String> = runCatching {
            gson.fromJson<Map<String, String>>(json, type)
        }.getOrNull() ?: return emptyMap()

        return raw.mapNotNull { (wordId, typeName) ->
            ExerciseType.entries.firstOrNull { it.name == typeName }?.let { wordId to it }
        }.toMap()
    }

    override suspend fun setLastExerciseTypes(types: Map<String, ExerciseType>) {
        val raw = types.mapValues { it.value.name }
        val json = gson.toJson(raw)
        context.appPreferences.edit { prefs ->
            prefs[lastExerciseTypesKey] = json
        }
    }

    override suspend fun isNodeCompleted(nodeId: String): Boolean {
        return nodeId in context.appPreferences.data.first()[completedNodesKey].orEmpty()
    }

    override suspend fun markNodeCompleted(nodeId: String) {
        context.appPreferences.edit { prefs ->
            val current = prefs[completedNodesKey].orEmpty()
            prefs[completedNodesKey] = current + nodeId
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Serialization DTOs (avoids Gson sealed-interface issues)
// -------------------------------------------------------------------------------------------------

private data class ReviewPlanDto(
    val nodeId: String,
    val words: List<ReviewWordDto>,
    val steps: List<ReviewStepDto>
)

private data class ReviewWordDto(
    val wordId: String,
    val simplified: String,
    val pinyin: String,
    val meaning: String,
    val level: Int,
    val isDue: Boolean,
    val sources: List<String>,
    val learnedAt: Long,
    val isNew: Boolean,
    val levelBefore: Int
)

private data class ReviewStepDto(
    val type: String,
    val wordIds: List<String>,
    val isRetry: Boolean,
    val answerWordId: String? = null,
    val direction: String? = null,
    val options: List<Word>? = null,
    val matchMode: String? = null,
    val pairs: List<MatchPairItem>? = null,
    val expectedPinyin: String? = null,
    val syllable: String? = null,
    val correctTone: Int? = null,
    val toneOptions: List<Int>? = null,
    val targetHanzi: String? = null,
    val sentence: String? = null,
    val blankedSentence: String? = null,
    val vietnamese: String? = null,
    val stringOptions: List<String>? = null
)

private fun ReviewPlan.toDto(): ReviewPlanDto = ReviewPlanDto(
    nodeId = nodeId,
    words = words.map { rw ->
        ReviewWordDto(
            wordId = rw.word.wordId,
            simplified = rw.word.simplified,
            pinyin = rw.word.pinyin,
            meaning = rw.word.meaning,
            level = rw.word.level,
            isDue = rw.word.isDue,
            sources = rw.word.sources.map { it.name },
            learnedAt = rw.word.learnedAt,
            isNew = rw.isNew,
            levelBefore = rw.levelBefore
        )
    },
    steps = steps.map { step ->
        when (val p = step.payload) {
            is ReviewStepPayload.ListeningChoice -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                answerWordId = p.answerWordId,
                options = p.options
            )
            is ReviewStepPayload.MeaningChoice -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                answerWordId = p.answerWordId,
                direction = p.direction.name,
                options = p.options
            )
            is ReviewStepPayload.MatchPairs -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                matchMode = p.mode.name,
                pairs = p.pairs
            )
            is ReviewStepPayload.PinyinInput -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                expectedPinyin = p.expectedPinyin
            )
            is ReviewStepPayload.ToneChoice -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                syllable = p.syllable,
                correctTone = p.correctTone,
                toneOptions = p.options
            )
            is ReviewStepPayload.WritingMemory -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                targetHanzi = p.targetHanzi
            )
            is ReviewStepPayload.Pronunciation -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                targetHanzi = p.targetHanzi,
                expectedPinyin = p.expectedPinyin
            )
            is ReviewStepPayload.FillBlank -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                sentence = p.sentence,
                blankedSentence = p.blankedSentence,
                expectedPinyin = p.pinyin,
                vietnamese = p.vietnamese,
                stringOptions = p.options
            )
            is ReviewStepPayload.SentenceOrder -> ReviewStepDto(
                type = step.type.name,
                wordIds = step.wordIds,
                isRetry = step.isRetry,
                sentence = p.sentence,
                expectedPinyin = p.pinyin,
                vietnamese = p.vietnamese,
                stringOptions = p.shuffledTokens
            )
        }
    }
)

private fun ReviewPlanDto.toDomain(): ReviewPlan = ReviewPlan(
    nodeId = nodeId,
    words = words.map { dto ->
        ReviewWord(
            word = LearnedWord(
                word = VocabularyEntry(
                    id = dto.wordId,
                    simplified = dto.simplified,
                    pinyin = dto.pinyin,
                    vietnameseMeaning = dto.meaning
                ),
                level = dto.level,
                isDue = dto.isDue,
                sources = dto.sources.mapNotNull { name ->
                    LearnedWordSource.entries.firstOrNull { it.name == name }
                }.toSet(),
                learnedAt = dto.learnedAt
            ),
            isNew = dto.isNew,
            levelBefore = dto.levelBefore
        )
    },
    steps = steps.map { dto ->
        val type = ExerciseType.valueOf(dto.type)
        val firstWordId = dto.wordIds.firstOrNull().orEmpty()
        val payload: ReviewStepPayload = when (type) {
            ExerciseType.LISTENING_CHOICE -> ReviewStepPayload.ListeningChoice(
                answerWordId = dto.answerWordId ?: firstWordId,
                options = dto.options.orEmpty()
            )
            ExerciseType.MEANING_CHOICE -> ReviewStepPayload.MeaningChoice(
                answerWordId = dto.answerWordId ?: firstWordId,
                direction = dto.direction?.let { MeaningChoiceDirection.valueOf(it) }
                    ?: MeaningChoiceDirection.HANZI_TO_MEANING,
                options = dto.options.orEmpty()
            )
            ExerciseType.MATCH_PAIRS -> ReviewStepPayload.MatchPairs(
                mode = dto.matchMode?.let { MatchPairsMode.valueOf(it) }
                    ?: MatchPairsMode.HANZI_MEANING,
                pairs = dto.pairs.orEmpty()
            )
            ExerciseType.PINYIN_INPUT -> ReviewStepPayload.PinyinInput(
                wordId = firstWordId,
                expectedPinyin = dto.expectedPinyin.orEmpty()
            )
            ExerciseType.TONE_CHOICE -> ReviewStepPayload.ToneChoice(
                wordId = firstWordId,
                syllable = dto.syllable.orEmpty(),
                correctTone = dto.correctTone ?: 1,
                options = dto.toneOptions ?: listOf(1, 2, 3, 4)
            )
            ExerciseType.WRITING_MEMORY -> ReviewStepPayload.WritingMemory(
                wordId = firstWordId,
                targetHanzi = dto.targetHanzi.orEmpty()
            )
            ExerciseType.PRONUNCIATION -> ReviewStepPayload.Pronunciation(
                wordId = firstWordId,
                targetHanzi = dto.targetHanzi.orEmpty(),
                expectedPinyin = dto.expectedPinyin.orEmpty()
            )
            ExerciseType.FILL_BLANK -> ReviewStepPayload.FillBlank(
                wordId = firstWordId,
                sentence = dto.sentence.orEmpty(),
                blankedSentence = dto.blankedSentence.orEmpty(),
                pinyin = dto.expectedPinyin.orEmpty(),
                vietnamese = dto.vietnamese.orEmpty(),
                options = dto.stringOptions.orEmpty()
            )
            ExerciseType.SENTENCE_ORDER -> ReviewStepPayload.SentenceOrder(
                wordId = firstWordId,
                sentence = dto.sentence.orEmpty(),
                pinyin = dto.expectedPinyin.orEmpty(),
                vietnamese = dto.vietnamese.orEmpty(),
                shuffledTokens = dto.stringOptions.orEmpty()
            )
        }
        ReviewStep(
            type = type,
            wordIds = dto.wordIds,
            payload = payload,
            isRetry = dto.isRetry
        )
    }
)
