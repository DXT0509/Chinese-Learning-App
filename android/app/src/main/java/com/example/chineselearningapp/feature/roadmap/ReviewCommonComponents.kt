package com.example.chineselearningapp.feature.roadmap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.CorrectGlowColor
import com.example.chineselearningapp.core.designsystem.DangerBannerBg
import com.example.chineselearningapp.core.designsystem.DangerCardShadow
import com.example.chineselearningapp.core.designsystem.ErrorColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.NewWordChipBg
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.SuccessBannerBg
import com.example.chineselearningapp.core.designsystem.SuccessStrokeColor

internal enum class ReviewOptionState {
    Normal,
    Selected,
    Correct,
    Incorrect
}

@Composable
internal fun ReviewTopHeader(
    progress: Float,
    canGoBack: Boolean,
    isRetry: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LessonTopBar(
            progress = progress,
            canGoBack = canGoBack,
            onBack = onBack,
            onSettings = onSettings
        )
        if (isRetry) {
            ReviewRetryBadge(
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
internal fun ReviewRetryBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(NewWordChipBg, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = "LÀM LẠI",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.06.em,
            color = NewWordChipText
        )
    }
}

@Composable
internal fun ReviewExerciseChip(
    text: String,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(20.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.06.em,
            color = textColor
        )
    }
}

/**
 * Shared 3D OptionCard for Review screens (ToneChoice, MeaningChoice, FillBlank).
 * Height 92dp, rounded 20dp, bottom shadow 5dp, shake ±9dp 500ms on Incorrect,
 * result badge 24dp at top-right corner.
 */
@Composable
internal fun ReviewOptionCard(
    state: ReviewOptionState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardHeight: Dp = 92.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressed = isPressed && enabled

    val shakeAnim = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == ReviewOptionState.Incorrect) {
            shakeAnim.snapTo(0f)
            shakeAnim.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 500
                    0f at 0
                    -9f at 50
                    9f at 100
                    -9f at 150
                    9f at 200
                    -6f at 275
                    6f at 350
                    -3f at 425
                    0f at 500
                }
            )
        }
    }

    val baseOffsetY = when {
        pressed -> 3.dp
        state == ReviewOptionState.Selected -> (-2).dp
        else -> 0.dp
    }
    val shadowOffsetY = if (pressed) 2.dp else 5.dp

    val backgroundColor = when (state) {
        ReviewOptionState.Normal -> Color.White
        ReviewOptionState.Selected -> PinyinBg
        ReviewOptionState.Correct -> SuccessBannerBg
        ReviewOptionState.Incorrect -> DangerBannerBg
    }

    val borderColor = when (state) {
        ReviewOptionState.Normal -> LessonBorder
        ReviewOptionState.Selected -> CorrectGlowColor
        ReviewOptionState.Correct -> CorrectGlowColor
        ReviewOptionState.Incorrect -> ErrorColor
    }

    val shadowColor = when (state) {
        ReviewOptionState.Normal -> LessonShadow
        ReviewOptionState.Selected -> PinyinBorder
        ReviewOptionState.Correct -> CorrectGlowColor
        ReviewOptionState.Incorrect -> DangerCardShadow
    }

    Box(
        modifier = modifier
            .height(cardHeight + 8.dp)
            .graphicsLayer { translationX = shakeAnim.value },
        contentAlignment = Alignment.TopCenter
    ) {
        if (state == ReviewOptionState.Selected) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-2).dp)
                    .height(cardHeight + 4.dp)
                    .border(4.dp, CorrectGlowColor.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
            )
        }

        // Bottom shadow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = shadowOffsetY)
                .height(cardHeight)
                .background(shadowColor, RoundedCornerShape(20.dp))
        )

        // Card surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = baseOffsetY)
                .height(cardHeight)
                .background(backgroundColor, RoundedCornerShape(20.dp))
                .border(2.dp, borderColor, RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
            content = content
        )

        if (state == ReviewOptionState.Correct) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(24.dp)
                    .background(SuccessStrokeColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val path = Path().apply {
                        moveTo(size.width * 0.22f, size.height * 0.52f)
                        lineTo(size.width * 0.44f, size.height * 0.74f)
                        lineTo(size.width * 0.80f, size.height * 0.28f)
                    }
                    drawPath(path, Color.White, style = stroke)
                }
            }
        } else if (state == ReviewOptionState.Incorrect) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(24.dp)
                    .background(ErrorColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val strokeWidth = 2.4.dp.toPx()
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.25f, size.height * 0.25f),
                        end = Offset(size.width * 0.75f, size.height * 0.75f),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.75f, size.height * 0.25f),
                        end = Offset(size.width * 0.25f, size.height * 0.75f),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
