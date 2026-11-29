package com.example.chineselearningapp.feature.profile

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.chineselearningapp.BuildConfig
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.CheckInMissedBg
import com.example.chineselearningapp.core.designsystem.DangerBannerBg
import com.example.chineselearningapp.core.designsystem.DangerBorder
import com.example.chineselearningapp.core.designsystem.DangerButtonBg
import com.example.chineselearningapp.core.designsystem.DangerColor
import com.example.chineselearningapp.core.designsystem.DividerSubtle
import com.example.chineselearningapp.core.designsystem.ErrorBanner
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.LevelBadgeText
import com.example.chineselearningapp.core.designsystem.LocalMascot
import com.example.chineselearningapp.core.designsystem.MascotView
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.NewWordChipBg
import com.example.chineselearningapp.core.designsystem.NewWordChipBorder
import com.example.chineselearningapp.core.designsystem.NewWordChipText
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.ScreenGradientMid
import com.example.chineselearningapp.core.designsystem.ScreenGradientTop
import com.example.chineselearningapp.core.designsystem.StreakBg
import com.example.chineselearningapp.core.designsystem.StreakBorder
import com.example.chineselearningapp.core.designsystem.StructureChipBg
import com.example.chineselearningapp.core.designsystem.StructureChipBorder
import com.example.chineselearningapp.core.designsystem.StructureChipText
import com.example.chineselearningapp.core.designsystem.SubtleMutedText
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextMuted
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.ToolbarTextColor
import com.example.chineselearningapp.core.designsystem.mascotMetadata
import com.example.chineselearningapp.domain.model.MascotExpression
import com.example.chineselearningapp.feature.auth.SessionState
import com.example.chineselearningapp.feature.home.FlameIcon
import com.example.chineselearningapp.feature.home.HomeTactileCard
import com.example.chineselearningapp.feature.home.HomeUiState
import com.example.chineselearningapp.feature.home.ShieldLevelBadge
import com.example.chineselearningapp.feature.home.formatVietnameseNumber
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private enum class LogoutDialogState {
    None,
    Confirm,
    UnsyncedWarning,
}

