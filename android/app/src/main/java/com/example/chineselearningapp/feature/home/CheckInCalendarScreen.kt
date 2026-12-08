package com.example.chineselearningapp.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.CheckInMissedBg
import com.example.chineselearningapp.core.designsystem.CheckInMissedBorder
import com.example.chineselearningapp.core.designsystem.CheckInTodayBg
import com.example.chineselearningapp.core.designsystem.DividerSubtle
import com.example.chineselearningapp.core.designsystem.ErrorColor
import com.example.chineselearningapp.core.designsystem.GoldButtonText
import com.example.chineselearningapp.core.designsystem.GoldFace
import com.example.chineselearningapp.core.designsystem.GoldRing
import com.example.chineselearningapp.core.designsystem.GoldSymbol
import com.example.chineselearningapp.core.designsystem.GoldText
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.LevelBadgeText
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.MnemonicShadow
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.PrimaryLight
import com.example.chineselearningapp.core.designsystem.ScreenGradientMid
import com.example.chineselearningapp.core.designsystem.ScreenGradientTop
import com.example.chineselearningapp.core.designsystem.SuccessBannerBg
import com.example.chineselearningapp.core.designsystem.SuccessStrokeColor
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.feedback.rememberHapticsManager
import com.example.chineselearningapp.core.time.SystemLocalDateProvider
import com.example.chineselearningapp.domain.model.CalendarDay
import com.example.chineselearningapp.domain.model.CalendarDayState
import com.example.chineselearningapp.domain.model.CheckInResult
import com.example.chineselearningapp.domain.model.YearMonth
import com.example.chineselearningapp.domain.model.yearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInCalendarScreen(
    homeViewModel: HomeViewModel,
    homeState: HomeUiState,
    checkInEvents: SharedFlow<CheckInResult.CheckedIn>?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val appPreferences = remember(context) { AppPreferences(context) }
    val soundEffectsEnabled by appPreferences.soundEffectsEnabled.collectAsState(initial = true)
    val hapticsManager = rememberHapticsManager()
    val coinPlayer = remember(context, hapticsManager) {
        CoinFeedbackPlayer(context, hapticsManager) { soundEffectsEnabled }
    }
    DisposableEffect(coinPlayer) { onDispose { coinPlayer.release() } }

    val deviceToday = remember { SystemLocalDateProvider().today() }
    val currentMonth = remember(deviceToday) { deviceToday.yearMonth }
    val earliestMonth by homeViewModel.earliestMonth.collectAsStateWithLifecycle(initialValue = currentMonth)

    var selectedMonth by remember(currentMonth) { mutableStateOf(currentMonth) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    val monthDays by remember(selectedMonth) {
        homeViewModel.observeMonth(selectedMonth)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val goldReceived by remember(selectedMonth) {
        homeViewModel.goldReceivedInMonth(selectedMonth)
    }.collectAsStateWithLifecycle(initialValue = 0)

    LaunchedEffect(selectedMonth) {
        homeViewModel.refreshMonth(selectedMonth)
    }

    LaunchedEffect(checkInEvents) {
        val events = checkInEvents ?: emptyFlow()
        events.collect { result ->
            coinPlayer.playCheckIn(homeState.audioVolume)
            toastMessage = "+${result.goldAwarded} vàng! Điểm danh thành công"
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000)
            toastMessage = null
        }
    }

    // Clamp selectedMonth if earliestMonth arrives later
    LaunchedEffect(earliestMonth) {
        if (selectedMonth < earliestMonth) {
            selectedMonth = earliestMonth
        }
    }

    val eligibleDays = remember(monthDays) {
        monthDays.count {
            it.state == CalendarDayState.CHECKED ||
                it.state == CalendarDayState.MISSED ||
                it.state == CalendarDayState.TODAY_DONE ||
                it.state == CalendarDayState.TODAY_AVAILABLE
        }
    }
    val okDays = remember(monthDays) {
        monthDays.count {
            it.state == CalendarDayState.CHECKED || it.state == CalendarDayState.TODAY_DONE
        }
    }
    val percent = if (eligibleDays > 0) (okDays * 100) / eligibleDays else 0
    val targetFraction = if (eligibleDays > 0) (okDays.toFloat() / eligibleDays.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 500),
        label = "MonthCheckInProgress",
    )

    val canGoPrev = selectedMonth > earliestMonth
    val canGoNext = selectedMonth < currentMonth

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // 1. Top row: chunky Back button 38dp + title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CalendarChunkyButton(
                    onClick = onBack,
                    enabled = true,
                    size = 38.dp,
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.65f, size.height * 0.20f)
                            lineTo(size.width * 0.30f, size.height * 0.50f)
                            lineTo(size.width * 0.65f, size.height * 0.80f)
                        }
                        drawPath(
                            path = path,
                            color = TextPrimary,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }
                Text(
                    text = "Chi tiết điểm danh",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                )
            }

            // 2. SummaryCard (margin top 12dp)
            Spacer(modifier = Modifier.height(12.dp))
            HomeTactileCard(
                cornerRadius = 18.dp,
                shadowHeight = 4.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Đã điểm danh $okDays / $eligibleDays ngày",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "$percent%",
                            fontSize = 12.sp,
                            color = MeaningLabel,
                        )
                    }

                    // Progress bar 12dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LessonBorder),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Brush.horizontalGradient(listOf(GoldFace, GoldRing))),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CoinIcon(size = 18.dp)
                        Text(
                            text = "Vàng nhận trong tháng: ${formatVietnameseNumber(goldReceived)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = GoldText,
                        )
                    }
                }
            }

            // 3. Month selector (margin top 14dp)
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CalendarChunkyButton(
                    onClick = { if (canGoPrev) selectedMonth = selectedMonth.minusMonths(1) },
                    enabled = canGoPrev,
                    size = 38.dp,
                ) {
                    Text(
                        text = "<",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 3.dp)
                        .clickable { showMonthPicker = true },
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(y = 3.dp)
                            .background(LessonShadow, RoundedCornerShape(14.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .border(1.5.dp, LessonBorder, RoundedCornerShape(14.dp))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Tháng ${selectedMonth.month}, ${selectedMonth.year}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                        )
                    }
                }

                CalendarChunkyButton(
                    onClick = { if (canGoNext) selectedMonth = selectedMonth.plusMonths(1) },
                    enabled = canGoNext,
                    size = 38.dp,
                ) {
                    Text(
                        text = ">",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                    )
                }
            }

            // 4. Weekday header: T2 T3 T4 T5 T6 T7 CN
            Spacer(modifier = Modifier.height(14.dp))
            val weekdays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                weekdays.forEach { label ->
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MeaningLabel,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 5. 7-column calendar grid with horizontal swipe
            Spacer(modifier = Modifier.height(8.dp))
            var dragSum by remember { mutableFloatStateOf(0f) }
            val leadingEmptyCount = remember(selectedMonth) {
                selectedMonth.atDay(1).dayOfWeek - 1 // 1=Mon -> 0 leading
            }
            val totalSlots = leadingEmptyCount + monthDays.size
            val rowCount = (totalSlots + 6) / 7

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(selectedMonth, earliestMonth, currentMonth) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragSum = 0f },
                            onDragEnd = {
                                if (dragSum > 60f && selectedMonth > earliestMonth) {
                                    selectedMonth = selectedMonth.minusMonths(1)
                                } else if (dragSum < -60f && selectedMonth < currentMonth) {
                                    selectedMonth = selectedMonth.plusMonths(1)
                                }
                                dragSum = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                dragSum += dragAmount
                            },
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (rowIdx in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (colIdx in 0 until 7) {
                            val slotIdx = rowIdx * 7 + colIdx
                            val dayIdx = slotIdx - leadingEmptyCount
                            val day = monthDays.getOrNull(dayIdx)
                            if (day == null) {
                                Box(modifier = Modifier.weight(1f).height(44.dp))
                            } else {
                                CalendarDayCell(
                                    day = day,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 6. Legend (margin top 12dp)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(
                    bg = SuccessBannerBg,
                    border = PinyinBorder,
                    label = "Đã điểm danh",
                )
                Text("  ·  ", fontSize = 11.sp, color = MeaningLabel)
                LegendItem(
                    bg = CheckInMissedBg,
                    border = CheckInMissedBorder,
                    label = "Bỏ lỡ",
                )
                Text("  ·  ", fontSize = 11.sp, color = MeaningLabel)
                LegendItem(
                    bg = CheckInTodayBg,
                    border = GoldRing,
                    label = "Hôm nay",
                )
            }

            // 7. Gold check-in button (only when viewing current month & today not checked in)
            if (selectedMonth == currentMonth && !homeState.isCheckedInToday) {
                Spacer(modifier = Modifier.height(18.dp))
                HomeTactileButton(
                    onClick = { homeViewModel.checkInToday() },
                    enabled = !homeState.checkingIn,
                    backgroundBrush = Brush.verticalGradient(listOf(GoldFace, GoldRing)),
                    shadowColor = GoldSymbol,
                    cornerRadius = 16.dp,
                    shadowHeight = 5.dp,
                    pressSink = 4.dp,
                    minHeight = 48.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                ) {
                    Text(
                        text = "Điểm danh nhận 200 vàng",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = GoldButtonText,
                    )
                }
                if (!homeState.checkInError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = homeState.checkInError,
                        fontSize = 11.sp,
                        color = ErrorColor,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // Toast overlay
        AnimatedVisibility(
            visible = toastMessage != null,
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
                CoinIcon(size = 18.dp)
                Text(
                    text = toastMessage.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                )
            }
        }
    }

    if (showMonthPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMonthPicker = false },
            sheetState = sheetState,
            containerColor = Color.White,
        ) {
            MonthPickerSheetContent(
                selectedMonth = selectedMonth,
                earliestMonth = earliestMonth,
                latestMonth = currentMonth,
                onSelectMonth = { picked ->
                    selectedMonth = picked
                    showMonthPicker = false
                },
            )
        }
    }
}

