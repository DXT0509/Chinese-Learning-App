package com.example.chineselearningapp.feature.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.core.designsystem.FlameCoreColor
import com.example.chineselearningapp.core.designsystem.FlameGradientEnd
import com.example.chineselearningapp.core.designsystem.FlameGradientStart
import com.example.chineselearningapp.core.designsystem.GoldFace
import com.example.chineselearningapp.core.designsystem.GoldRing
import com.example.chineselearningapp.core.designsystem.GoldSymbol
import com.example.chineselearningapp.core.designsystem.LessonBorder
import com.example.chineselearningapp.core.designsystem.LessonShadow
import com.example.chineselearningapp.core.designsystem.Primary
import com.example.chineselearningapp.core.designsystem.PrimaryDark
import com.example.chineselearningapp.core.designsystem.ShieldGradientStart
import com.example.chineselearningapp.core.designsystem.Surface2

internal fun formatVietnameseNumber(value: Int): String {
    val str = value.toString()
    if (str.length <= 3) return str
    val sb = StringBuilder()
    var count = 0
    for (i in str.length - 1 downTo 0) {
        sb.append(str[i])
        count++
        if (count % 3 == 0 && i != 0 && str[i - 1] != '-') {
            sb.append('.')
        }
    }
    return sb.reverse().toString()
}

@Composable
internal fun HomeTactileCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Surface2,
    borderColor: Color = LessonBorder,
    shadowColor: Color = LessonShadow,
    cornerRadius: Dp = 20.dp,
    shadowHeight: Dp = 4.dp,
    borderWidth: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(modifier = modifier.padding(bottom = shadowHeight)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = shadowHeight)
                .background(shadowColor, shape)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(backgroundColor, shape)
                .border(borderWidth, borderColor, shape),
            content = content,
        )
    }
}

@Composable
internal fun HomeTactileButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backgroundBrush: Brush,
    shadowColor: Color,
    cornerRadius: Dp = 16.dp,
    shadowHeight: Dp = 5.dp,
    pressSink: Dp = 4.dp,
    minHeight: Dp = 46.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val animatedOffset by animateDpAsState(
        targetValue = if (enabled && isPressed) pressSink else 0.dp,
        label = "ButtonPressOffset",
    )

    Box(modifier = modifier.padding(bottom = shadowHeight)) {
        if (shadowHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = shadowHeight)
                    .background(shadowColor, shape)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .offset(y = animatedOffset)
                .clip(shape)
                .background(backgroundBrush, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Composable
internal fun FlameIcon(
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outerPath = Path().apply {
            moveTo(w * 0.52f, h * 0.06f)
            cubicTo(w * 0.72f, h * 0.28f, w * 0.88f, h * 0.44f, w * 0.84f, h * 0.66f)
            cubicTo(w * 0.80f, h * 0.86f, w * 0.66f, h * 0.95f, w * 0.50f, h * 0.95f)
            cubicTo(w * 0.30f, h * 0.95f, w * 0.16f, h * 0.83f, w * 0.16f, h * 0.63f)
            cubicTo(w * 0.16f, h * 0.46f, w * 0.28f, h * 0.36f, w * 0.32f, h * 0.24f)
            cubicTo(w * 0.36f, h * 0.34f, w * 0.42f, h * 0.38f, w * 0.44f, h * 0.28f)
            cubicTo(w * 0.46f, h * 0.18f, w * 0.49f, h * 0.12f, w * 0.52f, h * 0.06f)
            close()
        }
        val outerBrush = if (active) {
            Brush.verticalGradient(listOf(FlameGradientStart, FlameGradientEnd))
        } else {
            val muted = Color(0xFFB8B3AA)
            Brush.verticalGradient(listOf(muted, Color(0xFF9C968D)))
        }
        drawPath(outerPath, brush = outerBrush, style = Fill)

        val corePath = Path().apply {
            moveTo(w * 0.50f, h * 0.44f)
            cubicTo(w * 0.64f, h * 0.56f, w * 0.68f, h * 0.70f, w * 0.62f, h * 0.82f)
            cubicTo(w * 0.58f, h * 0.89f, w * 0.44f, h * 0.90f, w * 0.38f, h * 0.82f)
            cubicTo(w * 0.32f, h * 0.72f, w * 0.38f, h * 0.55f, w * 0.50f, h * 0.44f)
            close()
        }
        drawPath(
            corePath,
            color = if (active) FlameCoreColor else Color(0xFFD5D1C9),
            style = Fill,
        )
    }
}

@Composable
internal fun CoinIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    alpha: Float = 1f,
) {
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            // Outer ring
            drawCircle(color = GoldRing, radius = r, center = center)
            // Inner face
            drawCircle(color = GoldFace, radius = r * 0.78f, center = center)
            // White highlight arc on top-left
            drawArc(
                color = Color.White.copy(alpha = 0.65f),
                startAngle = 200f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.62f, center.y - r * 0.62f),
                size = Size(r * 1.24f, r * 1.24f),
                style = Stroke(width = (r * 0.16f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
            )
        }
        Text(
            text = "$",
            color = GoldSymbol,
            fontSize = (size.value * 0.54f).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (size.value * 0.6f).sp,
        )
    }
}

