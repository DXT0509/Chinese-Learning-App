package com.example.chineselearningapp.feature.roadmap

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.CorrectGlowColor
import com.example.chineselearningapp.core.designsystem.DangerBannerBg
import com.example.chineselearningapp.core.designsystem.ErrorColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.ListeningPurple
import com.example.chineselearningapp.core.designsystem.ListeningQuestionText
import com.example.chineselearningapp.core.designsystem.ListeningSpeakerShadow
import com.example.chineselearningapp.core.designsystem.ListeningSpeakerStart
import com.example.chineselearningapp.core.designsystem.MascotBubble
import com.example.chineselearningapp.core.designsystem.MatchPairsChipBg
import com.example.chineselearningapp.core.designsystem.MatchPairsChipBorder
import com.example.chineselearningapp.core.designsystem.MatchPairsChipText
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.SuccessBannerBg
import com.example.chineselearningapp.core.designsystem.Surface0
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.domain.review.MatchPairItem
import com.example.chineselearningapp.domain.review.MatchPairsMode
import com.example.chineselearningapp.domain.review.ReviewStepPayload
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MatchCardVisualState {
    Normal,
    Selected,
    Matched,
    Error
}

@Composable
fun MatchPairsScreen(
    payload: ReviewStepPayload.MatchPairs,
    stepKey: String,
    progress: Float,
    canGoBack: Boolean,
    isRetry: Boolean = false,
    onMistake: (leftWordId: String) -> Unit = {},
    onCompleted: () -> Unit = {},
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onLeaveSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val appPreferences = remember(context) { AppPreferences(context.applicationContext) }
    val audioVolume by appPreferences.audioVolume.collectAsState(initial = 1.0f)
    val feedbackPlayer = rememberWritingFeedbackPlayer { audioVolume }

    var activeAudioHanzi by remember(stepKey) { mutableStateOf("") }
    var audioTrigger by remember(stepKey) { mutableIntStateOf(0) }
    val speech = rememberWordSpeech(activeAudioHanzi, volume = audioVolume)

    LaunchedEffect(audioTrigger) {
        if (audioTrigger > 0 && activeAudioHanzi.isNotBlank()) {
            delay(40)
            speech.speakWithRate(1.0f)
        }
    }

    val leftItems = remember(stepKey, payload.pairs) { payload.pairs }
    val rightItems = remember(stepKey, payload.pairs) {
        if (payload.pairs.size <= 1) payload.pairs
        else {
            var shuffled = payload.pairs.shuffled()
            if (shuffled.map { it.wordId } == payload.pairs.map { it.wordId }) {
                shuffled = payload.pairs.reversed()
            }
            shuffled
        }
    }

    var selectedLeftId by remember(stepKey) { mutableStateOf<String?>(null) }
    var selectedRightId by remember(stepKey) { mutableStateOf<String?>(null) }
    var errorLeftId by remember(stepKey) { mutableStateOf<String?>(null) }
    var errorRightId by remember(stepKey) { mutableStateOf<String?>(null) }
    var matchedIds by remember(stepKey) { mutableStateOf<Set<String>>(emptySet()) }
    var mistakeCount by rememberSaveable(stepKey) { mutableIntStateOf(0) }
    var isResolvingError by remember(stepKey) { mutableStateOf(false) }

    var showBanner by remember(stepKey) { mutableStateOf(false) }
    var completionNotified by remember(stepKey) { mutableStateOf(false) }
    var confettiTrigger by remember(stepKey) { mutableIntStateOf(0) }
    var gridCenter by remember { mutableStateOf(Offset.Zero) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (showSettingsSheet) showSettingsSheet = false else onBack()
    }

    LaunchedEffect(showSettingsSheet) {
        if (showSettingsSheet) speech.stop()
    }

    fun tryEvaluatePair(leftId: String, rightId: String) {
        if (leftId == rightId) {
            matchedIds = matchedIds + leftId
            selectedLeftId = null
            selectedRightId = null
            feedbackPlayer.playCorrect()

            if (matchedIds.size == payload.pairs.size && !completionNotified) {
                completionNotified = true
                onCompleted()
                confettiTrigger++
                showBanner = true
            }
        } else {
            isResolvingError = true
            errorLeftId = leftId
            errorRightId = rightId
            mistakeCount++
            feedbackPlayer.playIncorrect()
            onMistake(leftId)
            scope.launch {
                delay(450)
                errorLeftId = null
                errorRightId = null
                selectedLeftId = null
                selectedRightId = null
                isResolvingError = false
            }
        }
    }

    fun onLeftTap(item: MatchPairItem) {
        if (isResolvingError || item.wordId in matchedIds || showBanner) return
        if (payload.mode == MatchPairsMode.AUDIO_HANZI) {
            activeAudioHanzi = item.hanzi
            audioTrigger++
        }
        val currentRight = selectedRightId
        if (currentRight != null) {
            selectedLeftId = item.wordId
            tryEvaluatePair(item.wordId, currentRight)
        } else {
            selectedLeftId = if (selectedLeftId == item.wordId) null else item.wordId
        }
    }

    fun onRightTap(item: MatchPairItem) {
        if (isResolvingError || item.wordId in matchedIds || showBanner) return
        val currentLeft = selectedLeftId
        if (currentLeft != null) {
            selectedRightId = item.wordId
            tryEvaluatePair(currentLeft, item.wordId)
        } else {
            selectedRightId = if (selectedRightId == item.wordId) null else item.wordId
        }
    }

    val promptText = when (payload.mode) {
        MatchPairsMode.HANZI_MEANING -> "Chạm để ghép chữ Hán với nghĩa"
        MatchPairsMode.HANZI_PINYIN -> "Chạm để ghép chữ Hán với pinyin"
        MatchPairsMode.AUDIO_HANZI -> "Nghe và chạm để ghép với chữ Hán"
    }

    val remainingPairs = (payload.pairs.size - matchedIds.size).coerceAtLeast(0)
    val mascotMessage = when {
        remainingPairs == 0 -> "Hoàn hảo! Ghép xong hết rồi 🎉"
        matchedIds.isEmpty() -> when (payload.mode) {
            MatchPairsMode.HANZI_MEANING -> "Chọn 1 chữ rồi chọn nghĩa tương ứng nhé 🔗"
            MatchPairsMode.HANZI_PINYIN -> "Chọn 1 chữ rồi chọn pinyin tương ứng nhé 🔗"
            MatchPairsMode.AUDIO_HANZI -> "Chạm nút loa để nghe rồi chọn chữ Hán nhé 🔗"
        }
        else -> "Đúng rồi! Còn $remainingPairs cặp nữa 🔗"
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
                    text = "🔗 GHÉP CẶP",
                    bgColor = MatchPairsChipBg,
                    borderColor = MatchPairsChipBorder,
                    textColor = MatchPairsChipText
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = promptText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ListeningQuestionText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 2 columns: left & right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            gridCenter = coords.boundsInRoot().center
                        },
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        leftItems.forEach { item ->
                            val visualState = when {
                                item.wordId in matchedIds -> MatchCardVisualState.Matched
                                errorLeftId == item.wordId -> MatchCardVisualState.Error
                                selectedLeftId == item.wordId -> MatchCardVisualState.Selected
                                else -> MatchCardVisualState.Normal
                            }
                            MatchPairCard(
                                state = visualState,
                                enabled = item.wordId !in matchedIds && !isResolvingError && !showBanner,
                                onClick = { onLeftTap(item) }
                            ) {
                                if (payload.mode == MatchPairsMode.AUDIO_HANZI) {
                                    MatchSpeakerGlyph()
                                } else {
                                    Text(
                                        text = item.hanzi,
                                        fontSize = if (item.hanzi.length >= 3) 24.sp else 34.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rightItems.forEach { item ->
                            val visualState = when {
                                item.wordId in matchedIds -> MatchCardVisualState.Matched
                                errorRightId == item.wordId -> MatchCardVisualState.Error
                                selectedRightId == item.wordId -> MatchCardVisualState.Selected
                                else -> MatchCardVisualState.Normal
                            }
                            MatchPairCard(
                                state = visualState,
                                enabled = item.wordId !in matchedIds && !isResolvingError && !showBanner,
                                onClick = { onRightTap(item) }
                            ) {
                                when (payload.mode) {
                                    MatchPairsMode.HANZI_MEANING -> Text(
                                        text = item.meaning,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    MatchPairsMode.HANZI_PINYIN -> Text(
                                        text = item.pinyin,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    MatchPairsMode.AUDIO_HANZI -> Text(
                                        text = item.hanzi,
                                        fontSize = if (item.hanzi.length >= 3) 24.sp else 34.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                MascotBubble(
                    message = mascotMessage,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))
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
            ResultBanner(
                isCorrect = true,
                title = "Ghép xong!",
                subtitle = if (mistakeCount == 0) {
                    "Không nhầm lần nào, quá đỉnh!"
                } else {
                    "Bạn ghép nhầm $mistakeCount lần. Lần sau sẽ nhanh hơn!"
                },
                buttonText = "Tiếp tục",
                onButton = {
                    showBanner = false
                    onContinue()
                }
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

@Composable
private fun MatchPairCard(
    state: MatchCardVisualState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressed = isPressed && enabled

    val shakeAnim = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == MatchCardVisualState.Error) {
            shakeAnim.snapTo(0f)
            shakeAnim.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 450
                    0f at 0
                    -8f at 55
                    8f at 110
                    -8f at 165
                    8f at 220
                    -5f at 290
                    5f at 360
                    0f at 450
                }
            )
        }
    }

    val offsetY = when {
        pressed -> 2.dp
        state == MatchCardVisualState.Selected -> (-2).dp
        else -> 0.dp
    }
    val shadowOffsetY = if (pressed) 2.dp else 4.dp

    val bgColor = when (state) {
        MatchCardVisualState.Normal -> Color.White
        MatchCardVisualState.Selected -> PinyinBg
        MatchCardVisualState.Matched -> SuccessBannerBg
        MatchCardVisualState.Error -> DangerBannerBg
    }
    val borderColor = when (state) {
        MatchCardVisualState.Normal -> LessonBorder
        MatchCardVisualState.Selected -> CorrectGlowColor
        MatchCardVisualState.Matched -> CorrectGlowColor
        MatchCardVisualState.Error -> ErrorColor
    }
    val shadowColor = when (state) {
        MatchCardVisualState.Normal -> LessonShadow
        MatchCardVisualState.Selected -> PinyinBorder
        MatchCardVisualState.Matched -> CorrectGlowColor
        MatchCardVisualState.Error -> ErrorColor
    }
    val cardAlpha = if (state == MatchCardVisualState.Matched) 0.55f else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .graphicsLayer {
                translationX = shakeAnim.value
                alpha = cardAlpha
            },
        contentAlignment = Alignment.TopCenter
    ) {
        if (state == MatchCardVisualState.Selected) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-2).dp)
                    .height(74.dp)
                    .border(4.dp, CorrectGlowColor.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            )
        }

        // Bottom 4dp shadow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = shadowOffsetY)
                .height(70.dp)
                .background(shadowColor, RoundedCornerShape(18.dp))
        )

        // Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = offsetY)
                .height(70.dp)
                .background(bgColor, RoundedCornerShape(18.dp))
                .border(2.dp, borderColor, RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
private fun MatchSpeakerGlyph(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(ListeningSpeakerStart, ListeningPurple)
                ),
                shape = CircleShape
            )
            .border(1.5.dp, ListeningSpeakerShadow.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.15f, h * 0.36f)
                lineTo(w * 0.36f, h * 0.36f)
                lineTo(w * 0.62f, h * 0.16f)
                lineTo(w * 0.62f, h * 0.84f)
                lineTo(w * 0.36f, h * 0.64f)
                lineTo(w * 0.15f, h * 0.64f)
                close()
            }
            drawPath(path, Color.White)
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = Color.White,
                startAngle = -40f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(w * 0.48f, h * 0.26f),
                size = Size(w * 0.42f, h * 0.48f),
                style = stroke
            )
        }
    }
}
