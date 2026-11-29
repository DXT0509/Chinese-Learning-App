package com.example.chineselearningapp.feature.dictionary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.designsystem.*
import com.example.chineselearningapp.domain.model.*
import com.example.chineselearningapp.domain.repository.LearnedWordsRepository
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.vocabulary.LearnedWordSource
import com.example.chineselearningapp.feature.dictionary.handwriting.*
import com.example.chineselearningapp.feature.roadmap.Lesson3DIconButton
import com.example.chineselearningapp.feature.roadmap.LessonPrimary3DButton
import com.example.chineselearningapp.feature.roadmap.TianZiGeGridCanvas
import com.example.chineselearningapp.feature.roadmap.rememberWordSpeech
import com.example.chineselearningapp.feature.vocabulary.MasterySegmentedBar
import com.example.chineselearningapp.feature.vocabulary.VocabularyWordCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class DictionaryToastPayload(
    val id: Long,
    val message: String,
    val undoWordId: String? = null,
    val undoWasSave: Boolean = false
)

@Composable
fun DictionarySearchScreen(
    state: DictionarySearchState,
    edit: (String, Boolean) -> Unit,
    retry: () -> Unit,
    loadMore: () -> Unit,
    open: (String) -> Unit,
    back: () -> Unit,
    handwriting: HandwritingViewModel? = null,
    learnedWordsRepository: LearnedWordsRepository? = null,
    onSessionExpired: () -> Unit = {}
) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(state.query)) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val hapticsManager = com.example.chineselearningapp.core.feedback.rememberHapticsManager()
    val scope = rememberCoroutineScope()
    val inkState = handwriting?.state?.collectAsStateWithLifecycle()?.value ?: HandwritingState()
    val learnedWords by (learnedWordsRepository?.observeAll() ?: remember { kotlinx.coroutines.flow.flowOf(emptyList()) })
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val learnedById = remember(learnedWords) { learnedWords.associateBy { it.wordId } }
    val learnedByHanzi = remember(learnedWords) { learnedWords.associateBy { it.simplified } }
    var newlySavedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var savingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var toast by remember { mutableStateOf<DictionaryToastPayload?>(null) }

    LaunchedEffect(learnedWordsRepository) {
        if (learnedWordsRepository != null && learnedWords.isEmpty()) {
            runCatching { learnedWordsRepository.refresh() }
        }
    }

    LaunchedEffect(handwriting) {
        if (handwriting != null && inkState.phase == HandwritingPhase.Closed) {
            handwriting.open()
        }
    }

    // Auto-recognize 900ms after pen lift without additional strokes
    LaunchedEffect(handwriting, inkState.strokes, inkState.drawing, inkState.phase) {
        if (handwriting != null && !inkState.drawing && inkState.strokes.isNotEmpty() && inkState.phase == HandwritingPhase.Ready) {
            delay(900)
            handwriting.recognize()
        }
    }

    val context = LocalContext.current
    DisposableEffect(handwriting, context) {
        onDispose {
            var owner = context
            while (owner is android.content.ContextWrapper && owner !is android.app.Activity) owner = owner.baseContext
            if ((owner as? android.app.Activity)?.isChangingConfigurations != true) handwriting?.close()
        }
    }

    val canDraw = handwriting != null && inkState.phase !in setOf(
        HandwritingPhase.Preparing,
        HandwritingPhase.Downloading,
        HandwritingPhase.ModelError
    )

    fun quickSave(entryId: String) {
        val repo = learnedWordsRepository ?: return
        if (entryId in savingIds) return
        savingIds = savingIds + entryId
        scope.launch {
            try {
                repo.saveWord(entryId)
                newlySavedIds = newlySavedIds + entryId
                hapticsManager.perform(haptic, HapticFeedbackType.TextHandleMove)
                toast = DictionaryToastPayload(
                    id = System.currentTimeMillis(),
                    message = "Đã thêm vào lịch ôn tập",
                    undoWordId = entryId,
                    undoWasSave = true
                )
            } catch (error: Exception) {
                if (error.isUnauthorized()) onSessionExpired()
            } finally {
                savingIds = savingIds - entryId
            }
        }
    }

    fun handleUndo(payload: DictionaryToastPayload) {
        val repo = learnedWordsRepository ?: return
        val wordId = payload.undoWordId ?: return
        toast = null
        scope.launch {
            try {
                if (payload.undoWasSave) {
                    repo.unsaveWord(wordId)
                    newlySavedIds = newlySavedIds - wordId
                } else {
                    repo.saveWord(wordId)
                }
            } catch (error: Exception) {
                if (error.isUnauthorized()) onSessionExpired()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface0)
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top row: Chunky Back button + "Tra từ điển"
            ChunkyBackHeader(title = "Tra từ điển", onBack = back)

            // 2. Query input (margin top 12dp, horizontal 16dp)
            DictionaryQueryField(
                value = field,
                onValueChange = { next ->
                    field = next
                    edit(next.text, next.composition != null)
                },
                onClear = {
                    field = TextFieldValue("")
                    edit("", false)
                },
                onSearchSubmit = {
                    keyboard?.hide()
                    focus.clearFocus()
                    edit(field.text, false)
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )

            // 3. Drawing canvas card (margin 12dp 16dp)
            if (handwriting != null) {
                DictionaryHandwritingCard(
                    strokes = inkState.strokes,
                    enabled = canDraw,
                    undoEnabled = inkState.strokes.isNotEmpty() && !inkState.drawing,
                    clearEnabled = inkState.strokes.isNotEmpty() && !inkState.drawing,
                    onBeginStroke = handwriting::beginStroke,
                    onCompleteStroke = handwriting::endStroke,
                    onUndo = handwriting::undo,
                    onClear = handwriting::clear,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )

                // 4. Candidate chips row (height 52dp, horizontal scroll, padding 16dp, gap 8dp)
                DictionaryCandidateRow(
                    candidates = inkState.candidates.take(8),
                    onSelect = { candidate ->
                        field = insertHandwriting(field, candidate)
                        handwriting.clear()
                        edit(field.text, false)
                    }
                )
            } else {
                Spacer(Modifier.height(12.dp))
            }

            // 5. Live results list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state.phase) {
                    DictionaryPhase.Empty -> {
                        item(key = "empty_prompt") {
                            DictionaryEmptyPrompt()
                        }
                    }
                    DictionaryPhase.NoResults -> {
                        item(key = "no_results") {
                            DictionaryNoResultsState(query = state.query.trim())
                        }
                    }
                    DictionaryPhase.Loading, DictionaryPhase.Typing -> {
                        if (state.phase == DictionaryPhase.Loading) {
                            item(key = "loading") {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Primary,
                                    trackColor = LessonBorder
                                )
                            }
                        }
                    }
                    DictionaryPhase.Results -> {
                        items(state.items, key = { it.entryId }) { suggestion ->
                            val learned = learnedById[suggestion.entryId] ?: learnedByHanzi[suggestion.simplified]
                            val cardWord = learned ?: LearnedWord(
                                word = VocabularyEntry(
                                    id = suggestion.entryId,
                                    simplified = suggestion.simplified,
                                    pinyin = suggestion.pinyin,
                                    vietnameseMeaning = suggestion.shortVietnameseMeaning.orEmpty()
                                ),
                                level = 0,
                                isDue = false,
                                sources = emptySet(),
                                learnedAt = 0L
                            )
                            VocabularyWordCard(
                                word = cardWord,
                                onClick = {
                                    keyboard?.hide()
                                    focus.clearFocus()
                                    open(suggestion.entryId)
                                },
                                showMastery = learned != null,
                                trailingContent = {
                                    if (learnedWordsRepository != null) {
                                        DictionaryResultActionButton(
                                            isLearned = learned != null,
                                            animatePop = suggestion.entryId in newlySavedIds,
                                            enabled = suggestion.entryId !in savingIds,
                                            onQuickSave = { quickSave(suggestion.entryId) }
                                        )
                                    }
                                }
                            )
                        }

                        if (state.nextOffset != null) {
                            item(key = "more") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.pageError) {
                                        Text(
                                            text = stringResource(R.string.dictionary_error),
                                            style = FontCaption.copy(color = DangerColor)
                                        )
                                    }
                                    SecondaryButton(
                                        text = stringResource(if (state.pageError) R.string.dictionary_retry else R.string.dictionary_more),
                                        onClick = loadMore,
                                        enabled = !state.loadingMore
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        item(key = "status") {
                            DictionaryStatus(state.phase, retry)
                        }
                    }
                }
            }
        }

        DictionaryToastHost(
            toast = toast,
            onDismiss = { toast = null },
            onUndo = ::handleUndo,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
fun DictionaryDetailScreen(
    state: DictionaryDetailState,
    retry: () -> Unit,
    back: () -> Unit,
    learnedWordsRepository: LearnedWordsRepository? = null,
    onSessionExpired: () -> Unit = {},
    savedAction: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val hapticsManager = com.example.chineselearningapp.core.feedback.rememberHapticsManager()
    val scope = rememberCoroutineScope()

    val learnedWords by (learnedWordsRepository?.observeAll() ?: remember { kotlinx.coroutines.flow.flowOf(emptyList()) })
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var toast by remember { mutableStateOf<DictionaryToastPayload?>(null) }
    var showUnsaveDialog by remember { mutableStateOf(false) }
    var showStrokeSheet by remember { mutableStateOf(false) }
    var mutating by remember { mutableStateOf(false) }
    var popTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(learnedWordsRepository) {
        if (learnedWordsRepository != null && learnedWords.isEmpty()) {
            runCatching { learnedWordsRepository.refresh() }
        }
    }

    fun saveCurrent(entryId: String) {
        val repo = learnedWordsRepository ?: return
        if (mutating) return
        mutating = true
        scope.launch {
            try {
                repo.saveWord(entryId)
                popTrigger++
                hapticsManager.perform(haptic, HapticFeedbackType.TextHandleMove)
                toast = DictionaryToastPayload(
                    id = System.currentTimeMillis(),
                    message = "Đã thêm vào lịch ôn tập",
                    undoWordId = entryId,
                    undoWasSave = true
                )
            } catch (error: Exception) {
                if (error.isUnauthorized()) onSessionExpired()
            } finally {
                mutating = false
            }
        }
    }

    fun unsaveCurrent(entryId: String) {
        val repo = learnedWordsRepository ?: return
        if (mutating) return
        mutating = true
        scope.launch {
            try {
                repo.unsaveWord(entryId)
                popTrigger++
                toast = DictionaryToastPayload(
                    id = System.currentTimeMillis(),
                    message = "Đã bỏ lưu",
                    undoWordId = entryId,
                    undoWasSave = false
                )
            } catch (error: Exception) {
                if (error.isUnauthorized()) onSessionExpired()
            } finally {
                mutating = false
            }
        }
    }

    fun handleUndo(payload: DictionaryToastPayload) {
        val repo = learnedWordsRepository ?: return
        val wordId = payload.undoWordId ?: return
        toast = null
        scope.launch {
            try {
                if (payload.undoWasSave) {
                    repo.unsaveWord(wordId)
                } else {
                    repo.saveWord(wordId)
                }
                popTrigger++
            } catch (error: Exception) {
                if (error.isUnauthorized()) onSessionExpired()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface0)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top row: Chunky Back + "Chi tiết từ"
            ChunkyBackHeader(title = "Chi tiết từ", onBack = back)

            val entry = state.entry
            if (entry == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    DictionaryStatus(state.phase, retry)
                }
            } else {
                val hanzi = entry.suggestion.simplified
                val speech = rememberWordSpeech(hanzi)
                val learned = learnedWords.firstOrNull {
                    it.wordId == entry.suggestion.entryId || it.simplified == hanzi
                }
                val charList = remember(hanzi) {
                    hanzi.codePoints().toArray().map { String(Character.toChars(it)) }
                }
                val strokeMap = remember(charList, context) {
                    charList.associateWith { ch -> StrokeDataLoader.load(context, ch) }
                }
                val hasStrokeData = strokeMap.values.any { it != null }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 84.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(8.dp))

                    // 2. Hanzi Card (150x150dp, stretches horizontally if >= 3 chars)
                    DetailHanziCard(hanzi = hanzi)

                    // 3. Pinyin + Speaker Row (margin top 16dp, centered)
                    Spacer(Modifier.height(16.dp))
                    DetailPinyinRow(
                        pinyin = entry.citationPinyin,
                        speechReady = speech.ready,
                        onSpeak = { speech.speak() }
                    )

                    // 4. Sino-Vietnamese Seal (margin top 14dp, centered, if present)
                    entry.sinoVietnamese?.takeIf { it.isNotBlank() }?.let { sino ->
                        Spacer(Modifier.height(14.dp))
                        SinoVietnameseSeal(reading = sino)
                    }

                    // 5. Status Block (margin top 16dp)
                    Spacer(Modifier.height(16.dp))
                    if (learnedWordsRepository != null) {
                        DetailStatusBlock(
                            learned = learned,
                            mutating = mutating,
                            popTrigger = popTrigger,
                            onSave = { saveCurrent(entry.suggestion.entryId) },
                            onRequestUnsave = { showUnsaveDialog = true }
                        )
                    } else {
                        savedAction()
                    }

                    if (!entry.active) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.wordbook_inactive),
                            style = FontCaption.copy(color = TextMuted)
                        )
                    }

                    // 6 & 7. Vietnamese & English Meaning Cards (margin top 12dp)
                    entry.meaningGroups.forEach { group ->
                        Spacer(Modifier.height(12.dp))
                        DetailMeaningCard(
                            label = detailMeaningLabel(group.key),
                            senses = group.value
                        )
                    }

                    // 8. Stroke order button (margin top 14dp, hidden if no stroke data)
                    if (hasStrokeData) {
                        Spacer(Modifier.height(14.dp))
                        StrokeOrderDashedButton(onClick = { showStrokeSheet = true })
                    }
                }

                if (showUnsaveDialog) {
                    AlertDialog(
                        onDismissRequest = { if (!mutating) showUnsaveDialog = false },
                        containerColor = Color.White,
                        shape = RoundedCornerShape(20.dp),
                        title = {
                            Text(
                                text = "Bỏ lưu từ này?",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                        },
                        text = {
                            Text(
                                text = "Từ sẽ bị xóa khỏi lịch ôn tập",
                                fontSize = 14.sp,
                                color = TextSecondary
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showUnsaveDialog = false
                                    unsaveCurrent(entry.suggestion.entryId)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = DangerColor,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Bỏ lưu", fontWeight = FontWeight.Medium)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showUnsaveDialog = false }) {
                                Text("Hủy", color = TextSecondary, fontWeight = FontWeight.Medium)
                            }
                        }
                    )
                }

                if (showStrokeSheet) {
                    StrokeOrderBottomSheet(
                        characters = charList,
                        strokeMap = strokeMap,
                        onDismiss = { showStrokeSheet = false }
                    )
                }
            }
        }

        DictionaryToastHost(
            toast = toast,
            onDismiss = { toast = null },
            onUndo = ::handleUndo,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun ChunkyBackHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Lesson3DIconButton(onClick = onBack) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val path = Path().apply {
                    moveTo(size.width * 0.78f, size.height * 0.50f)
                    lineTo(size.width * 0.22f, size.height * 0.50f)
                    moveTo(size.width * 0.46f, size.height * 0.22f)
                    lineTo(size.width * 0.20f, size.height * 0.50f)
                    lineTo(size.width * 0.46f, size.height * 0.78f)
                }
                drawPath(path, Primary, style = stroke)
            }
        }
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}