@Composable
private fun CalendarChunkyButton(
    onClick: () -> Unit,
    enabled: Boolean,
    size: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .padding(bottom = 3.dp)
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, onClick = onClick),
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
            content()
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: CalendarDay,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val state = day.state

    if (state == CalendarDayState.BEFORE_ACCOUNT) {
        Box(modifier = modifier.height(44.dp))
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "CalendarTodayBounce")
    val bounceY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CalendarTodayBounceY",
    )

    val popScale = remember { Animatable(1f) }
    var wasAvailable by remember { mutableStateOf(state == CalendarDayState.TODAY_AVAILABLE) }
    LaunchedEffect(state) {
        if (wasAvailable && state == CalendarDayState.TODAY_DONE) {
            popScale.snapTo(0.84f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
            )
        }
        wasAvailable = state == CalendarDayState.TODAY_AVAILABLE
    }

    val isTodayAvailable = state == CalendarDayState.TODAY_AVAILABLE
    val isChecked = state == CalendarDayState.CHECKED || state == CalendarDayState.TODAY_DONE
    val isMissed = state == CalendarDayState.MISSED

    Box(
        modifier = modifier
            .height(47.dp)
            .graphicsLayer {
                translationY = if (isTodayAvailable) bounceY.dp.toPx() else 0f
                scaleX = popScale.value
                scaleY = popScale.value
            },
    ) {
        if (isTodayAvailable) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .offset(y = 3.dp)
                    .background(MnemonicShadow, shape)
            )
        }

        val bgColor = when {
            isChecked -> SuccessBannerBg
            isMissed -> CheckInMissedBg
            isTodayAvailable -> CheckInTodayBg
            else -> Color.White
        }
        val borderColor = when {
            isChecked -> PinyinBorder
            isTodayAvailable -> GoldRing
            else -> DividerSubtle
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(shape)
                .background(bgColor, shape)
                .then(
                    if (isMissed) {
                        Modifier
                    } else {
                        Modifier.border(2.dp, borderColor, shape)
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isMissed) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokePx = 2.dp.toPx()
                    val radiusPx = 12.dp.toPx()
                    drawRoundRect(
                        color = CheckInMissedBorder,
                        style = Stroke(
                            width = strokePx,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                }
            }

            when {
                isChecked -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Canvas(modifier = Modifier.size(16.dp)) {
                            val path = Path().apply {
                                moveTo(size.width * 0.18f, size.height * 0.52f)
                                lineTo(size.width * 0.42f, size.height * 0.76f)
                                lineTo(size.width * 0.82f, size.height * 0.24f)
                            }
                            drawPath(
                                path = path,
                                color = SuccessStrokeColor,
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            fontSize = 9.sp,
                            color = LevelBadgeText,
                            lineHeight = 10.sp,
                        )
                    }
                }
                isMissed -> {
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        fontSize = 13.sp,
                        color = Color(0xFFA09E95),
                    )
                }
                isTodayAvailable -> {
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NewWordChipText,
                    )
                }
                else -> {
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        fontSize = 13.sp,
                        color = Color(0xFFB9C9BF),
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    bg: Color,
    border: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(bg, RoundedCornerShape(4.dp))
                .border(1.5.dp, border, RoundedCornerShape(4.dp)),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MeaningLabel,
        )
    }
}

