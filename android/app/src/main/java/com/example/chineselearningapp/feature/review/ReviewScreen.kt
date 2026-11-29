package com.example.chineselearningapp.feature.review

import com.example.chineselearningapp.domain.model.MascotExpression
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.*
import com.example.chineselearningapp.domain.repository.*
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingPhase
import com.example.chineselearningapp.feature.roadmap.ConfettiOverlay
import com.example.chineselearningapp.feature.roadmap.LessonPrimary3DButton
import com.example.chineselearningapp.feature.roadmap.LessonTopBar
import com.example.chineselearningapp.feature.roadmap.ResultBanner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ReviewScreen(
    state: ReviewUiState,
    model: ReviewViewModel,
    ink: ReviewHandwritingViewModel? = null,
    onLearnNewWords: () -> Unit = {}
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(state)
    LaunchedEffect(model, lifecycle) {
        fun inkReady(): Boolean = latest.selectedStage != "HANZI" || ink?.state?.value?.phase !in setOf(
            HandwritingPhase.Preparing, HandwritingPhase.Downloading, HandwritingPhase.Recognizing, HandwritingPhase.ModelError
        )
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val startedAt = System.nanoTime()
                val window = model.timingWindow()
                val eligible = !latest.loading && latest.stage != null && latest.sessionOpen && inkReady()
                delay(5000)
                if (eligible && inkReady()) model.activeTick((System.nanoTime() - startedAt) / 1_000_000, window)
            }
        }
    }

    if (!state.sessionOpen) {
        // ==========================================
        // MÀN HÌNH ÔN TẬP TỔNG QUAN (TAB ÔN TẬP)
        // ==========================================
        val daily = state.dashboard?.dailyReview
        val activeMins = (daily?.activeSeconds ?: state.activeSeconds) / 60
        val targetMins = (daily?.targetSeconds ?: 1200) / 60

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Surface0)
                .statusBarsPadding()
                .pointerInput(model) { awaitPointerEventScope { while (true) { awaitPointerEvent(); model.interaction() } } }
                .imePadding()
                .padding(horizontal = SpaceLG, vertical = SpaceMD),
            verticalArrangement = Arrangement.spacedBy(SpaceMD)
        ) {
            Text(
                text = stringResource(R.string.review),
                style = FontTitle,
                color = TextPrimary
            )

            TodayRow(
                activeMinutes = activeMins,
                targetMinutes = targetMins
            )

            state.error?.let { error ->
                ErrorCard(error = error, onRetry = model::retry, onRestart = model::restart, loading = state.loading)
            }

            if (state.loading) {
                AppProgressBar(progress = 0.6f)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SpaceXL)
            ) {
                ReviewOverviewContent(
                    state = state,
                    model = model,
                    onLearnNewWords = onLearnNewWords
                )
            }
        }
    } else {
        // ==========================================
        // MÀN HÌNH PHIÊN ÔN TẬP (ROADMAP PATTERN)
        // ==========================================
        ReviewSessionContent(
            state = state,
            model = model,
            ink = ink
        )
    }
}

@Composable
private fun ColumnScope.ReviewOverviewContent(
    state: ReviewUiState,
    model: ReviewViewModel,
    onLearnNewWords: () -> Unit
) {
    val dashboard = state.dashboard
    val dueCount = dashboard?.due ?: state.targets.count { it.due }
    val availableCount = dashboard?.available ?: state.targets.size
    val laterCount = (availableCount - dueCount).coerceAtLeast(0)
    val estimatedMinutes = maxOf(1, (dueCount * 1.5).toInt())

    HeroCard(
        dueCount = dueCount,
        estimatedMinutes = estimatedMinutes,
        laterCount = laterCount
    )

    PrimaryButton(
        text = if (model.hasAttempt()) "Tiếp tục ôn tập" else "Ôn tập ngay",
        onClick = { if (model.hasAttempt()) model.resume() else model.start() },
        enabled = !state.loading && (model.hasAttempt() || state.targets.isNotEmpty() || dueCount > 0),
        loading = state.loading
    )

    SecondaryButton(
        text = "Học từ mới",
        onClick = onLearnNewWords,
        enabled = !state.loading
    )

    SectionLabel("MỨC ĐỘ THÀNH THẠO")

    MasteryList(distribution = dashboard?.masteryDistribution)

    if (state.exclusions.isNotEmpty()) {
        Text(
            text = stringResource(R.string.srs_excluded),
            style = FontCaption.copy(color = TextMuted)
        )
    }

    TextButton(
        onClick = model::refresh,
        enabled = !state.loading,
        modifier = Modifier.align(Alignment.CenterHorizontally)
    ) {
        Text(
            text = stringResource(R.string.srs_refresh),
            style = FontBody.copy(color = Primary, fontSize = 14.sp)
        )
    }
}

