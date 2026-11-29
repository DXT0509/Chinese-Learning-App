package com.example.chineselearningapp.feature.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.designsystem.*
import com.example.chineselearningapp.feature.dictionary.handwriting.HandwritingPhase
import com.example.chineselearningapp.feature.roadmap.LessonPrimary3DButton
import com.example.chineselearningapp.feature.roadmap.TianZiGeGridCanvas

@Composable
internal fun ReviewHandwritingInput(
    model: ReviewHandwritingViewModel,
    attempt: String,
    count: Int?,
    enabled: Boolean,
    placeholder: String? = null,
    submitLabel: Int = R.string.srs_submit,
    showSubmitButton: Boolean = true,
    submit: (String) -> Unit
) {
    val ink by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(attempt, count) { model.open(attempt, count) }
    if (ink.attempt != attempt) {
        MiniProgressBar(progress = 0.5f, fillColor = Primary)
        return
    }
    val busy = ink.phase in setOf(HandwritingPhase.Preparing, HandwritingPhase.Downloading, HandwritingPhase.Recognizing)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (ink.capacityReached) {
            Text(
                text = stringResource(R.string.srs_ink_capacity),
                style = FontCaption.copy(color = DangerColor)
            )
        }

        // Multi-slot selector if more than 1 character (Roadmap 3D pill style)
        if (ink.slots.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ink.slots.forEachIndexed { index, slot ->
                    val isActive = index == ink.active
                    val isDrawn = slot.strokes.isNotEmpty()
                    val slotBorder = when {
                        isActive -> Primary
                        isDrawn -> PinyinBorder
                        else -> LessonBorder
                    }
                    val slotShadow = if (isActive) PrimaryDark else LessonShadow
                    val slotBg = if (isActive) PinyinBg else Color.White
                    Box(
                        modifier = Modifier.height(44.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(top = 3.dp)
                                .background(slotShadow, RoundedCornerShape(14.dp))
                        )
                        Box(
                            modifier = Modifier
                                .height(41.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(slotBg)
                                .border(2.dp, slotBorder, RoundedCornerShape(14.dp))
                                .clickable(enabled = enabled && !ink.drawing) { model.activate(index) }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ô ${index + 1} ${if (isDrawn) "✓" else "□"}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isActive) PrimaryDark else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (busy) {
            MiniProgressBar(progress = 0.8f, fillColor = Primary)
        }

        val statusText = when (ink.phase) {
            HandwritingPhase.Preparing -> stringResource(R.string.ink_preparing)
            HandwritingPhase.Downloading -> stringResource(R.string.ink_downloading)
            HandwritingPhase.Recognizing -> stringResource(R.string.ink_recognizing)
            HandwritingPhase.ModelError -> stringResource(R.string.ink_model_error)
            HandwritingPhase.RecognitionError -> stringResource(R.string.ink_recognition_error)
            HandwritingPhase.Empty -> stringResource(R.string.ink_empty)
            else -> null
        }
        statusText?.let {
            Text(
                text = it,
                style = FontCaption.copy(color = SubtitleCaptionColor)
            )
        }

        if (ink.phase == HandwritingPhase.ModelError) {
            SecondaryButton(
                text = stringResource(R.string.srs_retry),
                onClick = model::prepare,
                enabled = enabled
            )
        }

        ink.slots.getOrNull(ink.active)?.let { slot ->
            key(attempt, ink.active) {
                // Roadmap 3D Canvas Card with TianZiGe grid
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(245.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Bottom 3D shadow (5dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .offset(y = 5.dp)
                            .background(LessonShadow, RoundedCornerShape(22.dp))
                    )
                    // White card body
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .background(Color.White, RoundedCornerShape(22.dp))
                            .border(2.dp, LessonBorder, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        TianZiGeGridCanvas(
                            modifier = Modifier.fillMaxSize(),
                            inset = 10.dp,
                            cornerRadius = 14.dp,
                            color = DemoGridColor
                        )
                        if (!placeholder.isNullOrBlank()) {
                            Text(
                                text = placeholder,
                                fontSize = 112.sp,
                                color = TextPrimary.copy(alpha = 0.12f),
                                textAlign = TextAlign.Center
                            )
                        }
                        DrawingGridCanvas(
                            strokes = slot.strokes,
                            enabled = enabled && !busy && ink.phase != HandwritingPhase.ModelError,
                            onBegin = model::begin,
                            onComplete = model::end,
                            preserveInterrupted = true,
                            showGrid = false,
                            strokeColor = Color(0xFF1A1A18),
                            strokeWidthDp = 7f
                        )
                    }
                }
            }

            // Roadmap Toolbar: 2 pill buttons (Hoàn tác, Xóa hết)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReviewToolbarButton(
                    text = "Hoàn tác",
                    icon = { ReviewUndoIcon(tint = ToolbarTextColor) },
                    onClick = model::undo,
                    enabled = enabled && !busy && !ink.drawing && slot.strokes.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
                ReviewToolbarButton(
                    text = "Xóa hết",
                    icon = { ReviewTrashIcon(tint = ToolbarTextColor) },
                    onClick = model::clear,
                    enabled = enabled && !busy && !ink.drawing && slot.strokes.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (showSubmitButton && ink.allSlotsDrawn) {
            LessonPrimary3DButton(
                text = stringResource(submitLabel),
                onClick = { model.recognizeAndSubmit { word, _ -> submit(word) } },
                enabled = enabled && !ink.drawing && !busy && ink.allSlotsDrawn
            )
        }
    }
}

@Composable
private fun ReviewToolbarButton(
    text: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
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
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(modifier = Modifier.size(15.dp)) {
                icon()
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) ToolbarTextColor else ToolbarTextColor.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun ReviewUndoIcon(tint: Color) {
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
private fun ReviewTrashIcon(tint: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(w * 0.20f, h * 0.25f), Offset(w * 0.80f, h * 0.25f), stroke.width, stroke.cap)
        drawLine(tint, Offset(w * 0.40f, h * 0.18f), Offset(w * 0.60f, h * 0.18f), stroke.width, stroke.cap)
        val body = Path().apply {
            moveTo(w * 0.25f, h * 0.25f)
            lineTo(w * 0.30f, h * 0.85f)
            lineTo(w * 0.70f, h * 0.85f)
            lineTo(w * 0.75f, h * 0.25f)
        }
        drawPath(body, tint, style = stroke)
        drawLine(tint, Offset(w * 0.42f, h * 0.38f), Offset(w * 0.42f, h * 0.72f), stroke.width, stroke.cap)
        drawLine(tint, Offset(w * 0.58f, h * 0.38f), Offset(w * 0.58f, h * 0.72f), stroke.width, stroke.cap)
    }
}
