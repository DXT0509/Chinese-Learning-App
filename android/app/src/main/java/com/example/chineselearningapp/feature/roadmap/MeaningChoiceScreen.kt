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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import com.example.chineselearningapp.core.designsystem.DangerBorder
import com.example.chineselearningapp.core.designsystem.DangerColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.ListeningQuestionText
import com.example.chineselearningapp.core.designsystem.MascotBubble
import com.example.chineselearningapp.core.designsystem.SemanticBg
import com.example.chineselearningapp.core.designsystem.SemanticBorder
import com.example.chineselearningapp.core.designsystem.SemanticText
import com.example.chineselearningapp.core.designsystem.Surface0
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.domain.model.Word
import com.example.chineselearningapp.domain.review.MeaningChoiceDirection
import com.example.chineselearningapp.domain.review.ReviewStepPayload

private val MEANING_SUCCESS_TITLES = listOf("Chuẩn luôn!", "Nhớ tốt lắm!", "Đúng rồi!")

@Composable
fun MeaningChoiceScreen(
    answerWord: Word,
    payload: ReviewStepPayload.MeaningChoice,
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
    val feedbackPlayer = rememberWritingFeedbackPlayer { audioVolume }

    var selectedIndex by rememberSaveable(stepKey) { mutableStateOf<Int?>(null) }
    var isEvaluated by rememberSaveable(stepKey) { mutableStateOf(false) }
    var isAnswerCorrect by rememberSaveable(stepKey) { mutableStateOf<Boolean?>(null) }
    var showBanner by remember(stepKey) { mutableStateOf(false) }
    var successTitle by remember(stepKey) { mutableStateOf(MEANING_SUCCESS_TITLES.first()) }
    var confettiTrigger by remember(stepKey) { mutableIntStateOf(0) }
    var gridCenter by remember { mutableStateOf(Offset.Zero) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(stepKey) {
        showBanner = false
    }

    BackHandler {
        if (showSettingsSheet) showSettingsSheet = false else onBack()
    }

    fun handleCheck() {
        val chosenIndex = selectedIndex ?: return
        if (isEvaluated) return
        isEvaluated = true

        val chosen = payload.options.getOrNull(chosenIndex)
        val correct = chosen?.hanzi == answerWord.hanzi && chosen?.meaning == answerWord.meaning
        isAnswerCorrect = correct
        onAnswerChecked(correct)

        if (correct) {
            successTitle = MEANING_SUCCESS_TITLES.random()
            feedbackPlayer.playCorrect()
            confettiTrigger++
            showBanner = true
        } else {
            feedbackPlayer.playIncorrect()
            showBanner = true
        }
    }

    val isHanziToMeaning = payload.direction == MeaningChoiceDirection.HANZI_TO_MEANING
    val questionLine = if (isHanziToMeaning) {
        "Chữ Hán này có nghĩa là gì?"
    } else {
        "Chọn chữ Hán đúng với nghĩa sau"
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
                    text = "💡 CHỌN NGHĨA",
                    bgColor = SemanticBg,
                    borderColor = SemanticBorder,
                    textColor = SemanticText
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = questionLine,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ListeningQuestionText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Prompt card
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 5.dp)
                            .background(LessonShadow, RoundedCornerShape(22.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 112.dp)
                            .background(Color.White, RoundedCornerShape(22.dp))
                            .border(2.dp, LessonBorder, RoundedCornerShape(22.dp))
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isHanziToMeaning) {
                            Text(
                                text = answerWord.hanzi.orEmpty(),
                                fontSize = 64.sp,
                                fontFamily = FontFamily.Serif,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = answerWord.meaning.orEmpty(),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // 2x2 options grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            gridCenter = coords.boundsInRoot().center
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    payload.options.chunked(2).forEachIndexed { rowIndex, rowWords ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowWords.forEachIndexed { colIndex, optionWord ->
                                val index = rowIndex * 2 + colIndex
                                val isSelected = selectedIndex == index
                                val isOptionCorrect = optionWord.hanzi == answerWord.hanzi &&
                                    optionWord.meaning == answerWord.meaning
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
                                    onClick = { if (!isEvaluated) selectedIndex = index },
                                    cardHeight = 92.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isHanziToMeaning) {
                                        Text(
                                            text = optionWord.meaning.orEmpty(),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TextPrimary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = optionWord.hanzi.orEmpty(),
                                            fontSize = if ((optionWord.hanzi?.length ?: 0) >= 3) 30.sp else 44.sp,
                                            fontFamily = FontFamily.Serif,
                                            color = TextPrimary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (rowWords.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                MascotBubble(
                    message = "Chọn đáp án chính xác nhất nhé 💡",
                    modifier = Modifier.fillMaxWidth()
                )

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
                    enabled = selectedIndex != null && !isEvaluated && !showBanner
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
            val hanziText = answerWord.hanzi.orEmpty()
            val pinyinText = answerWord.pinyin.orEmpty()
            val meaningText = answerWord.meaning.orEmpty()
            ResultBanner(
                isCorrect = correct,
                title = if (correct) successTitle else "Chưa đúng rồi",
                subtitle = if (correct) {
                    "$hanziText · $pinyinText · $meaningText"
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
                                    text = hanziText,
                                    fontSize = 24.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = TextPrimary
                                )
                                val detail = listOf(pinyinText, meaningText)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        text = detail,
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
