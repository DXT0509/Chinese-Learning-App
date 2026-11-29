package com.example.chineselearningapp.feature.roadmap

import com.example.chineselearningapp.domain.model.MascotExpression
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.core.designsystem.*
import com.example.chineselearningapp.domain.model.RoadmapExample
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingStroke
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CORRECT_TITLES = listOf("Tuyệt vời!", "Chuẩn rồi!", "Quá đỉnh!", "Giỏi lắm!")

@Composable
internal fun TranslationScreen(
    sentence: RoadmapExample?,
    state: LessonState,
    model: LessonViewModel,
    enabled: Boolean,
    recognize: suspend (List<HandwritingStroke>) -> String?,
    next: () -> Unit,
    back: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float = 7f / 9f,
    onKnownWord: () -> Unit = {},
    onLeaveLesson: () -> Unit = {},
    onPauseLesson: () -> Unit = {},
    onResumeLesson: () -> Unit = {},
    recognizeCandidates: (suspend (List<HandwritingStroke>) -> List<String>)? = null,
    status: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appPreferences = remember(context) { AppPreferences(context.applicationContext) }
    val audioVolume by appPreferences.audioVolume.collectAsState(initial = 1.0f)
    val feedbackPlayer = rememberWritingFeedbackPlayer { audioVolume }

    val target = sentence?.simplified.orEmpty()
    val speech = rememberWordSpeech(target, volume = audioVolume)

    val isFillInTheBlank = sentence != null && (
        sentence.vietnamese.contains("...") ||
        sentence.vietnamese.contains("Điền", ignoreCase = true) ||
        sentence.simplified.length == 1
    )

    var recognizing by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf(false) }
    var candidateAlternatives by rememberSaveable { mutableStateOf(listOf<String>()) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showResultBanner by remember { mutableStateOf(false) }
    var bannerTitle by remember { mutableStateOf("Tuyệt vời!") }

    val targetCharacters = remember(target) {
        normalizeChinese(target).codePoints().toArray().map { String(Character.toChars(it)) }
    }
    val writtenCharacters = remember(state.translation) {
        state.translation.codePoints().toArray().map { String(Character.toChars(it)) }
    }

    // Active slot being edited (defaults to next empty slot)
    var selectedSlot by rememberSaveable { mutableIntStateOf(0) }
    var lastEditedSlot by rememberSaveable { mutableIntStateOf(0) }

    suspend fun doRecognize(ink: List<HandwritingStroke>): List<String> {
        if (ink.isEmpty()) return emptyList()
        return try {
            if (recognizeCandidates != null) {
                recognizeCandidates(ink)
            } else {
                recognize(ink)?.let { listOf(it) } ?: emptyList()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun commitRecognizedCharacter(char: String, others: List<String>) {
        if (selectedSlot < writtenCharacters.size) {
            model.setCharacterAt(selectedSlot, char)
        } else {
            model.appendCharacter(char)
        }
        lastEditedSlot = selectedSlot
        candidateAlternatives = others
        // Advance to next slot
        selectedSlot = selectedSlot + 1
    }

    suspend fun performRecognitionNow() {
        val ink = state.translationInk
        if (ink.isEmpty() || recognizing) return
        recognizing = true
        try {
            val candidates = doRecognize(ink)
            if (candidates.isNotEmpty()) {
                val best = candidates.first()
                val others = candidates.drop(1).take(3)
                commitRecognizedCharacter(best, others)
            }
        } finally {
            recognizing = false
        }
    }

    // Reactive auto-recognition: reacts to every new stroke when drawing ends.
    // When user begins another stroke (drawing = true), this LaunchedEffect cancels automatically.
    LaunchedEffect(state.translationInk, drawing) {
        val ink = state.translationInk
        if (ink.isEmpty() || drawing || recognizing || showResultBanner) return@LaunchedEffect
        delay(1100L) // Wait 1.1s of idle pause after the stroke completes
        if (!drawing && state.translationInk.isNotEmpty() && !recognizing) {
            performRecognitionNow()
        }
    }

    fun handleCheck() {
        if (state.translation.isBlank() || recognizing || drawing) return
        val isCorrect = normalizeChinese(state.translation) == normalizeChinese(target)
        model.checkTranslation(target)
        if (isCorrect) {
            bannerTitle = CORRECT_TITLES.random()
            feedbackPlayer.playCorrect()
        } else {
            feedbackPlayer.playIncorrect()
            speech.speak()
        }
        showResultBanner = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Surface0)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // 1. Top bar
            LessonTopBar(
                progress = progress,
                canGoBack = enabled && !recognizing && !drawing,
                onBack = back,
                onSettings = { showSettingsSheet = true }
            )

            status()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (sentence == null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFFFFF7ED),
                        border = BorderStroke(1.5.dp, Color(0xFFFFEDD5)),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = "✦ BÀI HỌC ĐẦU TIÊN",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC2410C),
                            letterSpacing = 0.5.sp
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, LessonBorder),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "🎉",
                                fontSize = 44.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.lesson_flow_first_lesson_title),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.lesson_flow_first_lesson_desc),
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // 2. Badge: "✍️ DỊCH SANG TIẾNG TRUNG" or "✍️ ĐIỀN TỪ THÍCH HỢP"
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isFillInTheBlank) Color(0xFFFEF3C7) else Color(0xFFE2F4FA),
                        border = BorderStroke(1.5.dp, if (isFillInTheBlank) Color(0xFFFDE68A) else Color(0xFFBCE3F5)),
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = stringResource(if (isFillInTheBlank) R.string.lesson_flow_fill_blank_badge else R.string.lesson_flow_translation_badge),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFillInTheBlank) Color(0xFF92400E) else Color(0xFF147B96),
                            letterSpacing = 0.5.sp
                        )
                    }

                    // 3. Vietnamese prompt card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, LessonBorder),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(if (isFillInTheBlank) R.string.lesson_flow_fill_blank_label else R.string.lesson_flow_translation_vietnamese_label),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF7A9387),
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = sentence.vietnamese,
                                fontSize = if (sentence.vietnamese.length > 28) 18.sp else 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 4. Character slots row (Clickable to edit any character!)
                    val slotCount = maxOf(targetCharacters.size, writtenCharacters.size)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until slotCount) {
                            val char = writtenCharacters.getOrNull(i)
                            val isWritten = char != null
                            val isSelected = i == selectedSlot

                            Surface(
                                modifier = Modifier
                                    .padding(horizontal = 5.dp)
                                    .size(width = 56.dp, height = 64.dp)
                                    .clickable(enabled = enabled && !recognizing) {
                                        selectedSlot = i
                                        candidateAlternatives = emptyList()
                                        model.clearTranslationInk()
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) Color(0xFFF0FAF4) else Color.White,
                                border = BorderStroke(
                                    width = if (isSelected) 2.5.dp else 1.5.dp,
                                    color = if (isSelected) Primary else LessonBorder
                                ),
                                shadowElevation = if (isSelected) 3.dp else if (isWritten) 2.dp else 0.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isWritten) {
                                        Text(
                                            text = char,
                                            fontSize = 28.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) PrimaryDark else TextPrimary
                                        )
                                        // If selected and written, show small remove '✕' badge on top-right
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .size(16.dp)
                                                    .background(Color(0xFFFDE8E8), CircleShape)
                                                    .border(1.dp, Color(0xFFF0BCBC), CircleShape)
                                                    .clickable {
                                                        model.deleteCharacterAt(i)
                                                        candidateAlternatives = emptyList()
                                                        selectedSlot = i.coerceAtLeast(0)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "✕",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = DangerColor
                                                )
                                            }
                                        }
                                    } else if (isSelected && recognizing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Primary,
                                            strokeWidth = 2.dp
                                        )
                                    } else if (isSelected) {
                                        // Active slot bottom bar indicator
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 6.dp)
                                                .size(width = 18.dp, height = 3.dp)
                                                .background(Primary.copy(alpha = 0.6f), RoundedCornerShape(1.5.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Candidate alternatives: "Không phải? Chọn chữ khác: [ 如 ] [ 女 ] [ 妤 ]"
                    if (candidateAlternatives.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = stringResource(R.string.lesson_flow_translation_choose_other),
                                fontSize = 12.sp,
                                color = Color(0xFF6B8074)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                candidateAlternatives.forEach { alt ->
                                    Surface(
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 36.dp)
                                            .clickable(enabled = enabled && !recognizing) {
                                                if (lastEditedSlot in writtenCharacters.indices) {
                                                    model.setCharacterAt(lastEditedSlot, alt)
                                                } else {
                                                    model.replaceLastCharacter(alt)
                                                }
                                                candidateAlternatives = candidateAlternatives.filter { it != alt }
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.5.dp, LessonBorder),
                                        shadowElevation = 1.dp
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = alt,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // 6. Handwriting canvas card with TianZiGe grid
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .shadow(2.dp, RoundedCornerShape(20.dp))
                            .background(Color.White, RoundedCornerShape(20.dp))
                            .border(1.5.dp, LessonBorder, RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        TianZiGeGridCanvas(
                            modifier = Modifier.fillMaxSize(),
                            color = TianZiGeGrid,
                            strokeWidth = 1.2.dp
                        )

                        DrawingCanvas(
                            strokes = state.translationInk,
                            enabled = enabled && !recognizing && !showResultBanner,
                            onBeginStroke = {
                                drawing = true
                            },
                            onCompleteStroke = { stroke ->
                                drawing = false
                                if (stroke != null) {
                                    model.addTranslationStroke(stroke)
                                }
                            },
                            guideCharacter = null,
                            showGrid = false,
                            strokeColor = TextPrimary,
                            strokeWidthDp = 7f,
                            backgroundColor = Color.Transparent,
                            drawBorder = false,
                            modifier = Modifier.fillMaxSize()
                        )

                        // If recognizing, show indicator
                        if (recognizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                color = Primary,
                                strokeWidth = 3.dp
                            )
                        }

                        // Immediate commit button: if user finishes early and doesn't want to wait 1.1s
                        if (state.translationInk.isNotEmpty() && !drawing && !recognizing) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                                    .clickable {
                                        scope.launch { performRecognitionNow() }
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = Primary,
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Xong",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "✓",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 7. Action buttons: [ ↶ Hoàn tác ]   [ 🗑 Xóa nét ] (Button "Xóa chữ" removed!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TranslationActionButton(
                            text = stringResource(R.string.ink_undo),
                            icon = { UndoVectorIcon(tint = ToolbarTextColor) },
                            onClick = {
                                model.undoTranslationInk()
                            },
                            enabled = enabled && !recognizing && state.translationInk.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        )

                        TranslationActionButton(
                            text = stringResource(R.string.lesson_flow_translation_clear_strokes),
                            icon = { TrashVectorIcon(tint = ToolbarTextColor) },
                            onClick = {
                                model.clearTranslationInk()
                            },
                            enabled = enabled && !recognizing && state.translationInk.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 8. Mascot helper bubble
                    val hintText = if (selectedSlot < writtenCharacters.size) {
                        "Đang sửa ô chữ thứ ${selectedSlot + 1}. Vẽ chữ mới để thay thế nhé ✍️"
                    } else if (isFillInTheBlank) {
                        stringResource(R.string.lesson_flow_fill_blank_hint)
                    } else {
                        stringResource(R.string.lesson_flow_translation_mascot_hint)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MascotView(
                            expression = MascotExpression.IDLE,
                            animateIdle = true,
                            size = 58.dp,
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.5.dp, LessonBorder),
                            shadowElevation = 1.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = hintText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    // Hidden BasicTextField for instrumented test compatibility (maintains testTag)
                    BasicTextField(
                        value = state.translation,
                        onValueChange = model::editTranslation,
                        modifier = Modifier
                            .size(0.dp)
                            .testTag("lesson_translation")
                    )
                }
            }

            // 9. Bottom check button
            if (!showResultBanner) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    LessonPrimary3DButton(
                        text = stringResource(if (sentence == null) R.string.roadmap_continue else R.string.writing_check),
                        onClick = {
                            if (sentence == null) next() else handleCheck()
                        },
                        enabled = enabled && !recognizing && (sentence == null || state.translation.isNotBlank())
                    )
                }
            }
        }

        // 10. Slide-up Result Banner
        AnimatedVisibility(
            visible = showResultBanner,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(250)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200))
        ) {
            val isCorrect = normalizeChinese(state.translation) == normalizeChinese(target)
            ResultBanner(
                isCorrect = isCorrect,
                title = if (isCorrect) bannerTitle else stringResource(R.string.lesson_flow_incorrect),
                subtitle = if (isCorrect) {
                    if (isFillInTheBlank) stringResource(R.string.lesson_flow_fill_blank_correct) else "Dịch chuẩn lắm 👏"
                } else "Xem lại câu mẫu nhé",
                answerChip = if (!isCorrect) target else null,
                onPlayAudio = if (!isCorrect) { { speech.speak() } } else null,
                buttonText = stringResource(R.string.roadmap_continue),
                onButton = {
                    showResultBanner = false
                    next()
                },
                secondaryText = if (!isCorrect) "Thử lại" else null,
                onSecondary = if (!isCorrect) {
                    {
                        showResultBanner = false
                        model.editTranslation("")
                        model.clearTranslationInk()
                        candidateAlternatives = emptyList()
                        selectedSlot = 0
                    }
                } else null
            )
        }

        // 11. Settings Sheet
        if (showSettingsSheet) {
            LessonSettingsSheet(
                onKnownWord = {
                    showSettingsSheet = false
                    onKnownWord()
                },
                onLeaveLesson = {
                    showSettingsSheet = false
                    onLeaveLesson()
                },
                onDismiss = {
                    showSettingsSheet = false
                }
            )
        }
    }
}

