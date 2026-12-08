package com.example.chineselearningapp.feature.vocabulary

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.CorrectGlowColor
import com.example.chineselearningapp.core.designsystem.EmptyStateText
import com.example.chineselearningapp.core.designsystem.InactiveStrokeColor
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.NavInactive
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.PinyinPlaceholder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.PrimaryShadow
import com.example.chineselearningapp.core.designsystem.SubtitleCaptionColor
import com.example.chineselearningapp.core.designsystem.Surface0
import com.example.chineselearningapp.core.designsystem.Surface2
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.TianZiGeGrid
import com.example.chineselearningapp.core.designsystem.MascotView
import com.example.chineselearningapp.domain.model.MascotExpression
import com.example.chineselearningapp.core.designsystem.ToolbarTextColor
import com.example.chineselearningapp.core.designsystem.masteryLevelToken
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.feature.roadmap.LessonPrimary3DButton

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VocabularyScreen(
    state: VocabularyUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (VocabularyFilter) -> Unit,
    onSortChange: (VocabularySort) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onOpenWord: (String) -> Unit,
    onOpenDictionary: () -> Unit,
    levelFilter: Int? = state.levelFilter,
    onClearLevelFilter: () -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface0),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)
    ) {
        // 1. Header: prominent title + count pill (no Back button)
        item(key = "header") {
            VocabularyHeader(totalCount = state.totalCount)
        }

        // 2. Action card "Tra từ mới" (margin top 12dp)
        item(key = "dictionary_action") {
            Spacer(Modifier.height(12.dp))
            DictionaryActionCard(onClick = onOpenDictionary)
        }

        if (state.loading) {
            item(key = "loading") {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Primary,
                    trackColor = LessonBorder
                )
            }
        }

        if (state.error) {
            item(key = "error") {
                Spacer(Modifier.height(10.dp))
                VocabularyErrorCard(onRetry = onRefresh)
            }
        }

        // 3. Sticky Header: Search box + Filter chips + Sort selector
        stickyHeader(key = "sticky_controls") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface0)
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VocabularySearchBar(
                    query = state.query,
                    onQueryChange = onQueryChange
                )
                FilterChipRow(
                    selectedFilter = state.filter,
                    onFilterChange = onFilterChange,
                    levelFilter = levelFilter,
                    onClearLevelFilter = onClearLevelFilter
                )
                SortSelectorRow(
                    selectedSort = state.sort,
                    onSortChange = onSortChange
                )
            }
        }

        // 4. Empty states or word list
        if (state.totalCount == 0 && !state.loading && !state.error) {
            item(key = "empty_all") {
                EmptyVocabularyState(onOpenDictionary = onOpenDictionary)
            }
        } else if (state.totalCount > 0 && state.items.isEmpty()) {
            item(key = "empty_filtered") {
                EmptyFilteredState(onClearFilters = onClearFilters)
            }
        } else {
            items(state.items, key = { it.wordId }) { word ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .animateItem()
                ) {
                    VocabularyWordCard(
                        word = word,
                        onClick = { onOpenWord(word.wordId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VocabularyHeader(totalCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.verticalGradient(listOf(CorrectGlowColor, Primary)))
            )
            Column {
                Text(
                    text = "Từ vựng",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = TextPrimary
                )
                Text(
                    text = "Kho từ đã lưu & lộ trình",
                    fontSize = 12.sp,
                    color = SubtitleCaptionColor
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = PinyinBg,
            border = BorderStroke(1.5.dp, PinyinBorder)
        ) {
            Text(
                text = "$totalCount từ đã học",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DictionaryActionCard(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shadowHeight by animateDpAsState(
        targetValue = if (isPressed) 1.dp else 5.dp,
        animationSpec = tween(durationMillis = 80),
        label = "dictCardShadow"
    )
    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed) 4.dp else 0.dp,
        animationSpec = tween(durationMillis = 80),
        label = "dictCardPress"
    )

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 5.dp)
    ) {
        // Hard 3D bottom shadow plate
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowHeight + pressOffsetY)
                .background(PrimaryShadow, shape)
        )
        // Gradient card surface (compact height driven solely by Row content)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = pressOffsetY)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(Primary, PrimaryDark)), shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
        ) {
            // Decorative "字" clipped inside matchParentSize so it never inflates card height
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
            ) {
                Text(
                    text = "字",
                    fontSize = 84.sp,
                    fontFamily = FontFamily.Serif,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .wrapContentSize(Alignment.TopEnd, unbounded = true)
                        .align(Alignment.TopEnd)
                        .offset(x = (-6).dp, y = (-16).dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    SearchMagnifierIcon(tint = Color.White, size = 20.dp)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tra từ mới",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Vẽ hoặc gõ chữ Hán để khám phá",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VocabularySearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val borderColor = if (focused) CorrectGlowColor else LessonBorder
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(Surface2, shape)
            .border(2.dp, borderColor, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SearchMagnifierIcon(tint = NavInactive, size = 18.dp)
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Tìm chữ Hán, pinyin hoặc nghĩa",
                    fontSize = 14.sp,
                    color = PinyinPlaceholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = TextPrimary
                ),
                cursorBrush = SolidColor(Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    focusManager.clearFocus()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (query.isNotEmpty()) {
            Text(
                text = "✕",
                fontSize = 14.sp,
                color = NavInactive,
                modifier = Modifier
                    .clickable { onQueryChange("") }
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun FilterChipRow(
    selectedFilter: VocabularyFilter,
    onFilterChange: (VocabularyFilter) -> Unit,
    levelFilter: Int? = null,
    onClearLevelFilter: () -> Unit = {}
) {
    val chips = listOf(
        VocabularyFilter.ALL to "Tất cả",
        VocabularyFilter.LEARNING to "Đang học",
        VocabularyFilter.MASTERED to "Đã thuộc"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (levelFilter != null) {
            val token = masteryLevelToken(levelFilter)
            val shape = RoundedCornerShape(16.dp)
            Box(modifier = Modifier.padding(bottom = 3.dp)) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(y = 3.dp)
                        .background(token.barColor.copy(alpha = 0.7f), shape)
                )
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(shape)
                        .background(token.barColor, shape)
                        .clickable(onClick = onClearLevelFilter)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Mức ${token.level}: ${token.name} ✕",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }
        }
        chips.forEach { (filter, label) ->
            val selected = levelFilter == null && filter == selectedFilter
            val shape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier.padding(bottom = if (selected) 3.dp else 0.dp)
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
                        .height(32.dp)
                        .clip(shape)
                        .background(if (selected) Primary else Surface2, shape)
                        .then(
                            if (selected) Modifier
                            else Modifier.border(1.5.dp, LessonBorder, shape)
                        )
                        .clickable { onFilterChange(filter) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (selected) Color.White else ToolbarTextColor
                    )
                }
            }
        }
    }
}

@Composable
private fun SortSelectorRow(
    selectedSort: VocabularySort,
    onSortChange: (VocabularySort) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val pillShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Sắp xếp",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = SubtitleCaptionColor
        )
        Box {
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(pillShape)
                    .background(Surface2, pillShape)
                    .border(1.5.dp, LessonBorder, pillShape)
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = selectedSort.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = ToolbarTextColor
                )
                Text(
                    text = "▾",
                    fontSize = 11.sp,
                    color = NavInactive
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = Surface2
            ) {
                VocabularySort.entries.forEach { option ->
                    val isSelected = option == selectedSort
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) Primary else TextPrimary
                            )
                        },
                        onClick = {
                            expanded = false
                            onSortChange(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun VocabularyWordCard(
    word: LearnedWord,
    onClick: () -> Unit,
    showMastery: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shadowHeight by animateDpAsState(
        targetValue = if (isPressed) 1.dp else 4.dp,
        animationSpec = tween(durationMillis = 70),
        label = "wordCardShadow"
    )
    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed) 3.dp else 0.dp,
        animationSpec = tween(durationMillis = 70),
        label = "wordCardPress"
    )

    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        // Hard 3D bottom shadow
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowHeight + pressOffsetY)
                .background(LessonShadow, cardShape)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = pressOffsetY)
                .clip(cardShape)
                .background(Surface2, cardShape)
                .border(2.dp, LessonBorder, cardShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HanziTianZiGeTile(hanzi = word.simplified)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = word.pinyin,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = word.meaning.ifBlank { "—" },
                    fontSize = 14.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showMastery) {
                    MasterySegmentedBar(level = word.level)
                }
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}

@Composable
internal fun HanziTianZiGeTile(hanzi: String) {
    val tileShape = RoundedCornerShape(16.dp)
    val fontSize = if (hanzi.length >= 3) 20.sp else 28.sp

    Box(
        modifier = Modifier.padding(bottom = 3.dp)
    ) {
        // Bottom 3D shadow 3dp #b9dfc9
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 3.dp)
                .background(PinyinBorder, tileShape)
        )
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .clip(tileShape)
                .background(PinyinBg, tileShape)
                .border(2.dp, PinyinBorder, tileShape),
            contentAlignment = Alignment.Center
        ) {
            // TianZiGe grid overlay
            Canvas(modifier = Modifier.matchParentSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                val strokeWidth = 1.dp.toPx()
                drawLine(
                    color = TianZiGeGrid,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = strokeWidth,
                    pathEffect = dash
                )
                drawLine(
                    color = TianZiGeGrid,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = strokeWidth,
                    pathEffect = dash
                )
            }
            Text(
                text = hanzi,
                fontFamily = FontFamily.Serif,
                fontSize = fontSize,
                color = TextPrimary,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
internal fun MasterySegmentedBar(level: Int) {
    val clamped = level.coerceIn(0, 5)
    val activeColor = if (clamped > 0) masteryLevelToken(clamped).barColor else InactiveStrokeColor
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (index in 0 until 5) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (index < clamped) activeColor else InactiveStrokeColor)
            )
        }
    }
}

