package com.example.chineselearningapp.feature.review

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.ToolbarTextColor
import com.example.chineselearningapp.domain.model.FreePracticeCountOption
import com.example.chineselearningapp.domain.model.FreePracticeEmptyReason
import com.example.chineselearningapp.domain.model.FreePracticeFilter
import com.example.chineselearningapp.domain.model.FreePracticeMode
import com.example.chineselearningapp.domain.model.FreePracticeWordFilter
import com.example.chineselearningapp.domain.model.PoolResult
import com.example.chineselearningapp.feature.roadmap.LessonPrimary3DButton
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreePracticeSheet(
    filter: FreePracticeFilter,
    poolResult: PoolResult,
    onCountChange: (FreePracticeCountOption) -> Unit,
    onWordFilterChange: (FreePracticeWordFilter) -> Unit,
    onModeChange: (FreePracticeMode) -> Unit,
    onStart: () -> Unit,
    onStartOfficialReview: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val scrimAlpha = remember { Animatable(0f) }
    val sheetOffsetY = remember { Animatable(1200f) }
    var isClosing by remember { mutableStateOf(false) }

    fun dismissWithAnimation(afterDismiss: () -> Unit = onDismiss) {
        if (isClosing) return
        isClosing = true
        scope.launch {
            launch {
                scrimAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutLinearInEasing)
                )
            }
            sheetOffsetY.animateTo(
                targetValue = 1200f,
                animationSpec = tween(durationMillis = 200, easing = FastOutLinearInEasing)
            )
            afterDismiss()
        }
    }

    LaunchedEffect(Unit) {
        launch {
            scrimAlpha.animateTo(
                targetValue = 0.40f,
                animationSpec = tween(durationMillis = 250, easing = LinearOutSlowInEasing)
            )
        }
        sheetOffsetY.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = 0.7f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    BackHandler(enabled = true) {
        dismissWithAnimation()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { dismissWithAnimation() }
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset { IntOffset(0, sheetOffsetY.value.roundToInt().coerceAtLeast(0)) }
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    spotColor = Color.Black.copy(alpha = 0.25f)
                )
                .background(
                    color = Color.White,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                )
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            if (dragAmount > 0) {
                                scope.launch {
                                    sheetOffsetY.snapTo(sheetOffsetY.value + dragAmount)
                                }
                            }
                        },
                        onDragEnd = {
                            if (sheetOffsetY.value > 120f) {
                                dismissWithAnimation()
                            } else {
                                scope.launch {
                                    sheetOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.7f)
                                    )
                                }
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .padding(top = 10.dp, start = 16.dp, end = 16.dp, bottom = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Grab handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 40.dp, height = 4.dp)
                        .background(LessonBorder, RoundedCornerShape(2.dp))
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Ôn tập tự do",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                Text(
                    text = "Luyện thêm, không ảnh hưởng lịch ôn",
                    fontSize = 12.sp,
                    color = MeaningLabel
                )

                Spacer(Modifier.height(14.dp))

                // Group 1: SỐ TỪ
                SheetGroupLabel("SỐ TỪ")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FreePracticeCountOption.entries.forEach { option ->
                        ChunkyFilterChip(
                            label = option.label,
                            selected = filter.countOption == option,
                            onClick = { onCountChange(option) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Group 2: CHỌN TỪ
                SheetGroupLabel("CHỌN TỪ")
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FreePracticeWordFilter.entries.forEach { wordFilter ->
                        ChunkyFilterChip(
                            label = wordFilter.label,
                            selected = filter.wordFilter == wordFilter,
                            onClick = { onWordFilterChange(wordFilter) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Group 3: KIỂU LUYỆN
                SheetGroupLabel("KIỂU LUYỆN")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FreePracticeMode.entries.forEach { mode ->
                        ChunkyFilterChip(
                            label = mode.label,
                            selected = filter.mode == mode,
                            onClick = { onModeChange(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Live info or empty state message
                val matchCount = poolResult.words.size
                if (matchCount > 0) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = PrimaryDark
                                )
                            ) {
                                append("Có $matchCount từ phù hợp")
                            }
                            if (poolResult.excludedDueCount > 0) {
                                withStyle(
                                    SpanStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = NewWordChipText
                                    )
                                ) {
                                    append(" · Bỏ ${poolResult.excludedDueCount} từ đang đến hạn")
                                }
                            }
                        }
                    )
                } else {
                    when (poolResult.emptyReason) {
                        FreePracticeEmptyReason.ALL_DUE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Tất cả từ của bạn đang đến hạn. Hãy ôn chính thức trước nhé!",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = NewWordChipText
                                )
                                TextButton(
                                    onClick = {
                                        dismissWithAnimation {
                                            onDismiss()
                                            onStartOfficialReview()
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.Start)
                                ) {
                                    Text(
                                        text = "Ôn tập ngay",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Primary
                                    )
                                }
                            }
                        }
                        FreePracticeEmptyReason.NO_MATCH,
                        FreePracticeEmptyReason.NO_WORDS,
                        FreePracticeEmptyReason.NONE -> {
                            Text(
                                text = "Không có từ nào khớp. Thử chọn mục khác nhé.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MeaningLabel
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                LessonPrimary3DButton(
                    text = "Bắt đầu",
                    onClick = onStart,
                    enabled = matchCount > 0
                )
            }
        }
    }
}

@Composable
private fun SheetGroupLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.08.em,
        color = MeaningLabel
    )
}

@Composable
private fun ChunkyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier.padding(bottom = 3.dp)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = 3.dp)
                    .background(PrimaryDark, shape)
            )
        }
        Box(
            modifier = Modifier
                .then(if (modifier != Modifier) Modifier.fillMaxWidth() else Modifier)
                .height(34.dp)
                .clip(shape)
                .background(if (selected) Primary else Surface2, shape)
                .then(
                    if (selected) Modifier
                    else Modifier.border(2.dp, LessonBorder, shape)
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (selected) Color.White else ToolbarTextColor,
                maxLines = 1
            )
        }
    }
}
