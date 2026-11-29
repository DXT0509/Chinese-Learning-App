package com.example.chineselearningapp.feature.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.CorrectGlowColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.LocalMascot
import com.example.chineselearningapp.core.designsystem.MascotView
import com.example.chineselearningapp.core.designsystem.NewWordChipBg
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.ScreenGradientMid
import com.example.chineselearningapp.core.designsystem.ScreenGradientTop
import com.example.chineselearningapp.core.designsystem.SubtleMutedText
import com.example.chineselearningapp.core.designsystem.SuccessStrokeColor
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.mascotMetadata
import com.example.chineselearningapp.core.feedback.rememberHapticsManager
import com.example.chineselearningapp.domain.model.MascotCharacter
import com.example.chineselearningapp.domain.model.MascotExpression
import com.example.chineselearningapp.feature.home.HomeTactileButton
import com.example.chineselearningapp.feature.home.HomeTactileCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AvatarPickerScreen(
    onBack: () -> Unit,
    onConfirmCharacter: suspend (MascotCharacter) -> Unit,
) {
    val currentCharacter = LocalMascot.current
    var selectedCharacter by remember(currentCharacter) { mutableStateOf(currentCharacter) }
    var previewExpression by remember { mutableStateOf(MascotExpression.IDLE) }
    var reactionTrigger by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var showToast by remember { mutableStateOf(false) }

    val jumpOffsetY = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    val hapticsManager = rememberHapticsManager()
    val scope = rememberCoroutineScope()

    LaunchedEffect(reactionTrigger) {
        if (reactionTrigger == 0) return@LaunchedEffect
        previewExpression = MascotExpression.HAPPY
        // Jump twice: 0 -> -10dp -> 0, 600ms each jump
        repeat(2) {
            jumpOffsetY.animateTo(
                targetValue = -10f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
            )
            jumpOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
            )
        }
        delay(200) // total 1.4s from tap (600*2 + 200)
        previewExpression = MascotExpression.IDLE
    }

    val selectedMeta = mascotMetadata(selectedCharacter)
    val isCurrentSelected = selectedCharacter == currentCharacter

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ScreenGradientTop, ScreenGradientMid, Surface2)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top row: chunky Back button 38dp + title "Chọn nhân vật" 18sp weight 500
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ChunkyBackButton(onClick = onBack)
                Text(
                    text = "Chọn nhân vật",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                )
            }

            // 2. Preview card (margin 14dp 16dp)
            HomeTactileCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                cornerRadius = 20.dp,
                shadowHeight = 4.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .height(122.dp)
                            .graphicsLayer { translationY = jumpOffsetY.value.dp.toPx() },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        MascotView(
                            character = selectedCharacter,
                            expression = previewExpression,
                            size = 110.dp,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .border(1.5.dp, LessonBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Crossfade(
                            targetState = selectedMeta.pickerSpeech,
                            animationSpec = tween(200),
                            label = "PickerSpeech",
                        ) { speech ->
                            Text(
                                text = speech,
                                fontSize = 12.sp,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // 3. 2x2 AvatarCard grid (gap 12dp, padding horizontal 16dp)
            val rows = MascotCharacter.entries.chunked(2)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { character ->
                            AvatarCard(
                                character = character,
                                isSelected = character == selectedCharacter,
                                isCurrentActive = character == currentCharacter,
                                onClick = {
                                    selectedCharacter = character
                                    reactionTrigger++
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 4. PrimaryButton 3D + helper caption
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val buttonEnabled = !isCurrentSelected && !saving
                HomeTactileButton(
                    onClick = {
                        if (!buttonEnabled) return@HomeTactileButton
                        saving = true
                        scope.launch {
                            onConfirmCharacter(selectedCharacter)
                            hapticsManager.perform(haptic, HapticFeedbackType.TextHandleMove)
                            showToast = true
                            delay(900)
                            onBack()
                        }
                    },
                    enabled = buttonEnabled,
                    backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF22945B), Primary)),
                    shadowColor = PrimaryDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isCurrentSelected) 0.4f else 1f),
                ) {
                    Text(
                        text = if (isCurrentSelected) {
                            "Đang dùng nhân vật này"
                        } else {
                            "Chọn ${selectedMeta.displayName}"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Nhân vật này sẽ xuất hiện trong bài học và khắp ứng dụng",
                    fontSize = 11.sp,
                    color = SubtleMutedText,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Toast banner at bottom
        AnimatedVisibility(
            visible = showToast,
            enter = fadeIn(tween(160)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(160)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PrimaryDark, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ToastCheckIcon(modifier = Modifier.size(18.dp))
                Text(
                    text = "Đã đổi nhân vật đồng hành!",
                    color = Color.White,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun ChunkyBackButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .padding(bottom = 3.dp)
            .size(38.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 3.dp)
                .background(LessonShadow, shape)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(Color.White, shape)
                .border(1.5.dp, LessonBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.65f, h * 0.20f)
                    lineTo(w * 0.30f, h * 0.50f)
                    lineTo(w * 0.65f, h * 0.80f)
                }
                drawPath(
                    path = path,
                    color = TextPrimary,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

@Composable
private fun AvatarCard(
    character: MascotCharacter,
    isSelected: Boolean,
    isCurrentActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val meta = mascotMetadata(character)
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressY by animateDpAsState(
        targetValue = when {
            isPressed -> 3.dp
            isSelected -> (-2).dp
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "AvatarCardOffset",
    )

    val borderColor = if (isSelected) CorrectGlowColor else LessonBorder
    val bgColor = if (isSelected) PinyinBg else Color.White
    val shadowColor = if (isSelected) PinyinBorder else LessonShadow

    Box(modifier = modifier.padding(bottom = 4.dp)) {
        // Outer glow ring 4dp #34c478 alpha 0.18 when selected
        if (isSelected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = pressY)
                    .border(4.dp, CorrectGlowColor.copy(alpha = 0.18f), RoundedCornerShape(21.dp))
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .background(shadowColor, shape)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = pressY)
                .clip(shape)
                .background(bgColor, shape)
                .border(2.dp, borderColor, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(meta.avatarBackground, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    MascotView(
                        character = character,
                        expression = MascotExpression.IDLE,
                        size = 62.dp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = meta.displayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                )
            }

            if (isCurrentActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(NewWordChipBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "ĐANG DÙNG",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.05.em,
                        color = NewWordChipText,
                    )
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(SuccessStrokeColor, CircleShape)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(12.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.15f, size.height * 0.52f)
                            lineTo(size.width * 0.42f, size.height * 0.78f)
                            lineTo(size.width * 0.85f, size.height * 0.24f)
                        }
                        drawPath(
                            path = path,
                            color = Color.White,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastCheckIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val check = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.52f)
            lineTo(size.width * 0.42f, size.height * 0.76f)
            lineTo(size.width * 0.82f, size.height * 0.26f)
        }
        drawPath(
            path = check,
            color = Color(0xFF4BE08A),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
