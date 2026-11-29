package com.example.chineselearningapp.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.StreakActiveText
import com.example.chineselearningapp.core.designsystem.StreakInactiveText
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.domain.model.StreakIncrementEvent
import com.example.chineselearningapp.feature.roadmap.ConfettiOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StreakIncrementOverlay(
    event: StreakIncrementEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(220)),
        modifier = modifier.fillMaxSize(),
    ) {
        val currentEvent = event ?: return@AnimatedVisibility
        val haptic = LocalHapticFeedback.current
        val hapticsManager = com.example.chineselearningapp.core.feedback.rememberHapticsManager()
        val density = LocalDensity.current

        var displayedCount by remember(currentEvent) { mutableIntStateOf(currentEvent.oldStreak) }
        var confettiTrigger by remember(currentEvent) { mutableIntStateOf(0) }
        val flameScale = remember(currentEvent) { Animatable(0.4f) }
        val numberScale = remember(currentEvent) { Animatable(1f) }

        val infiniteTransition = rememberInfiniteTransition(label = "OverlayFlameFlicker")
        val flickerScale by infiniteTransition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = EaseInOut),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "OverlayFlameScale",
        )
        val flickerRot by infiniteTransition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = EaseInOut),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "OverlayFlameRot",
        )

        LaunchedEffect(currentEvent) {
            hapticsManager.perform(haptic, HapticFeedbackType.LongPress)
            launch {
                flameScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.45f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            delay(450)
            displayedCount = currentEvent.newStreak
            confettiTrigger++
            hapticsManager.perform(haptic, HapticFeedbackType.LongPress)
            launch {
                numberScale.snapTo(1.28f)
                numberScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.5f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
            delay(2100)
            onDismiss()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .testTag("streak_increment_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .widthIn(max = 320.dp)
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(
                                dampingRatio = 0.65f,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                        exit = scaleOut(targetScale = 0.9f, animationSpec = tween(180)),
                    )
            ) {
                HomeTactileCard(
                    cornerRadius = 24.dp,
                    shadowHeight = 5.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FlameIcon(
                            active = true,
                            size = 64.dp,
                            modifier = Modifier.graphicsLayer {
                                scaleX = flameScale.value * flickerScale
                                scaleY = flameScale.value * flickerScale
                                rotationZ = flickerRot
                            },
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.graphicsLayer {
                                scaleX = numberScale.value
                                scaleY = numberScale.value
                            },
                        ) {
                            AnimatedContent(
                                targetState = displayedCount,
                                transitionSpec = {
                                    (slideInVertically(tween(380)) { height -> height } + fadeIn(tween(260)))
                                        .togetherWith(
                                            slideOutVertically(tween(380)) { height -> -height } + fadeOut(tween(220))
                                        )
                                },
                                label = "StreakNumberTransition",
                            ) { count ->
                                Text(
                                    text = count.toString(),
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (count > 0) StreakActiveText else StreakInactiveText,
                                )
                            }
                            Text(
                                text = "ngày",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                            )
                        }

                        Text(
                            text = if (currentEvent.oldStreak == 0) {
                                "Bắt đầu chuỗi học mới!"
                            } else {
                                "Chuỗi ${currentEvent.newStreak} ngày liên tiếp!"
                            },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Tuyệt vời! Giữ vững phong độ mỗi ngày nhé",
                            fontSize = 13.sp,
                            color = MeaningLabel,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (confettiTrigger > 0) {
                    val center = with(density) { Offset(140.dp.toPx(), 64.dp.toPx()) }
                    ConfettiOverlay(
                        trigger = confettiTrigger,
                        originCenter = center,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }
    }
}
