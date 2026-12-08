package com.example.chineselearningapp.feature.home

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.example.chineselearningapp.core.designsystem.CheckInMissedBg
import com.example.chineselearningapp.core.designsystem.CheckInMissedBorder
import com.example.chineselearningapp.core.designsystem.CheckInTodayBg
import com.example.chineselearningapp.core.designsystem.ErrorBanner
import com.example.chineselearningapp.core.designsystem.GoldButtonText
import com.example.chineselearningapp.core.designsystem.GoldFace
import com.example.chineselearningapp.core.designsystem.GoldRing
import com.example.chineselearningapp.core.designsystem.GoldSymbol
import com.example.chineselearningapp.core.designsystem.GoldText
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.MnemonicShadow
import com.example.chineselearningapp.core.designsystem.NewWordChipBg
import com.example.chineselearningapp.core.designsystem.NewWordChipBorder
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.PrimaryShadow
import com.example.chineselearningapp.core.designsystem.ProgressGradientEnd
import com.example.chineselearningapp.core.designsystem.ProgressGradientStart
import com.example.chineselearningapp.core.designsystem.ScreenGradientMid
import com.example.chineselearningapp.core.designsystem.ScreenGradientTop
import com.example.chineselearningapp.core.designsystem.StreakActiveText
import com.example.chineselearningapp.core.designsystem.StreakInactiveText
import com.example.chineselearningapp.core.designsystem.SuccessBannerBg
import com.example.chineselearningapp.core.designsystem.SuccessStrokeColor
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.MascotView
import com.example.chineselearningapp.domain.model.MascotExpression
import com.example.chineselearningapp.domain.model.CheckInConfig
import com.example.chineselearningapp.domain.model.CheckInDay
import com.example.chineselearningapp.domain.model.CheckInDayState
import com.example.chineselearningapp.domain.model.CheckInResult
import com.example.chineselearningapp.domain.model.LevelState
import com.example.chineselearningapp.domain.model.RoadmapNode
import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.repository.ReviewDashboard
import com.example.chineselearningapp.feature.auth.SessionState
import com.example.chineselearningapp.feature.roadmap.ConfettiOverlay
import com.example.chineselearningapp.feature.roadmap.RoadmapState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    state: SessionState,
    openLessons: () -> Unit,
    openRoadmap: () -> Unit,
    openVocabulary: () -> Unit,
    openReview: () -> Unit,
    openProfile: () -> Unit,
    reload: () -> Unit,
    homeState: HomeUiState = HomeUiState(),
    checkInEvents: SharedFlow<CheckInResult.CheckedIn>? = null,
    onCheckInToday: () -> Unit = {},
    roadmapState: RoadmapState? = null,
    onOpenNextLesson: (RoadmapNode) -> Unit = {},
    reviewDashboard: ReviewDashboard? = null,
    onOpenCheckInCalendar: () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current
    val appPreferences = remember(context) { com.example.chineselearningapp.core.datastore.AppPreferences(context) }
    val soundEffectsEnabled by appPreferences.soundEffectsEnabled.collectAsState(initial = true)
    val hapticsManager = com.example.chineselearningapp.core.feedback.rememberHapticsManager()
    val coinPlayer = remember(context, hapticsManager) {
        CoinFeedbackPlayer(context, hapticsManager) { soundEffectsEnabled }
    }
    DisposableEffect(coinPlayer) { onDispose { coinPlayer.release() } }

    var rootPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    var goldChipCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var checkInButtonCenterInRoot by remember { mutableStateOf(Offset.Zero) }

    var isTigerHappy by remember { mutableStateOf(false) }
    var goldChipBounceTrigger by remember { mutableIntStateOf(0) }
    var coinAnimActive by remember { mutableStateOf(false) }
    var goldAnimOffset by remember { mutableIntStateOf(0) }
    var checkInAnimSequence by remember { mutableIntStateOf(0) }

    val coinProgresses = remember {
        mutableStateListOf<Float>().apply { repeat(8) { add(0f) } }
    }
    val floatingXpAlpha = remember { Animatable(0f) }
    val floatingXpOffsetY = remember { Animatable(0f) }

    LaunchedEffect(checkInEvents) {
        val events = checkInEvents ?: emptyFlow()
        events.collect {
            checkInAnimSequence++
            val seq = checkInAnimSequence
            coinPlayer.playCheckIn(homeState.audioVolume)

            // Hold back displayed gold increase until coins arrive (+25 per coin)
            goldAnimOffset = -CheckInConfig.CHECK_IN_GOLD
            coinAnimActive = true
            isTigerHappy = true

            // Launch floating "+200"
            launch {
                floatingXpAlpha.snapTo(1f)
                floatingXpOffsetY.snapTo(0f)
                launch {
                    floatingXpOffsetY.animateTo(
                        with(density) { (-50).dp.toPx() },
                        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    delay(350)
                    floatingXpAlpha.animateTo(0f, animationSpec = tween(durationMillis = 550))
                }
            }

            // Launch 8 staggered flying coins
            for (i in 0 until 8) {
                launch {
                    coinProgresses[i] = 0f
                    delay(i * 70L)
                    val anim = Animatable(0f)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 750,
                            easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f),
                        ),
                    ) {
                        coinProgresses[i] = value
                    }
                    if (seq == checkInAnimSequence) {
                        goldAnimOffset = (goldAnimOffset + 25).coerceAtMost(0)
                        goldChipBounceTrigger++
                    }
                }
            }

            // End coin overlay & happy tiger after animations
            launch {
                delay(1450)
                if (seq == checkInAnimSequence) {
                    coinAnimActive = false
                    goldAnimOffset = 0
                }
            }
            launch {
                delay(2200)
                if (seq == checkInAnimSequence) {
                    isTigerHappy = false
                }
            }
        }
    }

    val displayedGold = (homeState.goldBalance + goldAnimOffset).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ScreenGradientTop, ScreenGradientMid, Color.White)
                )
            )
            .onGloballyPositioned { rootPositionInRoot = it.positionInRoot() }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                HomeHeader(
                    displayName = state.account?.displayName?.takeIf { it.isNotBlank() },
                    streak = homeState.streakDisplay,
                    goldBalance = displayedGold,
                    isTigerHappy = isTigerHappy,
                    goldChipBounceTrigger = goldChipBounceTrigger,
                    onGoldChipPositioned = { goldChipCenterInRoot = it },
                )
            }

            state.error?.let { errorRes ->
                item(key = "error") {
                    Column {
                        ErrorBanner(errorRes)
                        TextButton(onClick = reload, enabled = !state.loading) {
                            Text("Thử lại")
                        }
                    }
                }
            }

            item(key = "level") {
                LevelCard(levelState = homeState.levelState)
            }

            item(key = "continue") {
                ContinueLearningCard(
                    roadmapState = roadmapState,
                    sessionState = state,
                    onStartLesson = { node ->
                        if (node != null) onOpenNextLesson(node) else openLessons()
                    },
                    onOpenRoadmap = openRoadmap,
                )
            }

            item(key = "review") {
                val dueCount = reviewDashboard?.due ?: 0
                val neverReviewedCount = reviewDashboard?.masteryDistribution
                    ?.firstOrNull { it.level == 0 }?.count ?: 0
                ReviewCard(
                    dueCount = dueCount,
                    neverReviewedCount = neverReviewedCount,
                    onReviewNow = openReview,
                )
            }

            item(key = "checkin") {
                CheckInCard(
                    days = homeState.checkInWeek,
                    isCheckedInToday = homeState.isCheckedInToday,
                    checkingIn = homeState.checkingIn,
                    errorMessage = homeState.checkInError,
                    onCheckIn = onCheckInToday,
                    onButtonPositioned = { checkInButtonCenterInRoot = it },
                    onOpenCalendar = onOpenCheckInCalendar,
                )
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(4.dp))
            }
        }

        // Flying coins + floating "+200" overlay
        if (coinAnimActive || floatingXpAlpha.value > 0.01f) {
            val startLocal = checkInButtonCenterInRoot - rootPositionInRoot
            val endLocal = goldChipCenterInRoot - rootPositionInRoot
            if (startLocal != Offset.Zero && endLocal != Offset.Zero) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (coinAnimActive) {
                        val arcLift = 96.dp.toPx()
                        val coinRadius = 9.dp.toPx()
                        for (i in 0 until 8) {
                            val t = coinProgresses[i]
                            if (t > 0f && t < 1f) {
                                val spreadX = ((i - 3.5f) * 18.dp.toPx())
                                val ctrl = Offset(
                                    x = (startLocal.x + endLocal.x) * 0.5f + spreadX,
                                    y = minOf(startLocal.y, endLocal.y) - arcLift - (i % 3) * 16.dp.toPx(),
                                )
                                val omt = 1f - t
                                val pos = Offset(
                                    x = omt * omt * startLocal.x + 2f * omt * t * ctrl.x + t * t * endLocal.x,
                                    y = omt * omt * startLocal.y + 2f * omt * t * ctrl.y + t * t * endLocal.y,
                                )
                                drawCircle(color = GoldRing, radius = coinRadius, center = pos)
                                drawCircle(color = GoldFace, radius = coinRadius * 0.76f, center = pos)
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.7f),
                                    radius = coinRadius * 0.25f,
                                    center = Offset(pos.x - coinRadius * 0.28f, pos.y - coinRadius * 0.28f),
                                )
                            }
                        }
                    }
                }

                if (floatingXpAlpha.value > 0.01f) {
                    Text(
                        text = "+200",
                        color = GoldSymbol,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (startLocal.x - 24.dp.toPx()).roundToInt(),
                                    y = (startLocal.y - 16.dp.toPx() + floatingXpOffsetY.value).roundToInt(),
                                )
                            }
                            .graphicsLayer { alpha = floatingXpAlpha.value },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    displayName: String?,
    streak: StreakDisplay,
    goldBalance: Int,
    isTigerHappy: Boolean,
    goldChipBounceTrigger: Int,
    onGoldChipPositioned: (Offset) -> Unit,
) {
    var showStreakPopup by remember { mutableStateOf(false) }
    LaunchedEffect(showStreakPopup) {
        if (showStreakPopup) {
            delay(2400)
            showStreakPopup = false
        }
    }

    val goldScale = remember { Animatable(1f) }
    LaunchedEffect(goldChipBounceTrigger) {
        if (goldChipBounceTrigger > 0) {
            goldScale.snapTo(1.18f)
            goldScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Avatar hổ 44dp
        Box(
            modifier = Modifier
                .padding(bottom = 3.dp)
                .size(44.dp),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = 3.dp)
                    .background(LessonShadow, CircleShape)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(Surface2, CircleShape)
                    .border(2.dp, LessonBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                MascotView(
                    expression = if (isTigerHappy) MascotExpression.HAPPY else MascotExpression.IDLE,
                    animateIdle = false,
                    size = 38.dp,
                )
            }
        }

        // Lời chào
        Column(modifier = Modifier.weight(1f)) {
            val greeting = if (displayName != null) "Chào $displayName!" else "Chào bạn!"
            val subtitle = when {
                streak.isActiveToday -> "Hôm nay học gì nào?"
                streak.count > 0 -> "Học 1 bài hoặc ôn 1 từ để giữ chuỗi nhé!"
                else -> "Hôm nay học gì nào?"
            }
            Text(
                text = greeting,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MeaningLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // StreakChip + Popup
        Box {
            StreakChip(
                streak = streak,
                onClick = { showStreakPopup = !showStreakPopup },
            )
            if (showStreakPopup) {
                Popup(
                    alignment = Alignment.BottomCenter,
                    offset = IntOffset(0, 12),
                    onDismissRequest = { showStreakPopup = false },
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PrimaryDark)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Chuỗi ${streak.count} ngày. Học 1 bài hoặc ôn 1 từ mỗi ngày để giữ chuỗi!",
                            color = Color.White,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        // GoldChip
        GoldChip(
            goldBalance = goldBalance,
            scale = goldScale.value,
            onPositioned = onGoldChipPositioned,
        )
    }
}

@Composable
private fun StreakChip(
    streak: StreakDisplay,
    onClick: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "FlameFlicker")
    val flickerScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "FlameScale",
    )
    val flickerRotation by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "FlameRot",
    )

    val shape = RoundedCornerShape(18.dp)
    Box(modifier = Modifier.padding(bottom = 3.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 3.dp)
                .background(LessonShadow, shape)
        )
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(shape)
                .background(Surface2, shape)
                .border(2.dp, LessonBorder, shape)
                .clickable(onClick = onClick)
                .padding(start = 8.dp, end = 11.dp)
                .testTag("home_streak_chip"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlameIcon(
                active = streak.isActiveToday,
                size = 18.dp,
                modifier = Modifier.graphicsLayer {
                    if (streak.isActiveToday) {
                        scaleX = flickerScale
                        scaleY = flickerScale
                        rotationZ = flickerRotation
                    }
                },
            )
            Text(
                text = streak.count.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (streak.isActiveToday) StreakActiveText else StreakInactiveText,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun GoldChip(
    goldBalance: Int,
    scale: Float,
    onPositioned: (Offset) -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .padding(bottom = 3.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onGloballyPositioned { coords ->
                onPositioned(coords.boundsInRoot().center)
            }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 3.dp)
                .background(LessonShadow, shape)
        )
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(shape)
                .background(Surface2, shape)
                .border(2.dp, LessonBorder, shape)
                .padding(start = 8.dp, end = 11.dp)
                .testTag("home_gold_chip"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            CoinIcon(size = 18.dp)
            Text(
                text = formatVietnameseNumber(goldBalance),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = GoldText,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun LevelCard(levelState: LevelState) {
    val haptic = LocalHapticFeedback.current
    val hapticsManager = com.example.chineselearningapp.core.feedback.rememberHapticsManager()
    val targetFraction = if (levelState.xpNeeded > 0) {
        (levelState.xpIntoLevel.toFloat() / levelState.xpNeeded.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val progressAnim = remember { Animatable(targetFraction) }
    val shieldScale = remember { Animatable(1f) }
    val shieldRotation = remember { Animatable(0f) }
    var previousLevel by remember { mutableIntStateOf(levelState.level) }
    var confettiTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(levelState.level, levelState.xpIntoLevel, levelState.xpNeeded) {
        if (levelState.level > previousLevel) {
            progressAnim.animateTo(1f, tween(durationMillis = 400, easing = FastOutSlowInEasing))
            progressAnim.snapTo(0f)
            confettiTrigger++
            hapticsManager.perform(haptic, HapticFeedbackType.LongPress)
            launch {
                shieldScale.snapTo(0.6f)
                shieldScale.animateTo(
                    1f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            launch {
                shieldRotation.snapTo(-15f)
                shieldRotation.animateTo(
                    0f,
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            progressAnim.animateTo(targetFraction, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        } else {
            progressAnim.animateTo(targetFraction, tween(durationMillis = 800, easing = FastOutSlowInEasing))
        }
        previousLevel = levelState.level
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        HomeTactileCard(
            cornerRadius = 20.dp,
            shadowHeight = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShieldLevelBadge(
                    level = levelState.level,
                    modifier = Modifier.graphicsLayer {
                        scaleX = shieldScale.value
                        scaleY = shieldScale.value
                        rotationZ = shieldRotation.value
                    },
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Cấp ${levelState.level}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${levelState.xpIntoLevel} / ${levelState.xpNeeded} XP",
                            fontSize = 12.sp,
                            color = MeaningLabel,
                        )
                    }

                    // Progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LessonBorder)
                    ) {
                        val fraction = progressAnim.value.coerceIn(0f, 1f)
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(ProgressGradientStart, ProgressGradientEnd)
                                        )
                                    )
                            ) {
                                // White shine on top half
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color.White.copy(alpha = 0.4f))
                                )
                            }
                        }
                    }
                }
            }
        }

        if (confettiTrigger > 0) {
            val density = LocalDensity.current
            val shieldCenter = with(density) { Offset(37.dp.toPx(), 35.dp.toPx()) }
            ConfettiOverlay(
                trigger = confettiTrigger,
                originCenter = shieldCenter,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
private fun ContinueLearningCard(
    roadmapState: RoadmapState?,
    sessionState: SessionState,
    onStartLesson: (RoadmapNode?) -> Unit,
    onOpenRoadmap: () -> Unit,
) {
    val nodes = roadmapState?.nodes.orEmpty()
    val nextNode = nodes.firstOrNull { it.canOpen && it.status !in setOf("COMPLETED", "SKIPPED") }
    val hasCompletedAny = nodes.any { it.status in setOf("COMPLETED", "SKIPPED") } ||
        sessionState.runs.isNotEmpty()
    val allCompleted = nodes.isNotEmpty() && nextNode == null

    val badgeLabel: String
    val headline: String
    val subtitle: String?
    val hanziBoxText: String
    val buttonLabel: String

    when {
        allCompleted -> {
            badgeLabel = "TUYỆT VỜI"
            headline = "Bạn đã học hết lộ trình hiện có!"
            subtitle = roadmapState?.selected?.title
            hanziBoxText = "✓"
            buttonLabel = "Xem lộ trình"
        }
        !hasCompletedAny -> {
            badgeLabel = "BẮT ĐẦU NÀO"
            headline = "Bài học đầu tiên"
            subtitle = nextNode?.section?.takeIf { it.isNotBlank() } ?: roadmapState?.selected?.title
            hanziBoxText = extractFirstHanzi(nextNode?.title) ?: "学"
            buttonLabel = "Bắt đầu học →"
        }
        else -> {
            badgeLabel = "BÀI TIẾP THEO"
            headline = nextNode?.title ?: "Bài học tiếp theo"
            subtitle = nextNode?.section?.takeIf { it.isNotBlank() } ?: roadmapState?.selected?.title
            hanziBoxText = extractFirstHanzi(nextNode?.title) ?: "学"
            buttonLabel = "Bắt đầu học →"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 30.dp)
    ) {
        // Card with shadow
        val shape = RoundedCornerShape(22.dp)
        Box(modifier = Modifier.padding(bottom = 5.dp)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = 5.dp)
                    .background(PrimaryShadow, shape)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Primary, PrimaryDark)), shape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 70x70dp white Hanzi box
                    val boxShape = RoundedCornerShape(20.dp)
                    Box(modifier = Modifier.padding(bottom = 4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .offset(y = 4.dp)
                                .background(PinyinBorder, boxShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(boxShape)
                                .background(Surface2, boxShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = hanziBoxText,
                                fontFamily = FontFamily.Serif,
                                fontSize = 42.sp,
                                color = PrimaryDark,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = badgeLabel,
                            fontSize = 10.sp,
                            letterSpacing = 0.08.em,
                            color = Color.White.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = headline,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                HomeTactileButton(
                    onClick = {
                        if (allCompleted) onOpenRoadmap() else onStartLesson(nextNode)
                    },
                    backgroundBrush = Brush.verticalGradient(listOf(Surface2, Surface2)),
                    shadowColor = PinyinBorder,
                    cornerRadius = 16.dp,
                    shadowHeight = 5.dp,
                    pressSink = 4.dp,
                    minHeight = 46.dp,
                ) {
                    Text(
                        text = buttonLabel,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = PrimaryDark,
                    )
                }
            }
        }

        // Perched MascotView on top-right edge
        MascotView(
            expression = MascotExpression.IDLE,
            animateIdle = true,
            size = 56.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-12).dp, y = (-34).dp),
        )
    }
}

private fun extractFirstHanzi(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val char = text.firstOrNull { ch -> ch.code in 0x4E00..0x9FFF }
    return char?.toString()
}

@Composable
private fun ReviewCard(
    dueCount: Int,
    neverReviewedCount: Int,
    onReviewNow: () -> Unit,
) {
    val hasDue = dueCount > 0
    HomeTactileCard(
        backgroundColor = if (hasDue) Surface2 else ScreenGradientMid,
        borderColor = LessonBorder,
        shadowColor = LessonShadow,
        cornerRadius = 20.dp,
        shadowHeight = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 48x48dp icon tile
            val iconShape = RoundedCornerShape(14.dp)
            val iconBg = if (hasDue) NewWordChipBg else SuccessBannerBg
            val iconBorder = if (hasDue) NewWordChipBorder else PinyinBorder
            Box(modifier = Modifier.padding(bottom = 3.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .offset(y = 3.dp)
                        .background(iconBorder, iconShape)
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(iconShape)
                        .background(iconBg, iconShape)
                        .border(2.dp, iconBorder, iconShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasDue) {
                        AlarmClockIcon(tint = NewWordChipText, size = 24.dp)
                    } else {
                        CheckMarkIcon(tint = SuccessStrokeColor, size = 22.dp)
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (hasDue) "$dueCount từ đến hạn" else "Đã ôn xong hôm nay",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                )
                if (hasDue && neverReviewedCount > 0) {
                    Text(
                        text = "$neverReviewedCount từ chưa ôn lần nào",
                        fontSize = 12.sp,
                        color = MeaningLabel,
                    )
                } else if (!hasDue) {
                    Text(
                        text = "Quay lại khi có từ đến hạn nhé",
                        fontSize = 12.sp,
                        color = MeaningLabel,
                    )
                }
            }

            if (hasDue) {
                HomeTactileButton(
                    onClick = onReviewNow,
                    modifier = Modifier.width(96.dp),
                    backgroundBrush = Brush.verticalGradient(listOf(GoldRing, GoldRing)),
                    shadowColor = GoldSymbol,
                    cornerRadius = 14.dp,
                    shadowHeight = 4.dp,
                    pressSink = 3.dp,
                    minHeight = 40.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Ôn ngay",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckInCard(
    days: List<CheckInDay>,
    isCheckedInToday: Boolean,
    checkingIn: Boolean,
    errorMessage: String?,
    onCheckIn: () -> Unit,
    onButtonPositioned: (Offset) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val dayLabels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    HomeTactileCard(
        cornerRadius = 20.dp,
        shadowHeight = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Điểm danh",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Mỗi ngày nhận 200 vàng",
                        fontSize = 11.sp,
                        color = MeaningLabel,
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenCalendar)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Text(
                        text = "Chi tiết điểm danh ›",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Primary,
                    )
                }
            }

            // 7 DayTiles (Monday -> Sunday)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (index in 0 until 7) {
                    val dayState = days.getOrNull(index)?.state ?: CheckInDayState.FUTURE
                    CheckInDayTile(
                        label = dayLabels[index],
                        state = dayState,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Check-in button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        onButtonPositioned(coords.boundsInRoot().center)
                    }
            ) {
                if (!isCheckedInToday) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HomeTactileButton(
                            onClick = onCheckIn,
                            enabled = !checkingIn,
                            backgroundBrush = Brush.verticalGradient(listOf(GoldFace, GoldRing)),
                            shadowColor = GoldSymbol,
                            cornerRadius = 16.dp,
                            shadowHeight = 5.dp,
                            pressSink = 4.dp,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                            modifier = Modifier.testTag("home_checkin_button"),
                        ) {
                            Text(
                                text = "Điểm danh nhận 200 vàng",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = GoldButtonText,
                            )
                        }
                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage,
                                fontSize = 11.sp,
                                color = com.example.chineselearningapp.core.designsystem.ErrorColor,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SuccessBannerBg)
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Đã điểm danh hôm nay ✓",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = PrimaryDark,
                            )
                        }
                        Text(
                            text = "Quay lại vào ngày mai nhé!",
                            fontSize = 11.sp,
                            color = MeaningLabel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckInDayTile(
    label: String,
    state: CheckInDayState,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)

    val infiniteTransition = rememberInfiniteTransition(label = "CheckInTodayBounce")
    val bounceOffsetY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "TodayBounce",
    )

    val popScale = remember { Animatable(1f) }
    var wasTodayAvailable by remember { mutableStateOf(state == CheckInDayState.TODAY_AVAILABLE) }
    LaunchedEffect(state) {
        if (wasTodayAvailable && state == CheckInDayState.TODAY_DONE) {
            popScale.snapTo(0.82f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
            )
        }
        wasTodayAvailable = (state == CheckInDayState.TODAY_AVAILABLE)
    }

    val translateYDp = if (state == CheckInDayState.TODAY_AVAILABLE) bounceOffsetY else 0f

    Box(
        modifier = modifier
            .padding(bottom = 3.dp)
            .graphicsLayer {
                translationY = translateYDp.dp.toPx()
                scaleX = popScale.value
                scaleY = popScale.value
            }
    ) {
        if (state == CheckInDayState.TODAY_AVAILABLE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .offset(y = 3.dp)
                    .background(MnemonicShadow, shape)
            )
        }

        val bgColor = when (state) {
            CheckInDayState.CHECKED, CheckInDayState.TODAY_DONE -> SuccessBannerBg
            CheckInDayState.MISSED -> CheckInMissedBg
            CheckInDayState.TODAY_AVAILABLE -> CheckInTodayBg
            CheckInDayState.FUTURE -> Surface2
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(shape)
                .background(bgColor, shape)
                .then(
                    when (state) {
                        CheckInDayState.CHECKED, CheckInDayState.TODAY_DONE ->
                            Modifier.border(2.dp, PinyinBorder, shape)
                        CheckInDayState.TODAY_AVAILABLE ->
                            Modifier.border(2.dp, GoldRing, shape)
                        CheckInDayState.FUTURE ->
                            Modifier.border(2.dp, LessonBorder, shape)
                        CheckInDayState.MISSED -> Modifier
                    }
                )
        ) {
            if (state == CheckInDayState.MISSED) {
                DashedRoundedBorder(
                    color = CheckInMissedBorder,
                    cornerRadius = 14.dp,
                    strokeWidth = 2.dp,
                    modifier = Modifier.matchParentSize(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = when (state) {
                        CheckInDayState.CHECKED, CheckInDayState.TODAY_DONE -> PrimaryDark
                        CheckInDayState.TODAY_AVAILABLE -> GoldButtonText
                        CheckInDayState.MISSED -> Color(0xFF9C968D)
                        CheckInDayState.FUTURE -> MeaningLabel
                    },
                )

                when (state) {
                    CheckInDayState.CHECKED, CheckInDayState.TODAY_DONE -> {
                        CheckMarkIcon(tint = SuccessStrokeColor, size = 18.dp)
                    }
                    CheckInDayState.MISSED -> {
                        MissedCrossIcon(tint = Color(0xFFA09C94), size = 14.dp)
                    }
                    CheckInDayState.TODAY_AVAILABLE -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CoinIcon(size = 15.dp)
                            Text(
                                text = "+200",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = GoldSymbol,
                                lineHeight = 10.sp,
                            )
                        }
                    }
                    CheckInDayState.FUTURE -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CoinIcon(size = 15.dp, alpha = 0.45f)
                            Text(
                                text = "+200",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = GoldSymbol.copy(alpha = 0.45f),
                                lineHeight = 10.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal class CoinFeedbackPlayer(
    context: Context,
    private val hapticsManager: com.example.chineselearningapp.core.feedback.HapticsManager,
    private val soundEffectsEnabledSupplier: () -> Boolean,
) {
    private var toneGen: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 100)
    } catch (_: Exception) {
        null
    }

    fun playCheckIn(volume: Float) {
        hapticsManager.vibrateWaveform(longArrayOf(0, 22, 45, 22), intArrayOf(0, 140, 0, 180))
        if (soundEffectsEnabledSupplier() && volume > 0.05f) {
            try {
                toneGen?.startTone(ToneGenerator.TONE_PROP_PROMPT, (140 * volume).toInt().coerceAtLeast(40))
            } catch (_: Exception) {
            }
        }
    }

    fun release() {
        toneGen?.release()
        toneGen = null
    }
}
