package com.example.chineselearningapp.feature.roadmap

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.chineselearningapp.domain.model.ListeningQuestion
import com.example.chineselearningapp.domain.model.RoadmapWord
import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.review.ReviewPlan
import com.example.chineselearningapp.domain.review.ReviewSessionCoordinator
import com.example.chineselearningapp.domain.review.ReviewSessionResult
import com.example.chineselearningapp.domain.review.ReviewStep
import com.example.chineselearningapp.domain.review.ReviewStepPayload
import com.example.chineselearningapp.domain.review.ReviewWordMetadata
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingRecognizer
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingStroke
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ReviewPlanFlow(
    plan: ReviewPlan,
    wordsById: Map<String, ReviewWordMetadata>,
    isReplay: Boolean,
    coordinator: ReviewSessionCoordinator? = null,
    distractorPool: List<Word> = emptyList(),
    recognizer: HandwritingRecognizer? = null,
    onBack: () -> Unit,
    onFinish: (ReviewSessionResult?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val sessionId = rememberSaveable(plan.nodeId) { UUID.randomUUID().toString() }

    var started by rememberSaveable(plan.nodeId) { mutableStateOf(false) }
    val activeSteps = remember(plan.nodeId) {
        mutableStateListOf<ReviewStep>().apply { addAll(plan.steps) }
    }
    var stepIndex by rememberSaveable(plan.nodeId) { mutableIntStateOf(0) }
    var retryAppended by rememberSaveable(plan.nodeId) { mutableStateOf(false) }
    var completing by remember { mutableStateOf(false) }

    if (!started) {
        ReviewIntroScreen(
            plan = plan,
            isReplay = isReplay,
            onStart = { started = true },
            onBack = onBack,
            modifier = modifier
        )
        return
    }

    val currentStep = activeSteps.getOrNull(stepIndex)
    if (currentStep == null || completing) {
        return
    }

    val progress = (stepIndex + 1).toFloat() / activeSteps.size.coerceAtLeast(1)
    val stepKey = "${plan.nodeId}:$stepIndex:${currentStep.type}:${currentStep.isRetry}"

    fun handleBack() {
        if (stepIndex > 0) {
            stepIndex--
        } else {
            started = false
        }
    }

    fun recordStep(wordId: String, correct: Boolean) {
        scope.launch {
            coordinator?.recordStepAnswer(
                stepIndex = stepIndex,
                wordId = wordId,
                correct = correct,
                isRetry = currentStep.isRetry
            )
        }
    }

    fun advanceStep() {
        if (stepIndex < activeSteps.lastIndex) {
            stepIndex++
        } else if (!retryAppended) {
            retryAppended = true
            val retrySteps = coordinator?.buildRetryRound(
                wordsById = wordsById,
                distractorPool = distractorPool
            ).orEmpty()
            if (retrySteps.isNotEmpty()) {
                activeSteps.addAll(retrySteps)
                stepIndex++
            } else {
                completing = true
                scope.launch {
                    val result = coordinator?.completeSession(plan, sessionId)
                    onFinish(result)
                }
            }
        } else {
            completing = true
            scope.launch {
                val result = coordinator?.completeSession(plan, sessionId)
                onFinish(result)
            }
        }
    }

    val retryStatus: @Composable () -> Unit = {
        if (currentStep.isRetry) {
            ReviewRetryBadge(modifier = Modifier.padding(bottom = 4.dp))
        }
    }

    when (val payload = currentStep.payload) {
        is ReviewStepPayload.ListeningChoice -> {
            val meta = wordsById[payload.answerWordId]
            val answerWord = remember(stepKey, payload.answerWordId) {
                meta?.toDomainWord()
                    ?: payload.options.firstOrNull()
                    ?: Word(hanzi = "", pinyin = "", reading = null, meaning = "", partOfSpeech = null, notes = null, audioId = null, audio = null)
            }
            val question = remember(stepKey) {
                ListeningQuestion(
                    questionIndex = stepIndex,
                    questionCount = 1,
                    answerWord = answerWord,
                    options = payload.options
                )
            }
            ListeningChoiceScreen(
                question = question,
                onAnswerChecked = { isCorrect -> recordStep(payload.answerWordId, isCorrect) },
                onContinue = ::advanceStep,
                onBack = ::handleBack,
                modifier = modifier,
                progress = progress,
                onKnownWord = {},
                onLeaveLesson = onBack,
                showKnownWordOption = false,
                leaveOptionText = "Rời phiên ôn",
                leaveOptionSubtitle = "Tiến độ phiên ôn sẽ không được lưu",
                leaveDialogTitle = "Rời phiên ôn?",
                leaveDialogMessage = "Tiến độ phiên ôn này sẽ không được lưu.",
                status = retryStatus
            )
        }

        is ReviewStepPayload.MeaningChoice -> {
            val meta = wordsById[payload.answerWordId]
            val answerWord = remember(stepKey, payload.answerWordId) {
                meta?.toDomainWord()
                    ?: payload.options.firstOrNull()
                    ?: Word(hanzi = "", pinyin = "", reading = null, meaning = "", partOfSpeech = null, notes = null, audioId = null, audio = null)
            }
            MeaningChoiceScreen(
                answerWord = answerWord,
                payload = payload,
                stepKey = stepKey,
                progress = progress,
                canGoBack = true,
                isRetry = currentStep.isRetry,
                onAnswerChecked = { isCorrect -> recordStep(payload.answerWordId, isCorrect) },
                onContinue = ::advanceStep,
                onBack = ::handleBack,
                onLeaveSession = onBack,
                modifier = modifier
            )
        }

        is ReviewStepPayload.MatchPairs -> {
            MatchPairsScreen(
                payload = payload,
                stepKey = stepKey,
                progress = progress,
                canGoBack = true,
                isRetry = currentStep.isRetry,
                onMistake = { leftWordId ->
                    scope.launch {
                        coordinator?.recordMatchPairsMistake(stepIndex, leftWordId)
                    }
                },
                onCompleted = {
                    scope.launch {
                        coordinator?.recordMatchPairsCompleted()
                    }
                },
                onContinue = ::advanceStep,
                onBack = ::handleBack,
                onLeaveSession = onBack,
                modifier = modifier
            )
        }

        is ReviewStepPayload.PinyinInput -> {
            val meta = wordsById[payload.wordId]
            val roadmapWord = remember(stepKey, payload.wordId) {
                RoadmapWord(
                    id = payload.wordId,
                    contentVersion = 0,
                    simplified = meta?.simplified.orEmpty(),
                    pinyin = payload.expectedPinyin,
                    sinoVietnamese = null,
                    meanings = listOfNotNull(meta?.meaning?.takeIf { it.isNotBlank() }),
                    examples = emptyList()
                )
            }
            val lessonVm: LessonViewModel = viewModel(
                key = "review_pinyin:$stepKey",
                factory = viewModelFactory { initializer { LessonViewModel(createSavedStateHandle()) } }
            )
            val lessonState by lessonVm.state.collectAsStateWithLifecycle()
            var recorded by remember(stepKey) { mutableStateOf(false) }

            LaunchedEffect(lessonState.feedback) {
                val fb = lessonState.feedback
                if (fb != null && !recorded) {
                    recorded = true
                    recordStep(payload.wordId, fb)
                }
            }

            PinyinInputScreen(
                word = roadmapWord,
                state = lessonState,
                enabled = true,
                edit = lessonVm::editPinyin,
                check = { lessonVm.checkPinyin(payload.expectedPinyin) },
                next = ::advanceStep,
                back = ::handleBack,
                modifier = modifier,
                progress = progress,
                onKnownWord = {},
                onLeaveLesson = onBack,
                onPauseLesson = lessonVm::pause,
                onResumeLesson = lessonVm::resume,
                showKnownWordOption = false,
                leaveOptionText = "Rời phiên ôn",
                leaveOptionSubtitle = "Tiến độ phiên ôn sẽ không được lưu",
                leaveDialogTitle = "Rời phiên ôn?",
                leaveDialogMessage = "Tiến độ phiên ôn này sẽ không được lưu.",
                status = retryStatus
            )
        }

        is ReviewStepPayload.ToneChoice -> {
            val meta = wordsById[payload.wordId]
            ToneChoiceScreen(
                hanzi = meta?.simplified.orEmpty(),
                payload = payload,
                stepKey = stepKey,
                progress = progress,
                canGoBack = true,
                isRetry = currentStep.isRetry,
                onAnswerChecked = { isCorrect -> recordStep(payload.wordId, isCorrect) },
                onContinue = ::advanceStep,
                onBack = ::handleBack,
                onLeaveSession = onBack,
                modifier = modifier
            )
        }

        is ReviewStepPayload.WritingMemory -> {
            val meta = wordsById[payload.wordId]
            var strokes by remember(stepKey) { mutableStateOf<List<HandwritingStroke>>(emptyList()) }
            var drawing by remember(stepKey) { mutableStateOf(false) }
            var recognizing by remember(stepKey) { mutableStateOf(false) }
            var writingResult by remember(stepKey) { mutableStateOf<Boolean?>(null) }
            var writingFeedbackId by remember(stepKey) { mutableIntStateOf(0) }

            Box(modifier = modifier.fillMaxSize()) {
                WritingScreen3B(
                    hanzi = payload.targetHanzi,
                    pinyin = meta?.pinyin.orEmpty(),
                    meaning = meta?.meaning.orEmpty(),
                    strokes = strokes,
                    drawing = drawing,
                    recognizing = recognizing,
                    writingResult = writingResult,
                    writingFeedbackId = writingFeedbackId,
                    errorResId = null,
                    progress = progress,
                    onBeginStroke = { drawing = true },
                    onEndStroke = { stroke ->
                        drawing = false
                        if (stroke != null && stroke.isValid) {
                            strokes = strokes + stroke
                        }
                    },
                    onUndo = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) },
                    onClearInk = { strokes = emptyList() },
                    onCheck = {
                        if (recognizing || strokes.isEmpty()) return@WritingScreen3B
                        recognizing = true
                        scope.launch {
                            val isCorrect = try {
                                if (recognizer != null) {
                                    recognizer.prepareModel {}
                                    val candidates = recognizer.recognize(strokes)
                                    candidates.firstOrNull() == payload.targetHanzi
                                } else {
                                    strokes.isNotEmpty() && strokes.all { it.isValid }
                                }
                            } catch (_: Exception) {
                                false
                            }
                            recognizing = false
                            writingResult = isCorrect
                            writingFeedbackId++
                            recordStep(payload.wordId, isCorrect)
                        }
                    },
                    onClearWritingResult = { writingResult = null },
                    onContinue = ::advanceStep,
                    onSkip = {
                        recordStep(payload.wordId, false)
                        advanceStep()
                    },
                    onBack = ::handleBack,
                    onLeaveLesson = onBack,
                    showKnownWordOption = false,
                    leaveOptionText = "Rời phiên ôn",
                    leaveOptionSubtitle = "Tiến độ phiên ôn sẽ không được lưu",
                    leaveDialogTitle = "Rời phiên ôn?",
                    leaveDialogMessage = "Tiến độ phiên ôn này sẽ không được lưu."
                )

                if (currentStep.isRetry) {
                    ReviewRetryBadge(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 62.dp)
                    )
                }
            }
        }

        is ReviewStepPayload.Pronunciation -> {
            val meta = wordsById[payload.wordId]
            val lessonVm: LessonViewModel = viewModel(
                key = "review_pronun:$stepKey",
                factory = viewModelFactory { initializer { LessonViewModel(createSavedStateHandle()) } }
            )
            val lessonState by lessonVm.state.collectAsStateWithLifecycle()

            PronunciationScreen(
                target = payload.targetHanzi,
                meaning = meta?.meaning.orEmpty(),
                pinyin = payload.expectedPinyin,
                mode = PronunciationMode.WORD,
                state = lessonState,
                enabled = true,
                result = { candidates, duration ->
                    lessonVm.speechResult(candidates, duration, payload.targetHanzi)
                    val passed = candidates.any { matchesPronunciationTarget(it, payload.targetHanzi) }
                    recordStep(payload.wordId, passed)
                },
                next = ::advanceStep,
                back = ::handleBack,
                onSkip = {
                    lessonVm.skipSpeech()
                    recordStep(payload.wordId, false)
                    advanceStep()
                },
                modifier = modifier,
                progress = progress,
                onKnownWord = {},
                onLeaveLesson = onBack,
                onPauseLesson = lessonVm::pause,
                onResumeLesson = lessonVm::resume,
                showKnownWordOption = false,
                leaveOptionText = "Rời phiên ôn",
                leaveOptionSubtitle = "Tiến độ phiên ôn sẽ không được lưu",
                leaveDialogTitle = "Rời phiên ôn?",
                leaveDialogMessage = "Tiến độ phiên ôn này sẽ không được lưu.",
                status = retryStatus
            )
        }

        is ReviewStepPayload.FillBlank -> {
            val meta = wordsById[payload.wordId]
            FillBlankScreen(
                targetHanzi = meta?.simplified.orEmpty(),
                payload = payload,
                stepKey = stepKey,
                progress = progress,
                canGoBack = true,
                isRetry = currentStep.isRetry,
                onAnswerChecked = { isCorrect -> recordStep(payload.wordId, isCorrect) },
                onContinue = ::advanceStep,
                onBack = ::handleBack,
                onLeaveSession = onBack,
                modifier = modifier
            )
        }

        is ReviewStepPayload.SentenceOrder -> {
            val distractors = remember(stepKey) {
                wordsById.values.map { it.simplified }
            }
            SentenceOrderScreen(
                payload = payload,
                stepKey = stepKey,
                progress = progress,
                canGoBack = true,
                distractorTokens = distractors,
                isRetry = currentStep.isRetry,
                onAnswerChecked = { isCorrect -> recordStep(payload.wordId, isCorrect) },
                onContinue = ::advanceStep,
                onBack = ::handleBack,
                onLeaveSession = onBack,
                modifier = modifier
            )
        }
    }
}

private fun ReviewWordMetadata.toDomainWord(): Word = Word(
    hanzi = simplified,
    pinyin = pinyin,
    reading = null,
    meaning = meaning,
    partOfSpeech = null,
    notes = null,
    audioId = "audio_$simplified",
    audio = "audio_$simplified"
)