@Composable
fun ProfileScreen(
    state: SessionState,
    logout: () -> Unit,
    openConnectivity: () -> Unit = {},
    homeState: HomeUiState = HomeUiState(),
    learnedWordsCount: Int = 0,
    openAvatarPicker: () -> Unit = {},
    syncBeforeLogout: suspend () -> Boolean = { true },
    forceLogout: () -> Unit = logout,
    clearLocalUserData: suspend () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val appPreferences = remember(context) { AppPreferences(context) }
    val scope = rememberCoroutineScope()

    val audioVolume by appPreferences.audioVolume.collectAsState(initial = 1.0f)
    val soundEffectsEnabled by appPreferences.soundEffectsEnabled.collectAsState(initial = true)
    val hapticsEnabled by appPreferences.hapticsEnabled.collectAsState(initial = true)
    val currentMascot = LocalMascot.current

    var sliderVolume by remember(audioVolume) { mutableFloatStateOf(audioVolume) }
    var dialogState by rememberSaveable { mutableStateOf(LogoutDialogState.None) }
    var syncingForLogout by remember { mutableStateOf(false) }

    val account = state.account
    val displayName = remember(account?.displayName, account?.email) {
        account?.displayName?.takeIf { it.isNotBlank() }
            ?: account?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Bạn học"
    }
    val joinedDateText = remember(account?.createdAt) {
        formatJoinedDate(account?.createdAt)
    }
    val mascotMeta = remember(currentMascot) { mascotMetadata(currentMascot) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ScreenGradientTop, ScreenGradientMid, Surface2)
                )
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        ) {
            // 1. Tiêu đề: "Hồ sơ" 26sp weight 500
            item(key = "header") {
                Text(
                    text = "Hồ sơ",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                )
            }

            // 2. Thẻ danh tính
            item(key = "identity_card") {
                Spacer(modifier = Modifier.height(12.dp))
                HomeTactileCard(
                    cornerRadius = 20.dp,
                    shadowHeight = 4.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Avatar 88dp + pencil 30dp
                        Box(
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .size(88.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = openAvatarPicker,
                                ),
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
                                    .border(2.dp, LessonBorder, CircleShape)
                                    .padding(2.dp)
                                    .border(3.dp, Color.White, CircleShape)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(mascotMeta.avatarBackground, CircleShape),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                MascotView(
                                    character = currentMascot,
                                    expression = MascotExpression.IDLE,
                                    size = 66.dp,
                                )
                            }

                            // Pencil button 30dp
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(bottom = 2.dp)
                                    .size(30.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = openAvatarPicker,
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .offset(y = 2.dp)
                                        .background(PrimaryDark, CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clip(CircleShape)
                                        .background(Primary, CircleShape)
                                        .border(2.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PencilIcon(modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        // Info column
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            account?.email?.takeIf { it.isNotBlank() }?.let { email ->
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = email,
                                    fontSize = 12.sp,
                                    color = MeaningLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ShieldLevelBadge(
                                    level = homeState.levelState.level,
                                    width = 22.dp,
                                    height = 24.dp,
                                    fontSizeSp = 10f,
                                )
                                Text(
                                    text = "Cấp ${homeState.levelState.level} · ${formatVietnameseNumber(homeState.levelState.totalXp)} XP",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LevelBadgeText,
                                )
                            }
                            if (joinedDateText != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tham gia từ $joinedDateText",
                                    fontSize = 11.sp,
                                    color = SubtleMutedText,
                                )
                            }
                        }
                    }
                }
            }

            // 3. THÀNH QUẢ CỦA BẠN
            item(key = "achievements_header") {
                SectionLabel("THÀNH QUẢ CỦA BẠN")
            }

            item(key = "achievements_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AchievementCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            iconBg = PinyinBg,
                            iconBorder = PinyinBorder,
                            value = formatVietnameseNumber(learnedWordsCount),
                            label = "Từ đã học",
                            icon = { WordCardIcon(modifier = Modifier.size(20.dp)) },
                        )
                        val currentStreak = homeState.streakDisplay.count
                        val longestStreak = maxOf(homeState.streakState.longestStreak, currentStreak)
                        AchievementCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            iconBg = StreakBg,
                            iconBorder = StreakBorder,
                            value = "${formatVietnameseNumber(currentStreak)} ngày",
                            label = "Chuỗi hiện tại",
                            subLabel = "Dài nhất: ${formatVietnameseNumber(longestStreak)} ngày",
                            icon = { FlameIcon(active = currentStreak > 0, size = 22.dp) },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AchievementCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            iconBg = StructureChipBg,
                            iconBorder = StructureChipBorder,
                            value = formatVietnameseNumber(homeState.completedLessonsCount),
                            label = "Bài đã học xong",
                            icon = { CheckCircleIcon(modifier = Modifier.size(20.dp)) },
                        )
                        AchievementCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            iconBg = NewWordChipBg,
                            iconBorder = NewWordChipBorder,
                            value = formatVietnameseNumber(homeState.streakDisplay.activeDaysCount),
                            label = "Ngày đã học",
                            icon = { CalendarIcon(modifier = Modifier.size(20.dp)) },
                        )
                    }
                }
            }

            // 4. ÂM THANH & CẢM GIÁC
            item(key = "sound_haptics_header") {
                SectionLabel("ÂM THANH & CẢM GIÁC")
            }

            item(key = "sound_haptics_card") {
                HomeTactileCard(
                    cornerRadius = 18.dp,
                    shadowHeight = 3.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                    ) {
                        // Hàng Âm lượng
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Âm lượng",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                modifier = Modifier.width(96.dp),
                            )
                            Slider(
                                value = sliderVolume,
                                onValueChange = { next ->
                                    sliderVolume = next
                                    scope.launch { appPreferences.setAudioVolume(next) }
                                },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Primary,
                                    activeTrackColor = Primary,
                                    inactiveTrackColor = LessonBorder,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${(sliderVolume * 100).roundToInt()}%",
                                fontSize = 13.sp,
                                color = ToolbarTextColor,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(38.dp),
                            )
                        }

                        HorizontalDivider(thickness = 1.5.dp, color = DividerSubtle)

                        // Hàng Hiệu ứng âm thanh
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hiệu ứng âm thanh",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tiếng đúng, sai, nhận xu...",
                                    fontSize = 11.sp,
                                    color = SubtleMutedText,
                                )
                            }
                            ChunkySwitch(
                                checked = soundEffectsEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { appPreferences.setSoundEffectsEnabled(enabled) }
                                },
                            )
                        }

                        HorizontalDivider(thickness = 1.5.dp, color = DividerSubtle)

                        // Hàng Rung
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Rung",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            ChunkySwitch(
                                checked = hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { appPreferences.setHapticsEnabled(enabled) }
                                },
                            )
                        }
                    }
                }
            }

            // 5. Đăng xuất
            item(key = "logout_section") {
                state.error?.let {
                    Spacer(modifier = Modifier.height(12.dp))
                    ErrorBanner(it)
                }
                Spacer(modifier = Modifier.height(18.dp))
                LogoutTactileButton(
                    enabled = !state.loading && !syncingForLogout,
                    loading = state.loading || syncingForLogout,
                    onClick = { dialogState = LogoutDialogState.Confirm },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_logout"),
                )
                if (BuildConfig.DEBUG) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Kết nối máy chủ (Debug)",
                        fontSize = 12.sp,
                        color = SubtleMutedText,
                        modifier = Modifier
                            .clickable(onClick = openConnectivity)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (dialogState != LogoutDialogState.None) {
        val isWarning = dialogState == LogoutDialogState.UnsyncedWarning
        LogoutFlatDialog(
            title = "Đăng xuất?",
            body = if (isWarning) {
                "Có tiến độ chưa được lưu lên tài khoản. Đăng xuất bây giờ có thể làm mất phần này."
            } else {
                "Tiến độ của bạn đã được lưu trên tài khoản. Bạn có thể đăng nhập lại bất cứ lúc nào."
            },
            cancelText = if (isWarning) "Ở lại" else "Hủy",
            confirmText = if (isWarning) "Vẫn đăng xuất" else "Đăng xuất",
            busy = state.loading || syncingForLogout,
            onDismiss = { if (!syncingForLogout) dialogState = LogoutDialogState.None },
            onConfirm = {
                if (isWarning) {
                    dialogState = LogoutDialogState.None
                    scope.launch {
                        clearLocalUserData()
                        forceLogout()
                    }
                } else {
                    syncingForLogout = true
                    scope.launch {
                        val synced = runCatching { syncBeforeLogout() }.getOrDefault(false)
                        syncingForLogout = false
                        if (synced) {
                            dialogState = LogoutDialogState.None
                            clearLocalUserData()
                            logout()
                        } else {
                            dialogState = LogoutDialogState.UnsyncedWarning
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.08.em,
        color = MeaningLabel,
        modifier = Modifier.padding(top = 18.dp, start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun AchievementCard(
    iconBg: Color,
    iconBorder: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    subLabel: String? = null,
    icon: @Composable () -> Unit,
) {
    HomeTactileCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        shadowHeight = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg, RoundedCornerShape(12.dp))
                    .border(2.dp, iconBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = MeaningLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subLabel != null) {
                    Text(
                        text = subLabel,
                        fontSize = 10.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChunkySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ChunkySwitchThumbOffset",
    )
    val trackColor = if (checked) Primary else LessonBorder

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(elevation = 2.dp, shape = CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
private fun LogoutTactileButton(
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (enabled && isPressed) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessHigh),
        label = "LogoutButtonPressOffset",
    )

    Box(modifier = modifier.padding(bottom = 4.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .background(DangerBorder, shape)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = pressOffset)
                .clip(shape)
                .background(DangerBannerBg, shape)
                .border(2.dp, DangerBorder, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .padding(13.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = DangerColor,
                    )
                    Text(
                        text = "Đang xử lý…",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = DangerColor,
                    )
                }
            } else {
                Text(
                    text = "Đăng xuất",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = DangerColor,
                )
            }
        }
    }
}

@Composable
private fun LogoutFlatDialog(
    title: String,
    body: String,
    cancelText: String,
    confirmText: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White, RoundedCornerShape(22.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = body,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = ToolbarTextColor,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CheckInMissedBg, RoundedCornerShape(14.dp))
                            .clickable(enabled = !busy, onClick = onDismiss)
                            .padding(vertical = 12.dp)
                            .testTag("cancel_logout"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cancelText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF3B3A36),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(DangerButtonBg, RoundedCornerShape(14.dp))
                            .clickable(enabled = !busy, onClick = onConfirm)
                            .padding(vertical = 12.dp)
                            .testTag("confirm_logout"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PencilIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.60f)
            lineTo(w * 0.70f, h * 0.12f)
            lineTo(w * 0.88f, h * 0.30f)
            lineTo(w * 0.40f, h * 0.78f)
            close()
        }
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
            color = Color.White,
            start = Offset(w * 0.60f, h * 0.22f),
            end = Offset(w * 0.78f, h * 0.40f),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun WordCardIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Primary,
            topLeft = Offset(w * 0.12f, h * 0.14f),
            size = Size(w * 0.76f, h * 0.72f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawLine(
            color = Primary,
            start = Offset(w * 0.30f, h * 0.40f),
            end = Offset(w * 0.70f, h * 0.40f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Primary,
            start = Offset(w * 0.30f, h * 0.60f),
            end = Offset(w * 0.56f, h * 0.60f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun CheckCircleIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(
            color = StructureChipText,
            radius = minOf(w, h) * 0.40f,
            style = Stroke(width = 2.dp.toPx()),
        )
        val check = Path().apply {
            moveTo(w * 0.32f, h * 0.52f)
            lineTo(w * 0.45f, h * 0.64f)
            lineTo(w * 0.68f, h * 0.38f)
        }
        drawPath(
            path = check,
            color = StructureChipText,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun CalendarIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = NewWordChipText,
            topLeft = Offset(w * 0.12f, h * 0.22f),
            size = Size(w * 0.76f, h * 0.64f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawLine(
            color = NewWordChipText,
            start = Offset(w * 0.12f, h * 0.42f),
            end = Offset(w * 0.88f, h * 0.42f),
            strokeWidth = 1.8.dp.toPx(),
        )
        drawLine(
            color = NewWordChipText,
            start = Offset(w * 0.32f, h * 0.12f),
            end = Offset(w * 0.32f, h * 0.28f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = NewWordChipText,
            start = Offset(w * 0.68f, h * 0.12f),
            end = Offset(w * 0.68f, h * 0.28f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun formatJoinedDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return runCatching {
        val normalized = iso.replace(Regex("\\.\\d+"), "").replace("Z", "+00:00")
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = parser.parse(normalized) ?: return null
        val formatter = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).apply {
            timeZone = TimeZone.getDefault()
        }
        formatter.format(parsed)
    }.getOrNull()
}