@Composable
private fun DictionaryQueryField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onSearchSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (focused) CorrectGlowColor else LessonBorder

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(Color.White, shape)
            .border(2.dp, borderColor, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_handwriting),
            contentDescription = null,
            tint = NavInactive,
            modifier = Modifier.size(18.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.text.isEmpty()) {
                Text(
                    text = "Vẽ chữ Hán vào khung bên dưới",
                    fontSize = 15.sp,
                    color = PinyinPlaceholder,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    color = TextPrimary
                ),
                cursorBrush = SolidColor(Primary),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (value.text.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✕",
                    color = NavInactive,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun DictionaryHandwritingCard(
    strokes: List<HandwritingStroke>,
    enabled: Boolean,
    undoEnabled: Boolean,
    clearEnabled: Boolean,
    onBeginStroke: () -> Unit,
    onCompleteStroke: (HandwritingStroke?) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .background(LessonShadow, cardShape)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color.White, cardShape)
                .border(2.dp, LessonBorder, cardShape)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF8FBF9))
            ) {
                TianZiGeGridCanvas(
                    modifier = Modifier.fillMaxSize(),
                    inset = 6.dp,
                    cornerRadius = 10.dp
                )
                DrawingCanvas(
                    strokes = strokes,
                    enabled = enabled,
                    onBeginStroke = onBeginStroke,
                    onCompleteStroke = onCompleteStroke,
                    guideCharacter = null,
                    showGrid = false,
                    strokeColor = TextPrimary,
                    strokeWidthDp = 6f,
                    backgroundColor = Color.Transparent,
                    drawBorder = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CanvasPillButton(
                    text = "Hoàn tác",
                    enabled = undoEnabled,
                    onClick = onUndo,
                    modifier = Modifier.weight(1f)
                )
                CanvasPillButton(
                    text = "Xóa nét",
                    enabled = clearEnabled,
                    onClick = onClear,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CanvasPillButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(30.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(Color.White, shape)
            .border(1.5.dp, LessonBorder, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = ToolbarTextColor
        )
    }
}

@Composable
private fun DictionaryCandidateRow(
    candidates: List<String>,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        candidates.forEachIndexed { index, candidate ->
            val isTop = index == 0
            val shape = RoundedCornerShape(12.dp)
            val borderColor = if (isTop) CorrectGlowColor else LessonBorder
            val bgColor = if (isTop) PinyinBg else Color.White

            Box(
                modifier = Modifier.padding(bottom = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(y = 3.dp)
                        .background(LessonShadow, shape)
                )
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 40.dp, minHeight = 36.dp)
                        .clip(shape)
                        .background(bgColor, shape)
                        .border(2.dp, borderColor, shape)
                        .clickable { onSelect(candidate) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = candidate,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DictionaryResultActionButton(
    isLearned: Boolean,
    animatePop: Boolean,
    enabled: Boolean,
    onQuickSave: () -> Unit
) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(isLearned, animatePop) {
        if (isLearned && animatePop) {
            scale.snapTo(0.6f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else {
            scale.snapTo(1f)
        }
    }

    if (isLearned) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(shape)
                .background(PinyinBg, shape)
                .border(1.5.dp, CorrectGlowColor, shape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val path = Path().apply {
                    moveTo(size.width * 0.18f, size.height * 0.52f)
                    lineTo(size.width * 0.42f, size.height * 0.76f)
                    lineTo(size.width * 0.84f, size.height * 0.26f)
                }
                drawPath(path, Primary, style = stroke)
            }
        }
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val offsetY by animateDpAsState(if (pressed && enabled) 2.dp else 0.dp, tween(70), label = "plusPress")
        val shape = RoundedCornerShape(12.dp)

        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 41.dp)
                .alpha(if (enabled) 1f else 0.55f),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .offset(y = 3.dp)
                    .size(38.dp)
                    .background(PrimaryDark, shape)
            )
            Box(
                modifier = Modifier
                    .offset(y = offsetY)
                    .size(38.dp)
                    .clip(shape)
                    .background(Primary, shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        onClick = onQuickSave
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    val stroke = 2.4.dp.toPx()
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.5f, size.height * 0.18f),
                        end = Offset(size.width * 0.5f, size.height * 0.82f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(size.width * 0.18f, size.height * 0.5f),
                        end = Offset(size.width * 0.82f, size.height * 0.5f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun DictionaryEmptyPrompt() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MascotView(
            expression = MascotExpression.IDLE,
            size = 68.dp,
        )
        Text(
            text = "Vẽ chữ Hán vào khung rồi chọn chữ đúng trong phần gợi ý để xem nghĩa nhé!",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = EmptyStateText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DictionaryNoResultsState(query: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Không tìm thấy từ nào chứa “$query”. Thử chọn chữ gợi ý khác nhé",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = EmptyStateText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailHanziCard(hanzi: String) {
    val charCount = hanzi.codePointCount(0, hanzi.length)
    val fontSize = when {
        charCount <= 1 -> 84.sp
        charCount == 2 -> 64.sp
        else -> 48.sp
    }
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier.padding(bottom = 6.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 6.dp)
                .background(LessonShadow, shape)
        )
        Box(
            modifier = Modifier
                .widthIn(min = 150.dp)
                .height(150.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = shape,
                    ambientColor = Primary.copy(alpha = 0.20f),
                    spotColor = Primary.copy(alpha = 0.25f)
                )
                .clip(shape)
                .background(Color.White, shape)
                .border(2.dp, LessonBorder, shape),
            contentAlignment = Alignment.Center
        ) {
            TianZiGeGridCanvas(
                modifier = Modifier.matchParentSize(),
                inset = 10.dp,
                cornerRadius = 14.dp
            )
            Text(
                text = hanzi,
                fontFamily = FontFamily.Serif,
                fontSize = fontSize,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun DetailPinyinRow(
    pinyin: String,
    speechReady: Boolean,
    onSpeak: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val pillShape = RoundedCornerShape(16.dp)
        Box(
            modifier = Modifier.padding(bottom = 4.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = 4.dp)
                    .background(PinyinBorder, pillShape)
            )
            Box(
                modifier = Modifier
                    .background(PinyinBg, pillShape)
                    .border(2.dp, PinyinBorder, pillShape)
                    .padding(horizontal = 16.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pinyin,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = Primary
                )
            }
        }

        val speakerInteraction = remember { MutableInteractionSource() }
        val isPressed by speakerInteraction.collectIsPressedAsState()
        val offsetY = if (isPressed && speechReady) 3.dp else 0.dp
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 48.dp)
                .alpha(if (speechReady) 1f else 0.45f),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .offset(y = 4.dp)
                    .size(44.dp)
                    .background(PrimaryDark, CircleShape)
            )
            Box(
                modifier = Modifier
                    .offset(y = offsetY)
                    .size(44.dp)
                    .background(Primary, CircleShape)
                    .clickable(
                        interactionSource = speakerInteraction,
                        indication = null,
                        enabled = speechReady,
                        onClick = onSpeak
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_volume),
                    contentDescription = stringResource(R.string.word_reveal_listen),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun SinoVietnameseSeal(reading: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .graphicsLayer { rotationZ = -2f }
            .padding(bottom = 3.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 3.dp)
                .background(SealBorder, shape)
        )
        Row(
            modifier = Modifier
                .background(DangerBg, shape)
                .border(2.dp, SealBorder, shape)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "HÁN VIỆT",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = DangerColor
            )
            Text(
                text = reading,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = DangerColor
            )
        }
    }
}

@Composable
private fun DetailStatusBlock(
    learned: LearnedWord?,
    mutating: Boolean,
    popTrigger: Int,
    onSave: () -> Unit,
    onRequestUnsave: () -> Unit
) {
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(popTrigger) {
        if (popTrigger > 0) {
            popScale.snapTo(0.92f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val isRoadmap = learned != null && LearnedWordSource.ROADMAP in learned.sources
    val isSavedOnly = learned != null && !isRoadmap

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
    ) {
        when {
            isRoadmap -> {
                val shape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(StructureChipBg, shape)
                        .border(2.dp, StructureChipBorder, shape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MasterySegmentedBar(level = learned.level)
                    Text(
                        text = "Đã học trong lộ trình",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = StructureChipText
                    )
                    Text(
                        text = "Tự động có trong lịch ôn tập",
                        fontSize = 12.sp,
                        color = Color(0xFF4A62B0)
                    )
                }
            }
            isSavedOnly -> {
                val shape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(SuccessBannerBg, shape)
                        .border(2.dp, PinyinBorder, shape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToastCheckCircleIcon(
                        color = SuccessStrokeColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Đã lưu",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryDark
                        )
                        Text(
                            text = "Sẽ xuất hiện trong Ôn tập",
                            fontSize = 12.sp,
                            color = Color(0xFF3D7A58)
                        )
                    }
                    TextButton(
                        onClick = onRequestUnsave,
                        enabled = !mutating,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Bỏ lưu",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = DangerColor
                        )
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LessonPrimary3DButton(
                        text = "＋ Lưu vào từ vựng",
                        onClick = onSave,
                        enabled = !mutating
                    )
                    Text(
                        text = "Từ sẽ được thêm vào lịch ôn tập ngắt quãng",
                        fontSize = 11.sp,
                        color = MeaningLabel,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMeaningCard(
    label: String,
    senses: List<DictionarySense>
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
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
                .background(Color.White, shape)
                .border(2.dp, LessonBorder, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = MeaningLabel
            )
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    senses.forEach { sense ->
                        Text(
                            text = "${sense.number}. ${sense.gloss}",
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StrokeOrderDashedButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .drawBehind {
                val stroke = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
                drawRoundRect(
                    color = PinyinBorder,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = stroke
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "✍️ Xem thứ tự nét",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Primary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StrokeOrderBottomSheet(
    characters: List<String>,
    strokeMap: Map<String, CharacterStrokeData?>,
    onDismiss: () -> Unit
) {
    val validChars = remember(characters, strokeMap) {
        characters.filter { strokeMap[it] != null }
    }
    var selectedChar by remember(validChars) { mutableStateOf(validChars.firstOrNull().orEmpty()) }
    var replayTrigger by remember { mutableIntStateOf(0) }
    val activeData = strokeMap[selectedChar]

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Thứ tự nét viết",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )

            if (validChars.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    validChars.forEach { ch ->
                        val selected = ch == selectedChar
                        val chipShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (selected) PinyinBg else Color.White)
                                .border(2.dp, if (selected) CorrectGlowColor else LessonBorder, chipShape)
                                .clickable {
                                    selectedChar = ch
                                    replayTrigger++
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ch,
                                fontFamily = FontFamily.Serif,
                                fontSize = 20.sp,
                                color = if (selected) Primary else TextPrimary
                            )
                        }
                    }
                }
            }

            if (activeData != null) {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFF8FBF9))
                        .border(2.dp, LessonBorder, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    TianZiGeGridCanvas(
                        modifier = Modifier.fillMaxSize(),
                        inset = 10.dp,
                        cornerRadius = 12.dp
                    )
                    StrokeOrderPlayer(
                        strokeData = activeData,
                        replayTrigger = replayTrigger,
                        size = 152.dp
                    )
                }

                SecondaryButton(
                    text = "Phát lại",
                    onClick = { replayTrigger++ }
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DictionaryToastHost(
    toast: DictionaryToastPayload?,
    onDismiss: () -> Unit,
    onUndo: (DictionaryToastPayload) -> Unit,
    modifier: Modifier = Modifier
) {
    if (toast == null) return

    val translateY = remember(toast.id) { Animatable(80f) }
    val alpha = remember(toast.id) { Animatable(0f) }

    LaunchedEffect(toast.id) {
        launch {
            translateY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            alpha.animateTo(1f, tween(160))
        }
        delay(1800)
        onDismiss()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .graphicsLayer {
                translationY = translateY.value
                this.alpha = alpha.value
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PrimaryDark)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToastCheckCircleIcon(
                color = Color(0xFF4BE08A),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = toast.message,
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            if (toast.undoWordId != null) {
                Text(
                    text = "Hoàn tác",
                    color = Color(0xFF4BE08A),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onUndo(toast) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ToastCheckCircleIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
            color = color,
            radius = size.minDimension * 0.45f,
            style = stroke
        )
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.50f)
            lineTo(size.width * 0.44f, size.height * 0.66f)
            lineTo(size.width * 0.72f, size.height * 0.34f)
        }
        drawPath(path, color, style = stroke)
    }
}

@Composable
private fun detailMeaningLabel(language: String): String = when (language) {
    "vi" -> "NGHĨA TIẾNG VIỆT"
    "en" -> "NGHĨA TIẾNG ANH"
    else -> stringResource(R.string.dictionary_meaning_other, language)
}

@Composable
private fun DictionaryStatus(phase: DictionaryPhase, retry: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White, shape)
            .border(2.dp, LessonBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (phase == DictionaryPhase.Loading) {
            AppProgressBar(progress = 0.5f)
        }
        Text(
            text = stringResource(when (phase) {
                DictionaryPhase.Empty -> R.string.dictionary_initial
                DictionaryPhase.Typing -> R.string.dictionary_typing
                DictionaryPhase.Loading -> R.string.dictionary_loading
                DictionaryPhase.NoResults -> R.string.dictionary_empty
                DictionaryPhase.Invalid -> R.string.dictionary_invalid
                DictionaryPhase.Expired -> R.string.dictionary_expired
                DictionaryPhase.NotFound -> R.string.dictionary_not_found
                else -> R.string.dictionary_error
            }),
            style = FontBody.copy(color = TextSecondary)
        )
        if (phase == DictionaryPhase.Error) {
            SecondaryButton(onClick = retry, text = stringResource(R.string.dictionary_retry))
        }
    }
}

private fun Exception.isUnauthorized(): Boolean =
    this is com.example.chineselearningapp.feature.auth.data.SessionExpired ||
        (this is retrofit2.HttpException && code() == 401)
