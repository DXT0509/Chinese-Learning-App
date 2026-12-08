package com.example.chineselearningapp.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.domain.model.DefaultExerciseSelector
import com.example.chineselearningapp.domain.model.ExerciseSelector
import com.example.chineselearningapp.domain.model.FreePracticeCountOption
import com.example.chineselearningapp.domain.model.FreePracticeEmptyReason
import com.example.chineselearningapp.domain.model.FreePracticeFilter
import com.example.chineselearningapp.domain.model.FreePracticeMode
import com.example.chineselearningapp.domain.model.FreePracticeStep
import com.example.chineselearningapp.domain.model.FreePracticeWordFilter
import com.example.chineselearningapp.domain.model.LearnerContext
import com.example.chineselearningapp.domain.model.Lesson
import com.example.chineselearningapp.domain.model.LessonExercisesConfig
import com.example.chineselearningapp.domain.model.ListeningQuestion
import com.example.chineselearningapp.domain.model.PoolResult
import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.repository.FreePracticeRepository
import com.example.chineselearningapp.domain.repository.StreakRepository
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingRecognizer
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingStroke
import com.example.chineselearningapp.feature.roadmap.matchesPronunciationTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

data class FreePracticeUiState(
    val sheetOpen: Boolean = false,
    val filter: FreePracticeFilter = FreePracticeFilter(),
    val poolResult: PoolResult = PoolResult(emptyList(), 0, FreePracticeEmptyReason.NO_WORDS),
    val sessionOpen: Boolean = false,
    val summaryOpen: Boolean = false,
    val sessionWords: List<LearnedWord> = emptyList(),
    val currentWordIndex: Int = 0,
    val currentStep: FreePracticeStep = FreePracticeStep.LISTENING,
    val listeningQuestion: ListeningQuestion? = null,
    val strokes: List<HandwritingStroke> = emptyList(),
    val drawing: Boolean = false,
    val recognizing: Boolean = false,
    val writingResult: Boolean? = null,
    val writingFeedbackId: Int = 0,
    val writingErrorResId: Int? = null,
    val answeredWordsCount: Int = 0,
    val correctExercises: Int = 0,
    val totalExercises: Int = 0,
    val elapsedSeconds: Int = 0,
    val attentionWords: List<LearnedWord> = emptyList(),
    val streakRecorded: Boolean = false
) {
    val currentWord: LearnedWord?
        get() = sessionWords.getOrNull(currentWordIndex)

    val accuracyPercent: Int
        get() = if (totalExercises == 0) 0 else ((correctExercises * 100f) / totalExercises).toInt().coerceIn(0, 100)

    val progress: Float
        get() {
            val total = sessionWords.size.coerceAtLeast(1)
            val steps = stepsForMode(filter.mode)
            val stepIdx = steps.indexOf(currentStep).coerceAtLeast(0)
            val stepFraction = if (steps.size <= 1) 0f else stepIdx.toFloat() / steps.size.toFloat()
            return ((currentWordIndex + stepFraction) / total.toFloat()).coerceIn(0f, 1f)
        }
}

internal fun stepsForMode(mode: FreePracticeMode): List<FreePracticeStep> = when (mode) {
    FreePracticeMode.MIXED -> listOf(
        FreePracticeStep.LISTENING,
        FreePracticeStep.WRITING,
        FreePracticeStep.SPEAKING
    )
    FreePracticeMode.LISTENING -> listOf(FreePracticeStep.LISTENING)
    FreePracticeMode.WRITING -> listOf(FreePracticeStep.WRITING)
    FreePracticeMode.SPEAKING -> listOf(FreePracticeStep.SPEAKING)
}