@Composable
private fun ReviewSessionContent(
    state: ReviewUiState,
    model: ReviewViewModel,
    ink: ReviewHandwritingViewModel?
) {
    if (state.summary) {
        ReviewSummaryScreen(state = state, onLeave = model::leave)
        return
    }

    val completed = state.completed
    val total = maxOf(1, state.sessionSize)
    val currentWordIndex = (completed + 1).coerceAtMost(total)
    val remaining = (total - completed).coerceAtLeast(0)
    val remainingMinutes = maxOf(1, (remaining * 1.5).toInt())
    val progress = (completed.toFloat() / total).coerceIn(0f, 1f)

    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var bannerOrigin by remember { mutableStateOf(Offset.Zero) }

    val stage = state.stage
    val selected = stage?.let { state.selectedStage ?: it.stage ?: "HANZI" } ?: "HANZI"
    val question = stage?.let { it.draftQuestions[selected] ?: it.question?.takeIf { selected == stage.stage } }
    val feedback = stage?.feedback?.firstOrNull { it.stage == selected && it.firstCorrect != null }
    val showFeedbackBanner = stage != null && (stage.status == "READY_TO_FINALIZE" || feedback != null || state.feedbackVisible)

    LaunchedEffect(feedback?.firstCorrect, feedback?.assisted) {
        if (feedback != null && feedback.firstCorrect == true && !feedback.assisted) {
            confettiTrigger++
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface0)
            .pointerInput(model) { awaitPointerEventScope { while (true) { awaitPointerEvent(); model.interaction() } } }
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // 1. Roadmap LessonTopBar (Back | Animated Gradient Progress Bar | Settings)
            LessonTopBar(
                progress = progress,
                canGoBack = !state.loading,
                onBack = model::leave,
                onSettings = { showSettingsSheet = true }
            )

            // 2. Progress meta row: "Từ X / Y" & "Còn Z từ · ~N phút"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Từ $currentWordIndex / $total",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
                Text(
                    text = "Còn $remaining từ · ~$remainingMinutes phút",
                    fontSize = 12.sp,
                    color = SubtitleCaptionColor
                )
            }

            state.error?.let { error ->
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    ErrorCard(error = error, onRetry = model::retry, onRestart = model::restart, loading = state.loading)
                }
            }

            if (state.loading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    color = Primary,
                    trackColor = LessonBorder
                )
            }

            when {
                state.result != null -> {
                    ReviewResultView(
                        result = state.result,
                        state = state,
                        onNext = model::next,
                        modifier = Modifier.weight(1f)
                    )
                }

                stage != null -> {
                    // Scrollable central area
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        var showHint by rememberSaveable(stage.attemptId, selected) { mutableStateOf(false) }

                        val promptData = remember(question?.prompt) {
                            question?.prompt?.let { learnerPrompt(it) }
                        }
                        val meaning = promptData?.meaning ?: question?.prompt ?: ""
                        val exampleOrCue = promptData?.cue

                        // 3. Roadmap 3D Prompt Card
                        ReviewPrompt3DCard(
                            selectedStage = selected,
                            meaning = meaning.ifEmpty { "Từ cần ôn tập" },
                            cue = exampleOrCue,
                            showHint = showHint,
                            onToggleHint = { showHint = !showHint },
                            hintBody = if (question != null) {
                                stringResource(if (selected == "PINYIN") R.string.srs_pinyin_help else R.string.srs_draft_help)
                            } else null,
                            simplifiedHint = question?.simplified,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                bannerOrigin = coords.boundsInRoot().center
                            }
                        )

                        // 4. Roadmap 3D Mode Tabs ("1. Chữ Hán" / "2. Pinyin")
                        ReviewStageTabs(
                            selected = selected,
                            stage = stage,
                            queuedStages = state.queuedStages,
                            enabled = !state.loading,
                            onSelect = model::selectStage
                        )

                        // 5. Active stage input
                        if (feedback == null && question != null) {
                            val enabled = !state.loading && state.error == null
                            if (selected == "HANZI" && ink != null) {
                                val targetChar = if (showHint) question.simplified?.firstOrNull()?.toString() else null
                                ReviewHandwritingInput(
                                    model = ink,
                                    attempt = stage.attemptId,
                                    count = question.characterCount,
                                    enabled = enabled,
                                    placeholder = targetChar,
                                    showSubmitButton = false,
                                    submit = { model.submit(it, emptyList(), ink.evidence()) }
                                )
                            } else if (selected == "PINYIN") {
                                ReviewPinyinInput(
                                    draftKey = stage.attemptId,
                                    value = state.draftText,
                                    onValueChange = { model.editDraft(it, state.draftSelections) },
                                    enabled = enabled,
                                    onDone = {
                                        val canSubmit = enabled && (if (question.inputMode == "TEXT") state.draftText.isNotBlank() else state.draftSelections.isNotEmpty())
                                        if (canSubmit) model.submit(state.draftText, state.draftSelections)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // 6. Pinned bottom footer: LessonPrimary3DButton
                    if (!showFeedbackBanner && question != null && feedback == null) {
                        val enabled = !state.loading && state.error == null
                        val action = if (selected == stage.stage) R.string.srs_submit else R.string.srs_save_draft
                        val inkState = ink?.state?.collectAsStateWithLifecycle()?.value
                        val inkBusy = inkState?.phase in setOf(
                            HandwritingPhase.Preparing, HandwritingPhase.Downloading, HandwritingPhase.Recognizing
                        )
                        val canSubmit = when {
                            !enabled -> false
                            selected == "HANZI" -> inkState != null && !inkState.drawing && !inkBusy && inkState.allSlotsDrawn
                            selected == "PINYIN" -> if (question.inputMode == "TEXT") state.draftText.isNotBlank() else state.draftSelections.isNotEmpty()
                            else -> false
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            LessonPrimary3DButton(
                                text = stringResource(action),
                                onClick = {
                                    if (selected == "HANZI" && ink != null) {
                                        ink.recognizeAndSubmit { word, evidence ->
                                            model.submit(word, emptyList(), evidence)
                                        }
                                    } else {
                                        model.submit(state.draftText, state.draftSelections)
                                    }
                                },
                                enabled = canSubmit
                            )
                        }
                    }
                }

                state.loading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MascotView(
                                expression = MascotExpression.IDLE,
                                size = 78.dp,
                            )
                            Text(
                                text = stringResource(R.string.srs_preparing),
                                style = FontLabel.copy(color = TextSecondary)
                            )
                        }
                    }
                }
            }
        }

        // 7. Roadmap ResultBanner slide-up overlay for stage feedback
        AnimatedVisibility(
            visible = showFeedbackBanner,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
        ) {
            val isCorrect = feedback?.let { it.firstCorrect == true && !it.assisted } ?: true
            val title = stringResource(if (isCorrect) R.string.srs_correct else R.string.srs_incorrect)
            val subtitleParts = buildList {
                if (feedback != null) {
                    if (feedback.toneMismatches.isNotEmpty()) {
                        add(stringResource(R.string.srs_wrong_tone, feedback.toneMismatches.joinToString(", ")))
                    }
                    if (feedback.syllableMismatches.isNotEmpty()) {
                        add(stringResource(R.string.srs_wrong_syllable, feedback.syllableMismatches.joinToString(", ")))
                    }
                }
            }
            val subtitle = subtitleParts.joinToString(" · ").ifEmpty {
                if (isCorrect) "Tuyệt vời, tiếp tục phát huy nhé! 👏"
                else "Xem lại đáp án rồi tiếp tục nhé!"
            }
            val answerChip = if (!isCorrect && feedback != null && feedback.correctAnswer.isNotEmpty()) {
                feedback.correctAnswer.joinToString(", ")
            } else null

            ResultBanner(
                isCorrect = isCorrect,
                title = title,
                subtitle = subtitle,
                answerChip = answerChip,
                buttonText = stringResource(R.string.srs_continue),
                onButton = model::continueReview
            )
        }

        // 8. Confetti overlay on correct answer
        ConfettiOverlay(
            trigger = confettiTrigger,
            originCenter = bannerOrigin
        )

        // 9. Settings Bottom Sheet
        if (showSettingsSheet) {
            ReviewSettingsSheet(
                onLeave = {
                    showSettingsSheet = false
                    model.leave()
                },
                onDismiss = { showSettingsSheet = false }
            )
        }
    }

    if (stage != null) {
        LaunchedEffect(stage.attemptId, state.loading) {
            if (!state.loading) {
                withFrameNanos { }
                model.rendered(stage.attemptId)
            }
        }
    }
}

