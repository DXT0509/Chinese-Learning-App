package com.example.chineselearningapp.feature.roadmap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.GoldFace
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.PrimaryShadow
import com.example.chineselearningapp.core.designsystem.UnitLockedGradientEnd
import com.example.chineselearningapp.core.designsystem.UnitLockedGradientStart
import com.example.chineselearningapp.core.designsystem.UnitLockedShadow
import com.example.chineselearningapp.domain.model.Roadmap
import com.example.chineselearningapp.domain.model.RoadmapNode

internal data class RoadmapUnit(
    val sectionId: String,
    val tag: String,
    val title: String,
    val nodes: List<RoadmapNode>,
    val doneCount: Int,
    val totalCount: Int,
    val isUnlocked: Boolean
)

// TODO: Sửa dữ liệu nguồn để luôn cung cấp unitTitle riêng, không kèm danh sách chữ trong ngoặc
internal fun resolveUnitTitle(unitTitle: String?, fallbackTitle: String): String {
    val raw = unitTitle?.takeIf { it.isNotBlank() } ?: fallbackTitle
    return raw
        .replace(Regex("""^HSK\s*\d+\s*[—–-]\s*""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s*\([^)]*\)\s*$"""), "")
        .trim()
        .ifEmpty { raw }
}

internal fun formatSectionTag(section: String): String {
    val match = Regex("""^hsk-(\d+)$""", RegexOption.IGNORE_CASE).matchEntire(section.trim())
    return if (match != null) "HSK ${match.groupValues[1]}" else section.uppercase()
}

internal fun buildRoadmapUnits(
    nodes: List<RoadmapNode>,
    currentPosition: Int?,
    roadmap: Roadmap?
): List<RoadmapUnit> {
    if (nodes.isEmpty()) return emptyList()

    val groups = mutableListOf<Pair<String, MutableList<RoadmapNode>>>()
    for (node in nodes) {
        val last = groups.lastOrNull()
        if (last != null && last.first == node.section) {
            last.second.add(node)
        } else {
            groups.add(node.section to mutableListOf(node))
        }
    }

    return groups.mapIndexed { index, (section, sectionNodes) ->
        val tag = formatSectionTag(section)
        val title = if (index == 0 && roadmap != null) {
            resolveUnitTitle(roadmap.unitTitle, roadmap.title)
        } else {
            tag
        }
        val doneCount = sectionNodes.count { it.isPassed }
        val isUnlocked = sectionNodes.any { it.canOpen || it.position == currentPosition }
        RoadmapUnit(
            sectionId = section,
            tag = tag,
            title = title,
            nodes = sectionNodes,
            doneCount = doneCount,
            totalCount = sectionNodes.size,
            isUnlocked = isUnlocked
        )
    }
}

/**
 * Sticky UnitBanner pinned at the top of the Roadmap screen.
 */
@Composable
internal fun UnitBanner(
    unit: RoadmapUnit,
    modifier: Modifier = Modifier
) {
    val slidePx = with(LocalDensity.current) { 12.dp.roundToPx() }
    val shape = RoundedCornerShape(20.dp)
    val gradient = Brush.horizontalGradient(listOf(Primary, PrimaryDark))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 5.dp)
            .height(IntrinsicSize.Min)
    ) {
        // Bottom 3D shadow plate (5dp #0a3d24)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .offset(y = 5.dp)
                .background(color = PrimaryShadow, shape = shape)
        )
        // Main gradient card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(brush = gradient, shape = shape)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            AnimatedContent(
                targetState = unit,
                contentKey = { it.sectionId },
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInVertically(tween(250)) { slidePx }) togetherWith
                        (fadeOut(tween(250)) + slideOutVertically(tween(250)) { -slidePx })
                },
                label = "UnitBannerContent"
            ) { currentUnit ->
                UnlockedUnitRow(
                    tag = currentUnit.tag,
                    title = currentUnit.title,
                    done = currentUnit.doneCount,
                    total = currentUnit.totalCount,
                    titleFontSizeSp = 20
                )
            }
        }
    }
}

/**
 * Non-sticky UnitDivider inside the LazyColumn path.
 */
@Composable
internal fun UnitDivider(
    unit: RoadmapUnit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    val gradient = if (unit.isUnlocked) {
        Brush.horizontalGradient(listOf(Primary, PrimaryDark))
    } else {
        Brush.horizontalGradient(listOf(UnitLockedGradientStart, UnitLockedGradientEnd))
    }
    val shadowColor = if (unit.isUnlocked) PrimaryShadow else UnitLockedShadow

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 14.dp)
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .offset(y = 5.dp)
                .background(color = shadowColor, shape = shape)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(brush = gradient, shape = shape)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (unit.isUnlocked) {
                UnlockedUnitRow(
                    tag = unit.tag,
                    title = unit.title,
                    done = unit.doneCount,
                    total = unit.totalCount,
                    titleFontSizeSp = 20
                )
            } else {
                LockedUnitRow(
                    tag = unit.tag,
                    title = unit.title
                )
            }
        }
    }
}

@Composable
private fun UnlockedUnitRow(
    tag: String,
    title: String,
    done: Int,
    total: Int,
    titleFontSizeSp: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            UnitTagChip(
                text = tag,
                backgroundColor = Color.White.copy(alpha = 0.2f)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = titleFontSizeSp.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        UnitProgressRing(done = done, total = total)
    }
}

@Composable
private fun LockedUnitRow(
    tag: String,
    title: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            UnitTagChip(
                text = tag,
                backgroundColor = Color.Black.copy(alpha = 0.14f)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        UnitLockedPadlockIcon(modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun UnitTagChip(
    text: String,
    backgroundColor: Color
) {
    Box(
        modifier = Modifier
            .background(color = backgroundColor, shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.08.em
            )
        )
    }
}

@Composable
private fun UnitProgressRing(
    done: Int,
    total: Int,
    modifier: Modifier = Modifier
) {
    val targetProgress = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 600),
        label = "UnitProgressSweep"
    )

    Box(
        modifier = modifier.size(52.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(52.dp)) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )

            // Progress arc starting from 12 o'clock (-90f)
            if (animatedProgress > 0f) {
                drawArc(
                    color = GoldFace,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "$done/$total",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun UnitLockedPadlockIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shacklePath = Path().apply {
            moveTo(w * 0.30f, h * 0.45f)
            lineTo(w * 0.30f, h * 0.28f)
            arcTo(
                rect = Rect(w * 0.30f, h * 0.12f, w * 0.70f, h * 0.44f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(w * 0.70f, h * 0.45f)
        }
        drawPath(
            path = shacklePath,
            color = Color.White,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.18f, h * 0.44f),
            size = Size(w * 0.64f, h * 0.44f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
    }
}