@Composable
private fun EmptyVocabularyState(onOpenDictionary: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 36.dp, bottom = 24.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MascotView(
            expression = MascotExpression.IDLE,
            animateIdle = true,
            size = 88.dp,
        )
        Text(
            text = "Chưa có từ nào. Học bài hoặc tra từ điển để bắt đầu!",
            fontSize = 13.sp,
            color = EmptyStateText,
            textAlign = TextAlign.Center
        )
        LessonPrimary3DButton(
            text = "Tra từ mới",
            onClick = onOpenDictionary,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmptyFilteredState(onClearFilters: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp, bottom = 24.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Không tìm thấy từ nào",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Thử đổi từ khóa tìm kiếm hoặc chọn bộ lọc khác",
            fontSize = 13.sp,
            color = EmptyStateText,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onClearFilters) {
            Text(
                text = "Xóa bộ lọc",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Primary
            )
        }
    }
}

@Composable
private fun VocabularyErrorCard(onRetry: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Surface2,
        border = BorderStroke(2.dp, LessonBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Không tải được danh sách từ vựng",
                fontSize = 13.sp,
                color = EmptyStateText,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) {
                Text(
                    text = "Thử lại",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Primary
                )
            }
        }
    }
}

@Composable
private fun SearchMagnifierIcon(tint: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = 2.dp.toPx()
        val radius = this.size.minDimension * 0.34f
        val center = Offset(this.size.width * 0.42f, this.size.height * 0.42f)
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = stroke)
        )
        drawLine(
            color = tint,
            start = Offset(center.x + radius * 0.7f, center.y + radius * 0.7f),
            end = Offset(this.size.width * 0.88f, this.size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}