@Composable
private fun ReviewPrompt3DCard(
    selectedStage: String,
    meaning: String,
    cue: String?,
    showHint: Boolean,
    onToggleHint: () -> Unit,
    hintBody: String?,
    simplifiedHint: String?,
    modifier: Modifier = Modifier
) {
    val isHanzi = selectedStage == "HANZI"
    val chipBg = if (isHanzi) StructureChipBg else PinyinBg
    val chipBorder = if (isHanzi) StructureChipBorder else PinyinBorder
    val chipText = if (isHanzi) StructureChipText else PrimaryDark
    val chipLabel = if (isHanzi) "✍️ VIẾT CHỮ HÁN" else "🔤 GÕ PINYIN"

    Box(modifier = modifier.fillMaxWidth()) {
        // Bottom 3D shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 5.dp)
                .background(LessonShadow, RoundedCornerShape(22.dp))
        )
        // White card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 5.dp)
                .background(Color.White, RoundedCornerShape(22.dp))
                .border(2.dp, LessonBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(chipBg, RoundedCornerShape(20.dp))
                        .border(1.5.dp, chipBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = chipLabel,
                        color = chipText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.05.em
                    )
                }

                if (hintBody != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (showHint) MnemonicBgStart else Surface1)
                            .border(
                                1.5.dp,
                                if (showHint) MnemonicBorder else LessonBorder,
                                RoundedCornerShape(20.dp)
                            )
                            .clickable(onClick = onToggleHint)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (showHint) "Ẩn gợi ý" else "💡 Gợi ý",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (showHint) SemanticText else ToolbarTextColor
                        )
                    }
                }
            }

            Text(
                text = meaning,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )

            if (!cue.isNullOrBlank()) {
                Text(
                    text = cue,
                    fontSize = 13.sp,
                    color = SubtitleCaptionColor
                )
            }

            if (showHint && hintBody != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(MnemonicBgStart, MnemonicBgEnd)),
                            RoundedCornerShape(14.dp)
                        )
                        .border(1.5.dp, MnemonicBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = hintBody,
                        fontSize = 13.sp,
                        color = SemanticText
                    )
                    simplifiedHint?.let {
                        Text(
                            text = "Gợi ý chữ Hán: $it",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStageTabs(
    selected: String,
    stage: ReviewStage,
    queuedStages: Set<String>,
    enabled: Boolean,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf("HANZI" to "1. Chữ Hán", "PINYIN" to "2. Pinyin").forEach { (code, title) ->
            val isSelected = selected == code
            val stageFeedback = stage.feedback.firstOrNull { it.stage == code && it.firstCorrect != null }
            val isError = stageFeedback != null && (stageFeedback.firstCorrect != true || stageFeedback.assisted)
            val isPass = stageFeedback != null && stageFeedback.firstCorrect == true && !stageFeedback.assisted

            val status = stringResource(
                when {
                    isPass -> R.string.srs_correct
                    stageFeedback != null -> R.string.srs_incorrect
                    code in queuedStages -> R.string.srs_draft_saved
                    else -> R.string.srs_unanswered
                }
            )
            val borderColor = when {
                isError -> DangerColor
                isSelected -> Primary
                isPass -> PinyinBorder
                else -> LessonBorder
            }
            val shadowColor = when {
                isError -> DangerCardShadow
                isSelected -> PrimaryDark
                else -> LessonShadow
            }
            val bgColor = when {
                isError -> DangerBg
                isSelected -> PinyinBg
                else -> Color.White
            }
            val textColor = when {
                isError -> DangerColor
                isSelected -> PrimaryDark
                else -> TextSecondary
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = 3.dp)
                        .height(47.dp)
                        .background(shadowColor, RoundedCornerShape(14.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(47.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(2.dp, borderColor, RoundedCornerShape(14.dp))
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelect(code) }
                        )
                        .semantics { stateDescription = status }
                        .testTag("review_stage_$code")
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = title,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor
                        )
                        if (stageFeedback != null) {
                            Text(
                                text = status,
                                fontSize = 10.sp,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewResultView(
    result: ReviewResult,
    state: ReviewUiState,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pass = result.outcome == "PASS"
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(0.5f))

        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = 6.dp)
                    .background(if (pass) LessonShadow else DangerCardShadow, RoundedCornerShape(24.dp))
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background(Color.White, RoundedCornerShape(24.dp))
                    .border(2.dp, if (pass) PinyinBorder else DangerBorder, RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MascotView(
                    expression = if (pass) MascotExpression.CELEBRATE else MascotExpression.ENCOURAGE,
                    size = 90.dp,
                )
                Text(
                    text = stringResource(if (pass) R.string.srs_pass else R.string.srs_fail),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (pass) PrimaryDark else DangerColor
                )
                if (result.previousMastery != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (pass) PinyinBg else DangerBg,
                        border = BorderStroke(1.5.dp, if (pass) PinyinBorder else DangerBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.srs_mastery_change, result.previousMastery, result.mastery),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pass) PrimaryDark else DangerColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (state.error == null) {
            LessonPrimary3DButton(
                text = stringResource(
                    if (state.completed + state.skippedCount >= state.sessionSize) R.string.srs_summary_open
                    else R.string.srs_next_word
                ),
                onClick = onNext,
                enabled = !state.loading,
                containerColor = if (pass) Primary else DangerButtonBg,
                shadowColor = if (pass) PrimaryDark else DangerColor
            )
        }
    }
}

@Composable
private fun ReviewSummaryScreen(
    state: ReviewUiState,
    onLeave: () -> Unit
) {
    val isCelebrate = state.passed >= state.failed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF0F5533),
                    0.38f to Color(0xFF1A7A4A),
                    1.0f to Color(0xFFE8F5EE)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MascotView(
                    expression = if (isCelebrate) MascotExpression.CELEBRATE else MascotExpression.ENCOURAGE,
                    size = 106.dp,
                )

                Text(
                    text = stringResource(R.string.srs_summary_title),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                // Summary 3D card
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(top = 6.dp)
                            .background(LessonShadow, RoundedCornerShape(24.dp))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .background(Color.White, RoundedCornerShape(24.dp))
                            .border(2.dp, LessonBorder, RoundedCornerShape(24.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.srs_summary_counts, state.completed, state.passed, state.failed),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PinyinBg,
                            border = BorderStroke(1.5.dp, PinyinBorder)
                        ) {
                            Text(
                                text = stringResource(R.string.srs_summary_change, state.masteryChange),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryDark,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        if (state.skippedCount > 0) {
                            Text(
                                text = stringResource(R.string.srs_summary_skipped, state.skippedCount),
                                fontSize = 12.sp,
                                color = SubtitleCaptionColor
                            )
                        }
                    }
                }
            }

            LessonPrimary3DButton(
                text = "Quay về Ôn tập",
                onClick = onLeave
            )
        }
    }
}

@Composable
private fun ReviewSettingsSheet(
    onLeave: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val appPreferences = remember(context) { AppPreferences(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val audioVolume by appPreferences.audioVolume.collectAsState(initial = 1.0f)
    val soundEffectsEnabled by appPreferences.soundEffectsEnabled.collectAsState(initial = true)
    var currentVol by remember(audioVolume) { mutableFloatStateOf(audioVolume) }
    var previousVolume by rememberSaveable { mutableFloatStateOf(0.70f) }

    val toneGen = remember {
        try { ToneGenerator(AudioManager.STREAM_MUSIC, 100) } catch (_: Exception) { null }
    }
    DisposableEffect(Unit) { onDispose { toneGen?.release() } }

    val scrimAlpha = remember { Animatable(0f) }
    val sheetOffsetY = remember { Animatable(1000f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch { scrimAlpha.animateTo(0.40f, tween(250)) }
        launch {
            sheetOffsetY.animateTo(
                0f,
                spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    fun closeWithAnim() {
        if (isClosing) return
        isClosing = true
        scope.launch {
            launch { sheetOffsetY.animateTo(1000f, tween(200)) }
            launch { scrimAlpha.animateTo(0f, tween(200)) }
            delay(200)
            onDismiss()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::closeWithAnim
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset { IntOffset(0, sheetOffsetY.value.roundToInt()) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (sheetOffsetY.value > 150f) closeWithAnim()
                            else scope.launch { sheetOffsetY.animateTo(0f, spring(dampingRatio = 0.7f)) }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            val next = (sheetOffsetY.value + dragAmount).coerceAtLeast(0f)
                            scope.launch { sheetOffsetY.snapTo(next) }
                        }
                    )
                },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color.White,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 10.dp, start = 16.dp, end = 16.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .background(LessonBorder, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Cài đặt ôn tập",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LessonVolumeBg, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (currentVol > 0f) "🔊" else "🔇",
                        fontSize = 18.sp
                    )
                    Slider(
                        value = currentVol,
                        onValueChange = { next ->
                            currentVol = next
                            if (next > 0f) previousVolume = next
                            scope.launch { appPreferences.setAudioVolume(next) }
                        },
                        onValueChangeFinished = {
                            if (soundEffectsEnabled && currentVol > 0f) {
                                try { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 80) } catch (_: Exception) {}
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Primary,
                            activeTrackColor = Primary,
                            inactiveTrackColor = LessonBorder
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 36.dp)
                            .clickable {
                                val next = if (currentVol > 0f) 0f else previousVolume.coerceAtLeast(0.5f)
                                currentVol = next
                                scope.launch { appPreferences.setAudioVolume(next) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(y = 2.dp)
                                .size(34.dp)
                                .background(LessonShadow, RoundedCornerShape(12.dp))
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .border(1.5.dp, LessonBorder, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (currentVol > 0f) "Tắt" else "Bật",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = DangerColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DangerBg, RoundedCornerShape(14.dp))
                        .border(2.dp, DangerBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onLeave()
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val w = size.width
                        val h = size.height
                        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        val doorPath = Path().apply {
                            moveTo(w * 0.50f, h * 0.15f)
                            lineTo(w * 0.20f, h * 0.15f)
                            lineTo(w * 0.20f, h * 0.85f)
                            lineTo(w * 0.50f, h * 0.85f)
                        }
                        drawPath(doorPath, DangerColor, style = stroke)
                        drawLine(DangerColor, Offset(w * 0.35f, h * 0.50f), Offset(w * 0.85f, h * 0.50f), stroke.width, stroke.cap)
                        val arrow = Path().apply {
                            moveTo(w * 0.68f, h * 0.34f)
                            lineTo(w * 0.85f, h * 0.50f)
                            lineTo(w * 0.68f, h * 0.66f)
                        }
                        drawPath(arrow, DangerColor, style = stroke)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rời phiên ôn tập",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = DangerColor
                        )
                        Text(
                            text = "Tiến độ hiện tại được giữ để bạn ôn tiếp sau",
                            fontSize = 11.sp,
                            color = DangerColor.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(error: ReviewError, onRetry: () -> Unit, onRestart: () -> Unit, loading: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RadiusMedium),
        color = Color(0xFFFCE8E8),
        border = BorderStroke(1.dp, Color(0xFFA32D2D))
    ) {
        Column(Modifier.padding(SpaceMD), verticalArrangement = Arrangement.spacedBy(SpaceSM)) {
            Text(
                text = stringResource(when (error) {
                    ReviewError.Network -> R.string.srs_network
                    ReviewError.Timeout -> R.string.srs_timeout
                    ReviewError.Server -> R.string.srs_server
                    ReviewError.Response -> R.string.srs_response
                    ReviewError.Expired -> R.string.srs_expired
                    ReviewError.Invalid -> R.string.srs_invalid
                    ReviewError.Unavailable -> R.string.srs_unavailable
                    ReviewError.StartUnknown -> R.string.srs_start_unknown
                    ReviewError.EmptyPlan -> R.string.srs_empty_plan
                }),
                color = Color(0xFFA32D2D),
                fontSize = 14.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(SpaceSM)) {
                if (error in listOf(ReviewError.Network, ReviewError.Timeout, ReviewError.Server, ReviewError.Response, ReviewError.Invalid, ReviewError.Unavailable)) {
                    SecondaryButton(
                        text = stringResource(R.string.srs_retry),
                        onClick = onRetry,
                        enabled = !loading,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error in listOf(ReviewError.Expired, ReviewError.StartUnknown, ReviewError.Unavailable)) {
                    SecondaryButton(
                        text = stringResource(R.string.srs_abandon),
                        onClick = onRestart,
                        enabled = !loading,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

internal fun displayReviewTime(value: String): String = runCatching {
    val normalized = value.replace(Regex("\\.\\d+"), "")
    val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.ROOT)
    val date = requireNotNull(parser.parse(normalized))
    java.text.SimpleDateFormat("HH:mm · dd/MM/yyyy", java.util.Locale.forLanguageTag("vi")).format(date)
}.getOrDefault(value)

internal fun posLabel(code: String) = when (code) {
    "noun" -> R.string.srs_pos_noun
    "verb" -> R.string.srs_pos_verb
    "adjective" -> R.string.srs_pos_adjective
    "adverb" -> R.string.srs_pos_adverb
    "pronoun" -> R.string.srs_pos_pronoun
    "classifier" -> R.string.srs_pos_classifier
    "numeral" -> R.string.srs_pos_numeral
    "conjunction" -> R.string.srs_pos_conjunction
    "preposition" -> R.string.srs_pos_preposition
    "particle" -> R.string.srs_pos_particle
    "interjection" -> R.string.srs_pos_interjection
    "subject" -> R.string.srs_grammar_subject
    "predicate" -> R.string.srs_grammar_predicate
    "object" -> R.string.srs_grammar_object
    "attribute" -> R.string.srs_grammar_attribute
    "adverbial" -> R.string.srs_grammar_adverbial
    "complement" -> R.string.srs_grammar_complement
    "modal_modifier" -> R.string.srs_grammar_modal
    "independent_clause" -> R.string.srs_grammar_clause
    "greeting" -> R.string.srs_expression_greeting
    "farewell" -> R.string.srs_expression_farewell
    "gratitude" -> R.string.srs_expression_gratitude
    "apology" -> R.string.srs_expression_apology
    "wish" -> R.string.srs_expression_wish
    "bound_morpheme" -> R.string.srs_morpheme_bound
    "independent_word" -> R.string.srs_morpheme_word
    "quantity_phrase" -> R.string.srs_quantity_phrase
    else -> R.string.srs_pos_unknown
}
