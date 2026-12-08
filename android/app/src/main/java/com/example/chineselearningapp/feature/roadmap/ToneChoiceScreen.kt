package com.example.chineselearningapp.feature.roadmap

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.DangerBorder
import com.example.chineselearningapp.core.designsystem.DangerColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.ListeningPurple
import com.example.chineselearningapp.core.designsystem.ListeningQuestionText
import com.example.chineselearningapp.core.designsystem.ListeningSpeakerShadow
import com.example.chineselearningapp.core.designsystem.ListeningSpeakerStart
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.Surface0
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.ToneChoiceChipBg
import com.example.chineselearningapp.core.designsystem.ToneChoiceChipBorder
import com.example.chineselearningapp.core.designsystem.ToneChoiceChipText
import com.example.chineselearningapp.domain.review.ReviewStepPayload
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun toneDescription(tone: Int): String = when (tone) {
    1 -> "ngang cao"
    2 -> "lên"
    3 -> "gập xuống rồi lên"
    4 -> "xuống mạnh"
    else -> ""
}

@Composable
fun ToneChoiceScreen(
    hanzi: String,
    payload: ReviewStepPayload.ToneChoice,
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
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val appPreferences = remember(context) { AppPreferences(context.applicationContext) }
    val audioVolume by appPreferences.audioVolume.collectAsState(initial = 1.0f)
    val speech = rememberWordSpeech(hanzi, volume = audioVolume)
    val feedbackPlayer = rememberWritingFeedbackPlayer { audioVolume }

    var selectedTone by rememberSaveable(stepKey) { mutableStateOf<Int?>(null) }
    var isEvaluated by rememberSaveable(stepKey) { mutableStateOf(false) }
    var isAnswerCorrect by rememberSaveable(stepKey) { mutableStateOf<Boolean?>(null) }
    var showBanner by remember(stepKey) { mutableStateOf(false) }
    var confettiTrigger by remember(stepKey) { mutableIntStateOf(0) }
    var gridCenter by remember { mutableStateOf(Offset.Zero) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(stepKey, hanzi) {
        showBanner = false
        delay(300)
        speech.speakWithRate(1.0f)
    }

    BackHandler {
        if (showSettingsSheet) showSettingsSheet = false else onBack()
    }

    LaunchedEffect(showSettingsSheet) {
        if (showSettingsSheet) speech.stop()
    }

    fun handleCheck() {
        val chosen = selectedTone ?: return
        if (isEvaluated) return
        isEvaluated = true
        val correct = chosen == payload.correctTone
        isAnswerCorrect = correct
        onAnswerChecked(correct)

        if (correct) {
            feedbackPlayer.playCorrect()
            confettiTrigger++
            showBanner = true
        } else {
            feedbackPlayer.playIncorrect()
            showBanner = true
            scope.launch {
                delay(500)
                speech.speakWithRate(1.0f)
            }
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
                    text = "🎵 CHỌN THANH ĐIỆU",
                    bgColor = ToneChoiceChipBg,
                    borderColor = ToneChoiceChipBorder,
                    textColor = ToneChoiceChipText
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Từ này đọc thanh mấy?",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ListeningQuestionText
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Hanzi card 140x120dp, rounded 24dp, border 2dp #d6e9de, bottom shadow 6dp #c8e0d2
                Box(
                    modifier = Modifier
                        .width(140.dp)
                        .height(126.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 140.dp, height = 120.dp)
                            .offset(y = 6.dp)
                            .background(LessonShadow, RoundedCornerShape(24.dp))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 140.dp, height = 120.dp)
                            .background(Color.White, RoundedCornerShape(24.dp))
                            .border(2.dp, LessonBorder, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = hanzi,
                            fontSize = 78.sp,
                            fontFamily = FontFamily.Serif,
                            color = TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 52dp round speaker button
                ToneSpeakerButton(
                    onClick = { speech.speakWithRate(1.0f) }
                )

                Spacer(modifier = Modifier.height(22.dp))

                // 2x2 grid of ToneOptionCards
                val tones = payload.options.ifEmpty { listOf(1, 2, 3, 4) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            gridCenter = coords.boundsInRoot().center
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    tones.chunked(2).forEach { rowTones ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTones.forEach { tone ->
                                val isSelected = selectedTone == tone
                                val isCorrectTone = tone == payload.correctTone
                                val cardState = when {
                                    !isEvaluated -> if (isSelected) ReviewOptionState.Selected else ReviewOptionState.Normal
                                    isSelected && isCorrectTone -> ReviewOptionState.Correct
                                    isSelected && !isCorrectTone -> ReviewOptionState.Incorrect
                                    !isSelected && isCorrectTone -> ReviewOptionState.Correct
                                    else -> ReviewOptionState.Normal
                                }
                                ReviewOptionCard(
                                    state = cardState,
                                    enabled = !isEvaluated,
                                    onClick = { if (!isEvaluated) selectedTone = tone },
                                    cardHeight = 92.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        ToneCurveCanvas(
                                            tone = tone,
                                            modifier = Modifier.size(width = 60.dp, height = 40.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Thanh $tone",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = toneDescription(tone),
                                            fontSize = 11.sp,
                                            color = MeaningLabel
                                        )
                                    }
                                }
                            }
                            if (rowTones.size == 1) {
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
                    enabled = selectedTone != null && !isEvaluated && !showBanner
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
            val desc = toneDescription(payload.correctTone)
            ResultBanner(
                isCorrect = correct,
                title = if (correct) "Nghe chuẩn!" else "Chưa đúng rồi",
                subtitle = if (correct) {
                    "${payload.syllable} · thanh ${payload.correctTone} ($desc)"
                } else {
                    "Đáp án đúng là"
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
                                    text = payload.syllable,
                                    fontSize = 22.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "thanh ${payload.correctTone} · $desc",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DangerColor
                                )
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

@Composable
private fun ToneCurveCanvas(
    tone: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 60f
        val sy = size.height / 40f
        fun pt(x: Float, y: Float) = Offset(x * sx, y * sy)

        val stroke = Stroke(
            width = 5.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        val startPoint: Offset
        val path = Path()
        when (tone) {
            1 -> {
                startPoint = pt(6f, 8f)
                path.moveTo(startPoint.x, startPoint.y)
                path.lineTo(54f * sx, 8f * sy)
            }
            2 -> {
                startPoint = pt(6f, 32f)
                path.moveTo(startPoint.x, startPoint.y)
                path.lineTo(54f * sx, 8f * sy)
            }
            3 -> {
                startPoint = pt(6f, 14f)
                path.moveTo(startPoint.x, startPoint.y)
                path.lineTo(22f * sx, 32f * sy)
                path.lineTo(54f * sx, 10f * sy)
            }
            else -> {
                startPoint = pt(6f, 8f)
                path.moveTo(startPoint.x, startPoint.y)
                path.lineTo(54f * sx, 32f * sy)
            }
        }

        drawPath(path = path, color = ListeningPurple, style = stroke)
        drawCircle(
            color = ListeningPurple,
            radius = 3.5.dp.toPx(),
            center = startPoint
        )
    }
}

@Composable
private fun ToneSpeakerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offsetY = if (isPressed) 3.dp else 0.dp
    val shadowY = if (isPressed) 2.dp else 5.dp

    Box(
        modifier = modifier.size(width = 52.dp, height = 57.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .offset(y = shadowY)
                .size(52.dp)
                .background(ListeningSpeakerShadow, CircleShape)
        )
        Box(
            modifier = Modifier
                .offset(y = offsetY)
                .size(52.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(ListeningSpeakerStart, ListeningPurple)
                    ),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(24.dp)) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.36f)
                    lineTo(w * 0.36f, h * 0.36f)
                    lineTo(w * 0.60f, h * 0.16f)
                    lineTo(w * 0.60f, h * 0.84f)
                    lineTo(w * 0.36f, h * 0.64f)
                    lineTo(w * 0.12f, h * 0.64f)
                    close()
                }
                drawPath(path, Color.White)
                val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color.White,
                    startAngle = -40f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(w * 0.46f, h * 0.24f),
                    size = Size(w * 0.44f, h * 0.52f),
                    style = stroke
                )
            }
        }
    }
}