@Composable
private fun MonthPickerSheetContent(
    selectedMonth: YearMonth,
    earliestMonth: YearMonth,
    latestMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit,
) {
    var pickerYear by remember(selectedMonth) { mutableIntStateOf(selectedMonth.year) }
    val canPrevYear = pickerYear > earliestMonth.year
    val canNextYear = pickerYear < latestMonth.year

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CalendarChunkyButton(
                onClick = { if (canPrevYear) pickerYear-- },
                enabled = canPrevYear,
                size = 36.dp,
            ) {
                Text("<", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            }
            Text(
                text = "Năm $pickerYear",
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
            )
            CalendarChunkyButton(
                onClick = { if (canNextYear) pickerYear++ },
                enabled = canNextYear,
                size = 36.dp,
            ) {
                Text(">", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3x4 grid of 12 months
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (col in 0 until 3) {
                        val monthNum = row * 3 + col + 1
                        val ym = YearMonth(pickerYear, monthNum)
                        val inRange = ym >= earliestMonth && ym <= latestMonth
                        val isViewing = ym == selectedMonth
                        val shape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (inRange) 1f else 0.35f)
                                .clip(shape)
                                .background(if (isViewing) PrimaryLight else Color.White, shape)
                                .border(
                                    width = if (isViewing) 2.dp else 1.5.dp,
                                    color = if (isViewing) Primary else LessonBorder,
                                    shape = shape,
                                )
                                .clickable(enabled = inRange) { onSelectMonth(ym) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Tháng $monthNum",
                                fontSize = 13.sp,
                                fontWeight = if (isViewing) FontWeight.Medium else FontWeight.Normal,
                                color = if (isViewing) Primary else TextPrimary,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
