package com.example.chineselearningapp.feature.roadmap

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.MascotBubble
import com.example.chineselearningapp.core.designsystem.MeaningLabel
import com.example.chineselearningapp.core.designsystem.PinyinBg
import com.example.chineselearningapp.core.designsystem.PinyinBorder
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.PrimaryShadow
import com.example.chineselearningapp.core.designsystem.ScreenGradientMid
import com.example.chineselearningapp.core.designsystem.ScreenGradientTop
import com.example.chineselearningapp.core.designsystem.StructureChipBg
import com.example.chineselearningapp.core.designsystem.StructureChipBorder
import com.example.chineselearningapp.core.designsystem.StructureChipText
import com.example.chineselearningapp.core.designsystem.SubtleMutedText
import com.example.chineselearningapp.core.designsystem.TextPrimary
import com.example.chineselearningapp.core.designsystem.ToolbarTextColor
import com.example.chineselearningapp.domain.review.ExerciseType
import com.example.chineselearningapp.domain.review.ReviewNodeConfig
import com.example.chineselearningapp.domain.review.ReviewPlan
import com.example.chineselearningapp.domain.review.ReviewWord

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewIntroScreen(
    plan: ReviewPlan,
    isReplay: Boolean,
    onStart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val scrollState = rememberScrollState()
    val totalWords = plan.words.size
    val newWordsCount = remember(plan.words) { plan.words.count { it.isNew } }
    val oldWordsCount = totalWords - newWordsCount
    val exerciseLabels = remember(plan.steps) {
        plan.steps
            .filter { !it.isRetry }
            .map { it.type }
            .distinct()
            .map { exerciseTypeLabel(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ScreenGradientTop, ScreenGradientMid, Color.White)
                )
            )
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Back chunky + "Ôn tập nhóm"
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Lesson3DIconButton(
                    onClick = onBack,
                    enabled = true
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val stroke = Stroke(
                            width = 2.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val path = Path().apply {
                            moveTo(size.width * 0.65f, size.height * 0.15f)
                            lineTo(size.width * 0.25f, size.height * 0.5f)
                            lineTo(size.width * 0.65f, size.height * 0.85f)
                        }
                        drawPath(path, color = Primary, style = stroke)
                    }
                }
                Text(
                    text = "Ôn tập nhóm",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Spacer(modifier = Modifier.height(14.dp))

                // Hero card with 5dp bottom shadow
                ReviewHeroCard(
                    totalWords = totalWords,
                    newWordsCount = newWordsCount,
                    oldWordsCount = oldWordsCount,
                    isReplay = isReplay
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Group label: CÁC TỪ TRONG PHIÊN NÀY
                Text(
                    text = "CÁC TỪ TRONG PHIÊN NÀY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.08.em,
                    color = MeaningLabel
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 4-column grid, 8dp gap
                val rows = remember(plan.words) { plan.words.chunked(4) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rows.forEach { rowWords ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowWords.forEach { reviewWord ->
                                ReviewWordGridTile(
                                    reviewWord = reviewWord,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowWords.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Label: BÀI TẬP GỒM
                Text(
                    text = "BÀI TẬP GỒM",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.08.em,
                    color = MeaningLabel
                )

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    exerciseLabels.forEach { label ->
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .border(1.5.dp, LessonBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = ToolbarTextColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Phiên ôn này cập nhật mức thành thạo và lịch ôn tập của bạn. Từ làm sai sẽ được hỏi lại ở cuối.",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = SubtleMutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.weight(1f, fill = true))
                Spacer(modifier = Modifier.height(16.dp))

                MascotBubble(
                    message = "Ôn cả từ cũ lẫn từ mới để nhớ lâu hơn nhé! 💪",
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
            }

            Box(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                LessonPrimary3DButton(
                    text = "Bắt đầu ôn tập",
                    onClick = onStart
                )
            }
        }
    }
}

@Composable
private fun ReviewHeroCard(
    totalWords: Int,
    newWordsCount: Int,
    oldWordsCount: Int,
    isReplay: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Bottom 3D shadow 5dp #0a3d24
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 5.dp)
                .background(PrimaryShadow, RoundedCornerShape(22.dp))
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Primary, PrimaryDark)
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top-right XP / Replay chip
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isReplay) "Luyện lại · không cộng XP" else "⚡ tối đa ${ReviewNodeConfig.baseXp} XP",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "PHIÊN ÔN TẬP",
                    fontSize = 10.sp,
                    letterSpacing = 0.08.em,
                    color = Color.White.copy(alpha = 0.75f)
                )
                Text(
                    text = "$totalWords từ",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = "$newWordsCount từ mới học · $oldWordsCount từ cũ cần nhớ lại",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun ReviewWordGridTile(
    reviewWord: ReviewWord,
    modifier: Modifier = Modifier
) {
    val hanzi = reviewWord.word.simplified
    val isNew = reviewWord.isNew
    val bgColor = if (isNew) StructureChipBg else PinyinBg
    val borderColor = if (isNew) StructureChipBorder else PinyinBorder
    val fontSize = if (hanzi.length >= 3) 20.sp else 28.sp

    Box(
        modifier = modifier.height(65.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        // Bottom 3dp shadow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = 3.dp)
                .height(62.dp)
                .background(borderColor, RoundedCornerShape(16.dp))
        )

        // Tile surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .background(bgColor, RoundedCornerShape(16.dp))
                .border(2.dp, borderColor, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = hanzi,
                fontSize = fontSize,
                fontFamily = FontFamily.Serif,
                color = TextPrimary,
                maxLines = 1
            )
        }

        // "MỚI" badge straddling the top edge
        if (isNew) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-6).dp)
                    .background(StructureChipText, RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "MỚI",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.05.em,
                    color = Color.White
                )
            }
        }
    }
}

internal fun exerciseTypeLabel(type: ExerciseType): String = when (type) {
    ExerciseType.LISTENING_CHOICE -> "Nghe"
    ExerciseType.MEANING_CHOICE -> "Chọn nghĩa"
    ExerciseType.MATCH_PAIRS -> "Ghép cặp"
    ExerciseType.PINYIN_INPUT -> "Gõ Pinyin"
    ExerciseType.TONE_CHOICE -> "Thanh điệu"
    ExerciseType.WRITING_MEMORY -> "Viết"
    ExerciseType.PRONUNCIATION -> "Nói"
    ExerciseType.FILL_BLANK -> "Điền từ"
    ExerciseType.SENTENCE_ORDER -> "Xếp câu"
}
