package com.example.chineselearningapp.feature.roadmap

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.CorrectGlowColor
import com.example.chineselearningapp.core.designsystem.DangerBannerBg
import com.example.chineselearningapp.core.designsystem.DangerBorder
import com.example.chineselearningapp.core.designsystem.DangerColor
import com.example.chineselearningapp.core.designsystem.ErrorColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.SuccessBannerBg
import com.example.chineselearningapp.core.designsystem.Surface0
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.domain.review.ReviewStepPayload

private sealed interface SentenceSegment {
    data class CharTile(val char: String) : SentenceSegment
    data object BlankSlot : SentenceSegment
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FillBlankScreen(
    targetHanzi: String,
    payload: ReviewStepPayload.FillBlank,
    stepKey: String,
    progress: Float,
    canGoBack: Boolean,
    isRetry: Boolean = false,
    onAnswerChecked: (isCorrect: Boolean) -> Unit = {},
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onLeaveSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val appPreferences = remember(context) { AppPreferences(context.applicationContext) }
    val audioVolume by appPreferences.audioVolume.collectAsState(initial = 1.0f)
    val speech = rememberWordSpeech(payload.sentence, volume = audioVolume)
    val feedbackPlayer = rememberWritingFeedbackPlayer { audioVolume }

    var selectedOption by rememberSaveable(stepKey) { mutableStateOf<String?>(null) }
    var isEvaluated by rememberSaveable(stepKey) { mutableStateOf(false) }
    var isAnswerCorrect by rememberSaveable(stepKey) { mutableStateOf<Boolean?>(null) }
    var showBanner by remember(stepKey) { mutableStateOf(false) }
    var confettiTrigger by remember(stepKey) { mutableIntStateOf(0) }
    var gridCenter by remember { mutableStateOf(Offset.Zero) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    val blankPopAnim = remember(stepKey) { Animatable(1f) }
    LaunchedEffect(selectedOption) {
        if (selectedOption != null) {
            blankPopAnim.snapTo(0.6f)
            blankPopAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.55f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val segments = remember(stepKey, payload.blankedSentence) {
        val marker = "____"
        val idx = payload.blankedSentence.indexOf(marker)
        if (idx < 0) {
            listOf(SentenceSegment.BlankSlot)
        } else {
            val prefix = payload.blankedSentence.substring(0, idx)
            val suffix = payload.blankedSentence.substring(idx + marker.length)
            buildList<SentenceSegment> {
                prefix.forEach { ch ->
                    if (!ch.isWhitespace()) add(SentenceSegment.CharTile(ch.toString()))
                }
                add(SentenceSegment.BlankSlot)
                suffix.forEach { ch ->
                    if (!ch.isWhitespace()) add(SentenceSegment.CharTile(ch.toString()))
                }
            }
        }
    }

    BackHandler {
        if (showSettingsSheet) showSettingsSheet = false else onBack()
    }

    LaunchedEffect(showSettingsSheet) {
        if (showSettingsSheet) speech.stop()
    }

    fun handleCheck() {
        val chosen = selectedOption ?: return
        if (isEvaluated) return
        isEvaluated = true

        val correct = chosen == targetHanzi
        isAnswerCorrect = correct
        onAnswerChecked(correct)

        if (correct) {
            feedbackPlayer.playCorrect()
            confettiTrigger++
            showBanner = true
        } else {
            feedbackPlayer.playIncorrect()
            showBanner = true
            speech.speakWithRate(1.0f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Surface0)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ReviewTopHeader(
                progress = progress,
                canGoBack = canGoBack,
                isRetry = isRetry,
                onBack = onBack,
                onSettings = { showSettingsSheet = true },
                modifier = Modifier.widthIn(max = 680.dp)
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                ReviewExerciseChip(
                    text = "✏️ ĐIỀN TỪ",
                    bgColor = PinyinBg,
                    borderColor = PinyinBorder,
                    textColor = Primary
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Vietnamese meaning card
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 4.dp)
                            .background(LessonShadow, RoundedCornerShape(18.dp))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(18.dp))
                            .border(2.dp, LessonBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "TIẾNG VIỆT",
                            fontSize = 10.sp,
                            letterSpacing = 0.08.em,
                            color = MeaningLabel
                        )
                        Text(
                            text = payload.vietnamese,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Chinese sentence rendered as character tiles + dashed blank slot
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    segments.forEach { segment ->
                        when (segment) {
                            is SentenceSegment.CharTile -> {
                                Box(
                                    modifier = Modifier
                                        .height(54.dp)
                                        .defaultMinSize(minWidth = 44.dp)
                                        .background(Color.White, RoundedCornerShape(14.dp))
                                        .border(1.5.dp, LessonBorder, RoundedCornerShape(14.dp))
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = segment.char,
                                        fontSize = 28.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = TextPrimary
                                    )
                                }
                            }
                            SentenceSegment.BlankSlot -> {
                                val slotBg = when (isAnswerCorrect) {
                                    true -> SuccessBannerBg
                                    false -> DangerBannerBg
                                    null -> PinyinBg
                                }
                                val slotBorder = when (isAnswerCorrect) {
                                    true -> CorrectGlowColor
                                    false -> ErrorColor
                                    null -> CorrectGlowColor
                                }
                                Box(
                                    modifier = Modifier
                                        .height(54.dp)
                                        .defaultMinSize(minWidth = 64.dp)
                                        .background(slotBg, RoundedCornerShape(14.dp))
                                        .drawBehind {
                                            val stroke = Stroke(
                                                width = 2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(
                                                    floatArrayOf(12f, 8f),
                                                    0f
                                                )
                                            )
                                            drawRoundRect(
                                                color = slotBorder,
                                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                                style = stroke
                                            )
                                        }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val display = selectedOption ?: ""
                                    Text(
                                        text = display,
                                        fontSize = 28.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = TextPrimary,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = blankPopAnim.value
                                            scaleY = blankPopAnim.value
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 2x2 options grid
                val options = payload.options.ifEmpty { listOf(targetHanzi) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            gridCenter = coords.boundsInRoot().center
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    options.chunked(2).forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowOptions.forEach { option ->
                                val isSelected = selectedOption == option
                                val isOptionCorrect = option == targetHanzi
                                val cardState = when {
                                    !isEvaluated -> if (isSelected) ReviewOptionState.Selected else ReviewOptionState.Normal
                                    isSelected && isOptionCorrect -> ReviewOptionState.Correct
                                    isSelected && !isOptionCorrect -> ReviewOptionState.Incorrect
                                    !isSelected && isOptionCorrect -> ReviewOptionState.Correct
                                    else -> ReviewOptionState.Normal
                                }
                                ReviewOptionCard(
                                    state = cardState,
                                    enabled = !isEvaluated,
                                    onClick = { if (!isEvaluated) selectedOption = option },
                                    cardHeight = 92.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = option,
                                        fontSize = if (option.length >= 3) 30.sp else 44.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (rowOptions.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            Box(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                LessonPrimary3DButton(
                    text = "Kiểm tra",
                    onClick = ::handleCheck,
                    enabled = selectedOption != null && !isEvaluated && !showBanner
                )
            }
        }

        ConfettiOverlay(
            trigger = confettiTrigger,
            originCenter = gridCenter
        )

        AnimatedVisibility(
            visible = showBanner,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow)
            ),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 200, easing = LinearEasing)
            ),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val correct = isAnswerCorrect == true
            ResultBanner(
                isCorrect = correct,
                title = if (correct) "Điền chuẩn!" else "Chưa đúng rồi",
                subtitle = if (correct) {
                    "${payload.sentence} · ${payload.pinyin}"
                } else {
                    "Câu hoàn chỉnh là"
                },
                buttonText = "Tiếp tục",
                onButton = {
                    showBanner = false
                    onContinue()
                },
                customAnswerChip = if (!correct) {
                    {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(2.dp, DangerBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = payload.sentence,
                                    fontSize = 22.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = TextPrimary
                                )
                                if (payload.pinyin.isNotBlank()) {
                                    Text(
                                        text = payload.pinyin,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = DangerColor
                                    )
                                }
                            }
                        }
                    }
                } else null
            )
        }

        if (showSettingsSheet) {
            LessonSettingsSheet(
                onKnownWord = {},
                onLeaveLesson = onLeaveSession,
                onDismiss = { showSettingsSheet = false },
                showKnownWordOption = false,
                leaveOptionText = "Rời phiên ôn",
                leaveOptionSubtitle = "Tiến độ phiên ôn sẽ không được lưu",
                leaveDialogTitle = "Rời phiên ôn?",
                leaveDialogMessage = "Tiến độ phiên ôn này sẽ không được lưu."
            )
        }
    }
}