class FreePracticeViewModel(
    private val freePracticeRepository: FreePracticeRepository,
    private val learnedWordsProvider: () -> List<LearnedWord>,
    private val appPreferences: AppPreferences? = null,
    private val streakRepository: StreakRepository? = null,
    private val recognizer: HandwritingRecognizer? = null,
    private val exerciseSelector: ExerciseSelector = DefaultExerciseSelector(),
    private val random: Random = Random.Default,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val mutableState = MutableStateFlow(FreePracticeUiState())
    val state = mutableState.asStateFlow()

    private var sessionStartMillis: Long = 0L
    private var currentStepHadError: Boolean = false
    private var questionSeed: Int = 0
    private val answeredWordIds = mutableSetOf<String>()

    init {
        if (appPreferences != null) {
            viewModelScope.launch {
                appPreferences.freePracticeFilter.collect { savedFilter ->
                    if (!mutableState.value.sessionOpen) {
                        val pool = freePracticeRepository.pool(savedFilter)
                        mutableState.value = mutableState.value.copy(
                            filter = savedFilter,
                            poolResult = pool
                        )
                    }
                }
            }
        } else {
            refreshPool()
        }
    }

    fun refreshPool() {
        val current = mutableState.value
        val pool = freePracticeRepository.pool(current.filter)
        mutableState.value = current.copy(poolResult = pool)
    }

    fun openSheet() {
        val current = mutableState.value
        val pool = freePracticeRepository.pool(current.filter)
        mutableState.value = current.copy(sheetOpen = true, poolResult = pool)
    }

    fun closeSheet() {
        mutableState.value = mutableState.value.copy(sheetOpen = false)
    }

    fun updateCountOption(option: FreePracticeCountOption) {
        updateFilter(mutableState.value.filter.copy(countOption = option))
    }

    fun updateWordFilter(wordFilter: FreePracticeWordFilter) {
        updateFilter(mutableState.value.filter.copy(wordFilter = wordFilter))
    }

    fun updateMode(mode: FreePracticeMode) {
        updateFilter(mutableState.value.filter.copy(mode = mode))
    }

    private fun updateFilter(newFilter: FreePracticeFilter) {
        val pool = freePracticeRepository.pool(newFilter)
        mutableState.value = mutableState.value.copy(
            filter = newFilter,
            poolResult = pool
        )
        if (appPreferences != null) {
            viewModelScope.launch {
                runCatching { appPreferences.setFreePracticeFilter(newFilter) }
            }
        }
    }

    fun startSession() {
        val current = mutableState.value
        val pool = freePracticeRepository.pool(current.filter)
        if (pool.words.isEmpty()) {
            mutableState.value = current.copy(poolResult = pool)
            return
        }
        val selectedWords = freePracticeRepository.selectWords(
            pool = pool.words,
            countOption = current.filter.countOption,
            random = random
        )
        if (selectedWords.isEmpty()) {
            mutableState.value = current.copy(poolResult = pool)
            return
        }

        val firstStep = stepsForMode(current.filter.mode).first()
        val firstWord = selectedWords.first()
        sessionStartMillis = nowMillisProvider()
        currentStepHadError = false
        answeredWordIds.clear()

        val listeningQuestion = if (firstStep == FreePracticeStep.LISTENING) {
            buildListeningQuestion(firstWord, 0)
        } else null

        mutableState.value = current.copy(
            sheetOpen = false,
            poolResult = pool,
            sessionOpen = true,
            summaryOpen = false,
            sessionWords = selectedWords,
            currentWordIndex = 0,
            currentStep = firstStep,
            listeningQuestion = listeningQuestion,
            strokes = emptyList(),
            drawing = false,
            recognizing = false,
            writingResult = null,
            writingFeedbackId = 0,
            writingErrorResId = null,
            answeredWordsCount = 0,
            correctExercises = 0,
            totalExercises = 0,
            elapsedSeconds = 0,
            attentionWords = emptyList(),
            streakRecorded = false
        )
    }

    fun practiceAgain() {
        startSession()
    }

    fun leaveSession() {
        mutableState.value = mutableState.value.copy(
            sessionOpen = false,
            summaryOpen = false,
            sessionWords = emptyList(),
            strokes = emptyList(),
            drawing = false,
            recognizing = false,
            writingResult = null,
            writingErrorResId = null,
            listeningQuestion = null
        )
        refreshPool()
    }

    fun onListeningChecked(isCorrect: Boolean) {
        val word = mutableState.value.currentWord ?: return
        currentStepHadError = !isCorrect
        recordWordAnswered(word)
    }

    fun onListeningContinue() {
        completeCurrentStep(skipped = false)
    }

    fun beginStroke() {
        mutableState.value = mutableState.value.copy(drawing = true, writingErrorResId = null)
    }

    fun endStroke(stroke: HandwritingStroke?) {
        val updated = if (stroke != null && stroke.isValid) {
            mutableState.value.strokes + stroke
        } else {
            mutableState.value.strokes
        }
        mutableState.value = mutableState.value.copy(
            strokes = updated,
            drawing = false,
            writingResult = null
        )
    }

    fun undoStroke() {
        val current = mutableState.value
        if (current.recognizing || current.drawing) return
        mutableState.value = current.copy(
            strokes = current.strokes.dropLast(1),
            writingResult = null
        )
    }

    fun clearInk() {
        mutableState.value = mutableState.value.copy(
            strokes = emptyList(),
            writingResult = null,
            writingErrorResId = null
        )
    }

    fun clearWritingResult() {
        mutableState.value = mutableState.value.copy(writingResult = null)
    }

    fun checkWriting() {
        val snapshot = mutableState.value
        val targetWord = snapshot.currentWord ?: return
        val ink = snapshot.strokes
        if (snapshot.recognizing || snapshot.drawing || snapshot.writingResult == true || ink.isEmpty()) return

        val engine = recognizer ?: run {
            mutableState.value = snapshot.copy(writingErrorResId = R.string.roadmap_recognition_error)
            return
        }

        mutableState.value = snapshot.copy(recognizing = true, writingResult = null, writingErrorResId = null)
        viewModelScope.launch {
            try {
                engine.prepareModel {}
                val results = engine.recognize(ink)
                val latest = mutableState.value
                if (!latest.sessionOpen || latest.currentWord?.wordId != targetWord.wordId) return@launch
                val correct = results.firstOrNull() == targetWord.simplified
                if (!correct) {
                    currentStepHadError = true
                }
                recordWordAnswered(targetWord)
                mutableState.value = latest.copy(
                    recognizing = false,
                    writingResult = correct,
                    writingFeedbackId = latest.writingFeedbackId + 1
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(
                    recognizing = false,
                    writingErrorResId = R.string.roadmap_recognition_error,
                    writingResult = null
                )
            }
        }
    }

    fun onWritingContinue() {
        completeCurrentStep(skipped = false)
    }

    fun onWritingSkip() {
        currentStepHadError = true
        mutableState.value.currentWord?.let(::recordWordAnswered)
        completeCurrentStep(skipped = true)
    }

    fun onPronunciationResult(candidates: List<String>, @Suppress("UNUSED_PARAMETER") durationMs: Int) {
        val word = mutableState.value.currentWord ?: return
        val matched = candidates.any { matchesPronunciationTarget(it, word.simplified) }
        if (!matched) {
            currentStepHadError = true
        }
        recordWordAnswered(word)
    }

    fun onPronunciationNext() {
        completeCurrentStep(skipped = false)
    }

    fun onPronunciationSkip() {
        currentStepHadError = true
        mutableState.value.currentWord?.let(::recordWordAnswered)
        completeCurrentStep(skipped = true)
    }

    private fun recordWordAnswered(word: LearnedWord) {
        val firstAnswerForWord = answeredWordIds.add(word.wordId)
        val current = mutableState.value
        val newAnsweredCount = if (firstAnswerForWord) answeredWordIds.size else current.answeredWordsCount
        val shouldRecordStreak = !current.streakRecorded && newAnsweredCount >= 1
        mutableState.value = current.copy(
            answeredWordsCount = newAnsweredCount,
            streakRecorded = current.streakRecorded || shouldRecordStreak
        )
        if (shouldRecordStreak && streakRepository != null) {
            viewModelScope.launch {
                runCatching { streakRepository.recordActivity() }
            }
        }
    }

    private fun completeCurrentStep(skipped: Boolean) {
        val current = mutableState.value
        val word = current.currentWord ?: return
        val wasCorrect = !skipped && !currentStepHadError
        val updatedAttention = if (wasCorrect || current.attentionWords.any { it.wordId == word.wordId }) {
            current.attentionWords
        } else {
            current.attentionWords + word
        }
        val newCorrect = current.correctExercises + if (wasCorrect) 1 else 0
        val newTotal = current.totalExercises + 1

        val steps = stepsForMode(current.filter.mode)
        val stepIndex = steps.indexOf(current.currentStep)
        val nextStepIndex = stepIndex + 1

        currentStepHadError = false

        if (nextStepIndex < steps.size) {
            val nextStep = steps[nextStepIndex]
            val listeningQ = if (nextStep == FreePracticeStep.LISTENING) {
                buildListeningQuestion(word, current.currentWordIndex)
            } else null
            mutableState.value = current.copy(
                currentStep = nextStep,
                listeningQuestion = listeningQ,
                strokes = emptyList(),
                drawing = false,
                recognizing = false,
                writingResult = null,
                writingErrorResId = null,
                correctExercises = newCorrect,
                totalExercises = newTotal,
                attentionWords = updatedAttention
            )
            return
        }

        val nextWordIndex = current.currentWordIndex + 1
        if (nextWordIndex < current.sessionWords.size) {
            val nextWord = current.sessionWords[nextWordIndex]
            val firstStep = steps.first()
            val listeningQ = if (firstStep == FreePracticeStep.LISTENING) {
                buildListeningQuestion(nextWord, nextWordIndex)
            } else null
            mutableState.value = current.copy(
                currentWordIndex = nextWordIndex,
                currentStep = firstStep,
                listeningQuestion = listeningQ,
                strokes = emptyList(),
                drawing = false,
                recognizing = false,
                writingResult = null,
                writingErrorResId = null,
                correctExercises = newCorrect,
                totalExercises = newTotal,
                attentionWords = updatedAttention
            )
        } else {
            val elapsedSec = ((nowMillisProvider() - sessionStartMillis) / 1000L).toInt().coerceAtLeast(1)
            mutableState.value = current.copy(
                summaryOpen = true,
                elapsedSeconds = elapsedSec,
                strokes = emptyList(),
                drawing = false,
                recognizing = false,
                writingResult = null,
                writingErrorResId = null,
                listeningQuestion = null,
                correctExercises = newCorrect,
                totalExercises = newTotal,
                attentionWords = updatedAttention
            )
        }
    }

    private fun buildListeningQuestion(word: LearnedWord, index: Int): ListeningQuestion {
        val target = Word(
            hanzi = word.simplified,
            pinyin = word.pinyin,
            reading = null,
            meaning = word.meaning,
            partOfSpeech = null,
            notes = null
        )
        val allLearned = learnedWordsProvider().map {
            com.example.chineselearningapp.domain.model.LearnedWord(
                word = Word(
                    hanzi = it.simplified,
                    pinyin = it.pinyin,
                    reading = null,
                    meaning = it.meaning,
                    partOfSpeech = null,
                    notes = null
                ),
                masteryLevel = it.level,
                isDueForReview = it.isDue,
                learnedAt = it.learnedAt
            )
        }
        val lesson = Lesson(
            id = "free_${word.wordId}_$index",
            words = listOf(target),
            exercises = LessonExercisesConfig(skipSecond = true),
            attemptIndex = questionSeed++
        )
        val context = LearnerContext(learnedRoadmapWords = allLearned)
        return exerciseSelector.selectListening(lesson, context).first()
    }
}
