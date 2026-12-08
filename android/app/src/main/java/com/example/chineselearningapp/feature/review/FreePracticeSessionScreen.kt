package com.example.chineselearningapp.feature.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.example.chineselearningapp.domain.model.FreePracticeStep
import com.example.chineselearningapp.feature.roadmap.LessonState
import com.example.chineselearningapp.feature.roadmap.ListeningChoiceScreen
import com.example.chineselearningapp.feature.roadmap.PronunciationMode
import com.example.chineselearningapp.feature.roadmap.PronunciationScreen
import com.example.chineselearningapp.feature.roadmap.WritingScreen3B

@Composable
fun FreePracticeSessionScreen(
    state: FreePracticeUiState,
    model: FreePracticeViewModel,
    onOpenWord: (String) -> Unit
) {
    if (state.summaryOpen) {
        FreePracticeSummaryScreen(
            wordCount = state.sessionWords.size,
            accuracyPercent = state.accuracyPercent,
            elapsedSeconds = state.elapsedSeconds,
            attentionWords = state.attentionWords,
            onOpenWord = onOpenWord,
            onPracticeAgain = model::practiceAgain,
            onDone = model::leaveSession
        )
        return
    }

    val word = state.currentWord ?: return
    val progress = state.progress

    key(state.currentWordIndex, state.currentStep, word.wordId) {
        when (state.currentStep) {
            FreePracticeStep.LISTENING -> {
                val question = state.listeningQuestion
                if (question != null) {
                    ListeningChoiceScreen(
                        question = question,
                        onAnswerChecked = model::onListeningChecked,
                        onContinue = model::onListeningContinue,
                        onBack = model::leaveSession,
                        progress = progress,
                        onLeaveLesson = model::leaveSession,
                        showKnownWordOption = false,
                        leaveOptionText = "Rời phiên luyện",
                        leaveOptionSubtitle = "Không ảnh hưởng lịch ôn",
                        leaveDialogTitle = "Rời phiên luyện?",
                        leaveDialogMessage = "Rời giữa chừng sẽ không mất gì và không ảnh hưởng lịch ôn tập."
                    )
                }
            }
            FreePracticeStep.WRITING -> {
                WritingScreen3B(
                    hanzi = word.simplified,
                    pinyin = word.pinyin,
                    meaning = word.meaning,
                    strokes = state.strokes,
                    drawing = state.drawing,
                    recognizing = state.recognizing,
                    writingResult = state.writingResult,
                    writingFeedbackId = state.writingFeedbackId,
                    errorResId = state.writingErrorResId,
                    progress = progress,
                    onBeginStroke = model::beginStroke,
                    onEndStroke = model::endStroke,
                    onUndo = model::undoStroke,
                    onClearInk = model::clearInk,
                    onCheck = model::checkWriting,
                    onClearWritingResult = model::clearWritingResult,
                    onContinue = model::onWritingContinue,
                    onSkip = model::onWritingSkip,
                    onBack = model::leaveSession,
                    onLeaveLesson = model::leaveSession
                )
            }
            FreePracticeStep.SPEAKING -> {
                PronunciationScreen(
                    target = word.simplified,
                    meaning = word.meaning,
                    pinyin = word.pinyin,
                    mode = PronunciationMode.WORD,
                    state = LessonState(),
                    enabled = true,
                    result = model::onPronunciationResult,
                    next = model::onPronunciationNext,
                    back = model::leaveSession,
                    onSkip = model::onPronunciationSkip,
                    progress = progress,
                    onLeaveLesson = model::leaveSession,
                    showKnownWordOption = false,
                    leaveOptionText = "Rời phiên luyện",
                    leaveOptionSubtitle = "Không ảnh hưởng lịch ôn",
                    leaveDialogTitle = "Rời phiên luyện?",
                    leaveDialogMessage = "Rời giữa chừng sẽ không mất gì và không ảnh hưởng lịch ôn tập."
                )
            }
        }
    }
}
