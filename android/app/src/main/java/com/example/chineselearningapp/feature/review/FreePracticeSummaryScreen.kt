package com.example.chineselearningapp.feature.review

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.MascotView
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.NewWordChipBg
import com.example.chineselearningapp.core.designsystem.NewWordChipBorder
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.ScreenGradientMid
import com.example.chineselearningapp.core.designsystem.ScreenGradientTop
import com.example.chineselearningapp.core.designsystem.SubtleMutedText
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.domain.model.MascotExpression
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.feature.roadmap.ConfettiRain
import com.example.chineselearningapp.feature.roadmap.LessonPrimary3DButton
import com.example.chineselearningapp.feature.roadmap.SummaryRibbon
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreePracticeSummaryScreen(
    wordCount: Int,
    accuracyPercent: Int,
    elapsedSeconds: Int,
    attentionWords: List<LearnedWord>,
    onOpenWord: (String) -> Unit,
    onPracticeAgain: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onDone() }

    val isHappy = accuracyPercent >= 70
    val ribbonOffsetY = remember { Animatable(-80f) }
    val ribbonScale = remember { Animatable(0.85f) }
    val statsProgress = remember { Animatable(0f) }

    LaunchedEffect(wordCount, accuracyPercent, elapsedSeconds) {
        statsProgress.snapTo(0f)
        launch {
            ribbonOffsetY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        }
        launch {
            ribbonScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        }
        statsProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
        )
    }

    val displayedWords = (wordCount * statsProgress.value).roundToInt().coerceIn(0, wordCount)
    val displayedAccuracy = (accuracyPercent * statsProgress.value).roundToInt().coerceIn(0, accuracyPercent)
    val displayedSeconds = (elapsedSeconds * statsProgress.value).roundToInt().coerceIn(0, elapsedSeconds)
    val formattedTime = String.format(
        Locale.getDefault(),
        "%d:%02d",
        displayedSeconds / 60,
        displayedSeconds % 60
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ScreenGradientTop, ScreenGradientMid, Color.White)))
    ) {
        if (isHappy) {
            ConfettiRain(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))

            SummaryRibbon(
                scale = ribbonScale.value,
                offsetY = ribbonOffsetY.value,
                title = "Luyện xong!"
            )

            Spacer(Modifier.height(18.dp))

            MascotView(
                expression = if (isHappy) MascotExpression.HAPPY else MascotExpression.ENCOURAGE,
                animateIdle = true,
                size = 96.dp
            )

            Spacer(Modifier.height(18.dp))

            // 3 horizontal stat cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryStatCard(
                    label = "Số từ",
                    value = "$displayedWords",
                    modifier = Modifier.weight(1f)
                )
                SummaryStatCard(
                    label = "Chính xác",
                    value = "$displayedAccuracy%",
                    modifier = Modifier.weight(1f)
                )
                SummaryStatCard(
                    label = "Thời gian",
                    value = formattedTime,
                    modifier = Modifier.weight(1f)
                )
            }

            if (attentionWords.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "TỪ CẦN CHÚ Ý",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.08.em,
                        color = MeaningLabel
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val visible = attentionWords.take(6)
                        val overflow = attentionWords.size - visible.size
                        visible.forEach { word ->
                            AttentionWordChip(
                                hanzi = word.simplified,
                                onClick = { onOpenWord(word.wordId) }
                            )
                        }
                        if (overflow > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NewWordChipBg, RoundedCornerShape(12.dp))
                                    .border(1.5.dp, NewWordChipBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+$overflow",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NewWordChipText
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(20.dp))

            Text(
                text = "Ôn tập tự do không thay đổi lịch ôn tập ngắt quãng.",
                fontSize = 11.sp,
                color = SubtleMutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            LessonPrimary3DButton(
                text = "Luyện tiếp",
                onClick = onPracticeAgain
            )

            Spacer(Modifier.height(4.dp))

            TextButton(onClick = onDone) {
                Text(
                    text = "Xong",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = PrimaryDark
                )
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier.padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .background(LessonShadow, shape)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Surface2, shape)
                .border(2.dp, LessonBorder, shape)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryDark,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = MeaningLabel,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AttentionWordChip(
    hanzi: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(Surface2, shape)
            .border(1.5.dp, LessonBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = hanzi,
            fontSize = 18.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}