@Composable
internal fun ShieldLevelBadge(
    level: Int,
    modifier: Modifier = Modifier,
    width: Dp = 46.dp,
    height: Dp = 50.dp,
    fontSizeSp: Float = (height.value * 0.40f),
    strokeWidth: Dp = if (width <= 26.dp) 1.5.dp else 2.5.dp,
) {
    Box(
        modifier = modifier.size(width = width, height = height),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val shieldPath = Path().apply {
                moveTo(w * 0.50f, h * 0.04f)
                lineTo(w * 0.92f, h * 0.18f)
                lineTo(w * 0.90f, h * 0.54f)
                cubicTo(w * 0.88f, h * 0.76f, w * 0.68f, h * 0.90f, w * 0.50f, h * 0.96f)
                cubicTo(w * 0.32f, h * 0.90f, w * 0.12f, h * 0.76f, w * 0.10f, h * 0.54f)
                lineTo(w * 0.08f, h * 0.18f)
                close()
            }
            drawPath(
                path = shieldPath,
                brush = Brush.verticalGradient(listOf(ShieldGradientStart, Primary)),
                style = Fill,
            )
            // Left highlight streak
            val shinePath = Path().apply {
                moveTo(w * 0.20f, h * 0.25f)
                lineTo(w * 0.34f, h * 0.20f)
                lineTo(w * 0.32f, h * 0.64f)
                lineTo(w * 0.20f, h * 0.56f)
                close()
            }
            drawPath(
                path = shinePath,
                color = Color.White.copy(alpha = 0.35f),
                style = Fill,
            )
            drawPath(
                path = shieldPath,
                color = PrimaryDark,
                style = Stroke(width = strokeWidth.toPx(), join = StrokeJoin.Round),
            )
        }
        Text(
            text = level.toString(),
            style = TextStyle(
                color = Color.White,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Medium,
                shadow = Shadow(
                    color = Color(0x55000000),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 3f,
                ),
            ),
        )
    }
}

@Composable
internal fun AlarmClockIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val center = Offset(w * 0.5f, h * 0.54f)
        val r = w * 0.34f
        drawCircle(color = tint, radius = r, center = center, style = stroke)
        // Hands
        drawLine(tint, start = center, end = Offset(center.x, center.y - r * 0.55f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, start = center, end = Offset(center.x + r * 0.45f, center.y + r * 0.15f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        // Top bells
        drawLine(tint, start = Offset(w * 0.18f, h * 0.24f), end = Offset(w * 0.30f, h * 0.14f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, start = Offset(w * 0.82f, h * 0.24f), end = Offset(w * 0.70f, h * 0.14f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        // Legs
        drawLine(tint, start = Offset(w * 0.26f, h * 0.84f), end = Offset(w * 0.20f, h * 0.92f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, start = Offset(w * 0.74f, h * 0.84f), end = Offset(w * 0.80f, h * 0.92f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
internal fun CheckMarkIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.20f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.82f, h * 0.28f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
internal fun MissedCrossIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = 2.dp.toPx()
        drawLine(tint, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), strokeWidth, StrokeCap.Round)
    }
}

@Composable
internal fun DashedRoundedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val px = strokeWidth.toPx()
        val r = cornerRadius.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(px / 2f, px / 2f),
            size = Size(size.width - px, size.height - px),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(
                width = px,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            ),
        )
    }
}