@Composable
private fun TranslationActionButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, LessonBorder),
        shadowElevation = 0.5.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Box(modifier = Modifier.size(15.dp)) {
                    icon()
                }
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) ToolbarTextColor else ToolbarTextColor.copy(alpha = 0.4f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UndoVectorIcon(tint: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(w * 0.40f, h * 0.25f)
            lineTo(w * 0.15f, h * 0.50f)
            lineTo(w * 0.40f, h * 0.75f)
        }
        drawPath(path, tint, style = stroke)
        val arcPath = Path().apply {
            moveTo(w * 0.18f, h * 0.50f)
            cubicTo(
                w * 0.50f, h * 0.35f,
                w * 0.85f, h * 0.45f,
                w * 0.85f, h * 0.75f
            )
        }
        drawPath(arcPath, tint, style = stroke)
    }
}

@Composable
private fun TrashVectorIcon(tint: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Lid
        drawLine(tint, Offset(w * 0.20f, h * 0.25f), Offset(w * 0.80f, h * 0.25f), stroke.width, stroke.cap)
        drawLine(tint, Offset(w * 0.40f, h * 0.18f), Offset(w * 0.60f, h * 0.18f), stroke.width, stroke.cap)
        // Body
        val body = Path().apply {
            moveTo(w * 0.25f, h * 0.25f)
            lineTo(w * 0.30f, h * 0.85f)
            lineTo(w * 0.70f, h * 0.85f)
            lineTo(w * 0.75f, h * 0.25f)
        }
        drawPath(body, tint, style = stroke)
        // Internal bars
        drawLine(tint, Offset(w * 0.42f, h * 0.38f), Offset(w * 0.42f, h * 0.72f), stroke.width, stroke.cap)
        drawLine(tint, Offset(w * 0.58f, h * 0.38f), Offset(w * 0.58f, h * 0.72f), stroke.width, stroke.cap)
    }
}
