package com.example.chineselearningapp.feature.roadmap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseInOutQuad
import androidx.compose.animation.core.EaseOutQuad
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.DangerBannerBg
import com.example.chineselearningapp.core.designsystem.DangerBorder
import com.example.chineselearningapp.core.designsystem.DangerColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.SuccessStrokeColor
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.masteryLevelToken
import com.example.chineselearningapp.core.feedback.rememberHapticsManager
import com.example.chineselearningapp.domain.model.MascotExpression
import com.example.chineselearningapp.domain.review.ReviewSessionResult
import com.example.chineselearningapp.domain.review.ReviewSessionWordOutcome
import com.example.chineselearningapp.domain.review.ReviewWordMetadata
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private val ReviewEaseOutExpo = Easing { fraction ->
    if (fraction >= 1f) 1f else 1f - 2.0.pow(-10.0 * fraction).toFloat()
}

@Composable
fun ReviewSummaryScreen(
    result: ReviewSessionResult,
    wordsById: Map<String, ReviewWordMetadata>,
    elapsedSeconds: Int,
    onWordClick: (wordId: String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val hapticsManager = rememberHapticsManager()
    val scrollState = rememberScrollState()

    val totalWords = result.wordResults.size.coerceAtLeast(1)
    val passedWords = result.wordResults.count { it.passed }
    val targetAccuracy = ((passedWords * 100f) / totalWords).toInt().coerceIn(0, 100)
    val targetSeconds = elapsedSeconds.coerceAtLeast(0)
    val targetXp = if (result.isReplay) 0 else result.xpAwarded

    val starCount = when {
        targetAccuracy >= 100 -> 3
        targetAccuracy >= 70 -> 2
        else -> 1
    }
    val isCelebrate = targetAccuracy >= 70

    // Entrance animatables matching LessonSummaryScreen
    val ribbonOffsetY = remember { Animatable(-100f) }
    val ribbonScale = remember { Animatable(0.8f) }

    val tigerInScale = remember { Animatable(0f) }
    val tigerInOffsetY = remember { Animatable(30f) }

    val star1Scale = remember { Animatable(0f) }
    val star1Rotation = remember { Animatable(-90f) }
    val star2Scale = remember { Animatable(0f) }
    val star2Rotation = remember { Animatable(-90f) }
    val star3Scale = remember { Animatable(0f) }
    val star3Rotation = remember { Animatable(-90f) }

    val sign1Drop = remember { Animatable(-90f) }
    val sign2Drop = remember { Animatable(-90f) }
    val sign3Drop = remember { Animatable(-90f) }
    val signNumbersProgress = remember { Animatable(0f) }

    val progressCardAlpha = remember { Animatable(0f) }
    val masteryBarProgress = remember { Animatable(0f) }

    val xpCardOffsetY = remember { Animatable(50f) }
    val xpCardAlpha = remember { Animatable(0f) }
    val xpProgress = remember { Animatable(0f) }

    val ctaAlpha = remember { Animatable(0f) }
    val ctaOffsetY = remember { Animatable(20f) }

    LaunchedEffect(Unit) {
        launch { ribbonOffsetY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)) }
        launch { ribbonScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)) }

        launch {
            delay(300)
            launch { tigerInScale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
            launch { tigerInOffsetY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
        }

        launch {
            delay(500)
            hapticsManager.perform(haptic, HapticFeedbackType.TextHandleMove)
            launch { star1Scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
            launch { star1Rotation.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
        }

        launch {
            delay(800)
            hapticsManager.perform(haptic, HapticFeedbackType.TextHandleMove)
            launch { star2Scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
            launch { star2Rotation.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
        }

        launch {
            delay(1100)
            hapticsManager.perform(haptic, HapticFeedbackType.TextHandleMove)
            launch { star3Scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
            launch { star3Rotation.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
        }

        launch {
            delay(1200)
            launch { sign1Drop.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
            launch {
                delay(150)
                sign2Drop.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                delay(300)
                sign3Drop.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                signNumbersProgress.animateTo(1f, tween(durationMillis = 1000, easing = ReviewEaseOutExpo))
            }
        }

        launch {
            delay(1500)
            launch { progressCardAlpha.animateTo(1f, tween(350)) }
            launch { masteryBarProgress.animateTo(1f, tween(durationMillis = 600, easing = EaseOutQuad)) }
        }

        launch {
            delay(1800)
            launch { xpCardOffsetY.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)) }
            launch { xpCardAlpha.animateTo(1f, tween(400)) }
            launch { xpProgress.animateTo(1f, tween(1200, easing = EaseOutQuad)) }
        }

        launch {
            delay(2200)
            launch { ctaOffsetY.animateTo(0f, tween(400, easing = EaseOutQuad)) }
            launch { ctaAlpha.animateTo(1f, tween(400)) }
        }
    }

    val loopTransition = rememberInfiniteTransition(label = "ReviewSummaryLoops")
    val tigerJump by loopTransition.animateFloat(
        initialValue = 0f,
        targetValue = -12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = EaseInOutQuad),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ReviewTigerJump"
    )
    val swayPhase by loopTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ReviewSwayPhase"
    )
    val swayAngle1 = 4f * sin(swayPhase)
    val swayAngle2 = 4f * sin(swayPhase - (0.5f / 3.0f * 2 * PI).toFloat())
    val swayAngle3 = 4f * sin(swayPhase - (1.0f / 3.0f * 2 * PI).toFloat())

    val shineProgress by loopTransition.animateFloat(
        initialValue = -1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ReviewXpShine"
    )

    val glowAlpha by if (result.mistakeCount == 0 && !result.isReplay) {
        loopTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800, easing = EaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ReviewGlowPulse"
        )
    } else {
        remember { mutableFloatStateOf(1.0f) }
    }

    val displayWords = (result.wordResults.size * signNumbersProgress.value).toInt()
    val displayAccuracy = (targetAccuracy * signNumbersProgress.value).toInt()
    val displaySeconds = (targetSeconds * signNumbersProgress.value).toInt()
    val displayXp = (targetXp * xpProgress.value).toInt()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF0F5533),
                    0.38f to Color(0xFF1A7A4A),
                    1.0f to Color(0xFFE8F5EE)
                )
            )
    ) {
        if (targetAccuracy >= 70) {
            ConfettiRain(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(4.dp))
                SummaryRibbon(
                    scale = ribbonScale.value,
                    offsetY = ribbonOffsetY.value
                )

                Spacer(Modifier.height(10.dp))

                StarRatingRow(
                    starCount = starCount,
                    star1Scale = star1Scale.value,
                    star1Rot = star1Rotation.value,
                    star2Scale = star2Scale.value,
                    star2Rot = star2Rotation.value,
                    star3Scale = star3Scale.value,
                    star3Rot = star3Rotation.value
                )

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier.size(width = 160.dp, height = 96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SunburstBackground(modifier = Modifier.size(190.dp))
                    com.example.chineselearningapp.core.designsystem.MascotView(
                        modifier = Modifier.graphicsLayer {
                            scaleX = tigerInScale.value
                            scaleY = tigerInScale.value
                            translationY = tigerInOffsetY.value + tigerJump.dp.toPx()
                        },
                        expression = if (isCelebrate) MascotExpression.CELEBRATE else MascotExpression.ENCOURAGE,
                        animateIdle = false,
                        size = 82.dp
                    )
                }

                Spacer(Modifier.height(10.dp))

                HangingWoodenSignsRow(
                    sign1Drop = sign1Drop.value,
                    sign2Drop = sign2Drop.value,
                    sign3Drop = sign3Drop.value,
                    sway1 = swayAngle1,
                    sway2 = swayAngle2,
                    sway3 = swayAngle3,
                    timeString = String.format(Locale.getDefault(), "%d:%02d", displaySeconds / 60, displaySeconds % 60),
                    accuracyString = "$displayAccuracy%",
                    scoreString = "$displayWords",
                    sign1Label = "Từ đã ôn",
                    sign1Value = "$displayWords",
                    sign1Kind = SignIconKind.Check,
                    sign2Label = "Chính xác",
                    sign2Value = "$displayAccuracy%",
                    sign2Kind = SignIconKind.Bullseye,
                    sign3Label = "Thời gian",
                    sign3Value = String.format(Locale.getDefault(), "%d:%02d", displaySeconds / 60, displaySeconds % 60),
                    sign3Kind = SignIconKind.Clock
                )

                if (result.leveledUpWords.isNotEmpty() || result.attentionWords.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    ReviewProgressCard(
                        leveledUpWords = result.leveledUpWords,
                        attentionWords = result.attentionWords,
                        wordsById = wordsById,
                        masteryBarProgress = masteryBarProgress.value,
                        alpha = progressCardAlpha.value,
                        onWordClick = onWordClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))

                XpCard(
                    xp = displayXp,
                    mistakeCount = result.mistakeCount,
                    alpha = xpCardAlpha.value,
                    offsetY = xpCardOffsetY.value,
                    glowAlpha = glowAlpha,
                    shineProgress = shineProgress,
                    isReplay = result.isReplay,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
            }

            SummaryCtaButton(
                text = "Tiếp tục",
                onClick = onContinue,
                enabled = true,
                alpha = ctaAlpha.value,
                offsetY = ctaOffsetY.value,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewProgressCard(
    leveledUpWords: List<ReviewSessionWordOutcome>,
    attentionWords: List<ReviewSessionWordOutcome>,
    wordsById: Map<String, ReviewWordMetadata>,
    masteryBarProgress: Float,
    alpha: Float,
    onWordClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.graphicsLayer { this.alpha = alpha }
    ) {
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TIẾN BỘ",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.08.em,
                color = MeaningLabel
            )

            if (leveledUpWords.isNotEmpty()) {
                val visible = leveledUpWords.take(6)
                val extraCount = (leveledUpWords.size - 6).coerceAtLeast(0)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visible.forEach { outcome ->
                        val hanzi = wordsById[outcome.wordId]?.simplified ?: outcome.wordId
                        LeveledUpWordChip(
                            hanzi = hanzi,
                            levelBefore = outcome.levelBefore,
                            levelAfter = outcome.levelAfter,
                            progressFraction = masteryBarProgress
                        )
                    }
                    if (extraCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PinyinBg,
                            border = BorderStroke(1.5.dp, PinyinBorder)
                        ) {
                            Text(
                                text = "+$extraCount",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SuccessStrokeColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (attentionWords.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CẦN CHÚ Ý",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.08.em,
                        color = DangerColor
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attentionWords.forEach { outcome ->
                            val meta = wordsById[outcome.wordId]
                            val hanzi = meta?.simplified ?: outcome.wordId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DangerBannerBg,
                                border = BorderStroke(1.5.dp, DangerBorder),
                                modifier = Modifier.clickable { onWordClick(outcome.wordId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = hanzi,
                                        fontSize = 16.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = TextPrimary
                                    )
                                    val detail = meta?.meaning?.takeIf { it.isNotBlank() }
                                    if (detail != null) {
                                        Text(
                                            text = detail,
                                            fontSize = 12.sp,
                                            color = DangerColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeveledUpWordChip(
    hanzi: String,
    levelBefore: Int,
    levelAfter: Int,
    progressFraction: Float,
    modifier: Modifier = Modifier
) {
    val startFraction = (levelBefore.coerceIn(0, 5)) / 5f
    val endFraction = (levelAfter.coerceIn(0, 5)) / 5f
    val animatedFill = (startFraction + (endFraction - startFraction) * progressFraction).coerceIn(0f, 1f)
    val barColor = masteryLevelToken(levelAfter).barColor

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = PinyinBg,
        border = BorderStroke(1.5.dp, PinyinBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = hanzi,
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Serif,
                    color = TextPrimary
                )
                Text(
                    text = "↑",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SuccessStrokeColor
                )
            }
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(LessonBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFill)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor)
                )
            }
        }
    }
}
