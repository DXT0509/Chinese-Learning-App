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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import com.example.chineselearningapp.core.designsystem.DangerCardShadow
import com.example.chineselearningapp.core.designsystem.DangerColor
import com.example.chineselearningapp.core.designsystem.DemoGridColor
import com.example.chineselearningapp.core.designsystem.ErrorColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.SentenceOrderChipBg
import com.example.chineselearningapp.core.designsystem.SentenceOrderChipBorder
import com.example.chineselearningapp.core.designsystem.SentenceOrderChipText
import com.example.chineselearningapp.core.designsystem.SuccessBannerBg
import com.example.chineselearningapp.core.designsystem.Surface0
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.domain.review.ReviewStepPayload
import kotlinx.coroutines.delay

private data class IndexedToken(
    val id: Int,
    val text: String
)

private val FALLBACK_DISTRACTORS = listOf("不", "吗", "很", "也")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceOrderScreen(
    payload: ReviewStepPayload.SentenceOrder,
    stepKey: String,
    progress: Float,
    canGoBack: Boolean,
    distractorTokens: List<String> = emptyList(),
    acceptedSentences: List<String> = listOf(payload.sentence),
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

    // Build bank = shuffledTokens + 1..2 learned-word distractors
    val bankTokens = remember(stepKey, payload.shuffledTokens, distractorTokens) {
        val base = payload.shuffledTokens.toMutableList()
        val chosenDistractors = (distractorTokens + FALLBACK_DISTRACTORS)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !payload.sentence.contains(it) && it !in base }
            .distinct()
            .take(if (base.size <= 3) 2 else 1)
        val combined = (base + chosenDistractors).shuffled()
        combined.mapIndexed { idx, text -> IndexedToken(id = idx, text = text) }
    }

    val trayTokenIds = remember(stepKey) { mutableStateListOf<Int>() }
    var isEvaluated by rememberSaveable(stepKey) { mutableStateOf(false) }
    var isAnswerCorrect by rememberSaveable(stepKey) { mutableStateOf<Boolean?>(null) }
    var showBanner by remember(stepKey) { mutableStateOf(false) }
    var confettiTrigger by remember(stepKey) { mutableIntStateOf(0) }
    var trayCenter by remember { mutableStateOf(Offset.Zero) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    val trayShake = remember(stepKey) { Animatable(0f) }

    BackHandler {
        if (showSettingsSheet) showSettingsSheet = false else onBack()
    }

    LaunchedEffect(showSettingsSheet) {
        if (showSettingsSheet) speech.stop()
    }

    fun normalizeSentence(raw: String): String =
        raw.replace(Regex("[\\s，。！？、,.!?]"), "")

    fun handleCheck() {
        if (trayTokenIds.isEmpty() || isEvaluated) return
        isEvaluated = true

        val built = trayTokenIds.mapNotNull { id ->
            bankTokens.firstOrNull { it.id == id }?.text
        }.joinToString("")

        val normalizedBuilt = normalizeSentence(built)
        val accepted = (acceptedSentences + payload.sentence).map { normalizeSentence(it) }
        val correct = normalizedBuilt in accepted
        isAnswerCorrect = correct
        onAnswerChecked(correct)

        if (correct) {
            feedbackPlayer.playCorrect()
            confettiTrigger++
            showBanner = true
        } else {
            feedbackPlayer.playIncorrect()
            showBanner = true
        }
    }

    LaunchedEffect(isAnswerCorrect) {
        if (isAnswerCorrect == false) {
            trayShake.snapTo(0f)
            trayShake.animateTo(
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
            delay(150)
            speech.speakWithRate(1.0f)
        }
    }

    val trayBorderColor = when (isAnswerCorrect) {
        true -> CorrectGlowColor
        false -> ErrorColor
        null -> LessonBorder
    }
    val trayShadowColor = when (isAnswerCorrect) {
        true -> CorrectGlowColor
        false -> DangerCardShadow
        null -> LessonShadow
    }
    val trayBgColor = when (isAnswerCorrect) {
        true -> SuccessBannerBg
        false -> DangerBannerBg
        null -> Color.White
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
                    text = "🧩 XẾP CÂU",
                    bgColor = SentenceOrderChipBg,
                    borderColor = SentenceOrderChipBorder,
                    textColor = SentenceOrderChipText
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Vietnamese prompt card (floating card, centered, padding 8x14dp)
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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Answer Tray (min height 76dp, padding 10dp, dashed line 2dp #d9ebe0 at bottom)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = trayShake.value }
                        .onGloballyPositioned { coords ->
                            trayCenter = coords.boundsInRoot().center
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 4.dp)
                            .background(trayShadowColor, RoundedCornerShape(20.dp))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp)
                            .background(trayBgColor, RoundedCornerShape(20.dp))
                            .border(2.dp, trayBorderColor, RoundedCornerShape(20.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            trayTokenIds.forEach { tokenId ->
                                val token = bankTokens.firstOrNull { it.id == tokenId }
                                if (token != null) {
                                    WordTile3D(
                                        text = token.text,
                                        enabled = !isEvaluated,
                                        popIn = true,
                                        onClick = {
                                            if (!isEvaluated) {
                                                trayTokenIds.remove(tokenId)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Dashed placement guide line 2dp #d9ebe0
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        ) {
                            drawLine(
                                color = DemoGridColor,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Word Bank
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    bankTokens.forEach { token ->
                        val isUsedInTray = token.id in trayTokenIds
                        if (isUsedInTray) {
                            // Invisible placeholder to prevent layout shift
                            Box(modifier = Modifier.graphicsLayer { alpha = 0f }) {
                                WordTile3D(
                                    text = token.text,
                                    enabled = false,
                                    popIn = false,
                                    onClick = {}
                                )
                            }
                        } else {
                            WordTile3D(
                                text = token.text,
                                enabled = !isEvaluated,
                                popIn = false,
                                onClick = {
                                    if (!isEvaluated) {
                                        trayTokenIds.add(token.id)
                                    }
                                }
                            )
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
                    enabled = trayTokenIds.isNotEmpty() && !isEvaluated && !showBanner
                )
            }
        }

        ConfettiOverlay(
            trigger = confettiTrigger,
            originCenter = trayCenter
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
                title = if (correct) "Xếp chuẩn!" else "Chưa đúng rồi",
                subtitle = if (correct) {
                    "${payload.sentence} · ${payload.pinyin}"
                } else {
                    "Câu đúng là"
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

@Composable
private fun WordTile3D(
    text: String,
    enabled: Boolean,
    popIn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressed = isPressed && enabled

    val scaleAnim = remember { Animatable(if (popIn) 0.6f else 1f) }
    LaunchedEffect(popIn) {
        if (popIn) {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.6f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val offsetY = if (pressed) 2.dp else 0.dp
    val shadowY = if (pressed) 2.dp else 4.dp

    Box(
        modifier = modifier
            .height(56.dp)
            .defaultMinSize(minWidth = 56.dp)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = 4.dp)
                .offset(y = shadowY)
                .background(LessonShadow, RoundedCornerShape(14.dp))
        )
        Box(
            modifier = Modifier
                .offset(y = offsetY)
                .height(52.dp)
                .defaultMinSize(minWidth = 56.dp)
                .background(Color.White, RoundedCornerShape(14.dp))
                .border(2.dp, LessonBorder, RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 28.sp,
                fontFamily = FontFamily.Serif,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}
