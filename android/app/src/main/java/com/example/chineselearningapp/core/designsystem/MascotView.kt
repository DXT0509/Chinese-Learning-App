package com.example.chineselearningapp.core.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.domain.model.MascotCharacter
import com.example.chineselearningapp.domain.model.MascotExpression

val LocalMascot = staticCompositionLocalOf { MascotCharacter.TIGER }

data class MascotMetadata(
    val character: MascotCharacter,
    val displayName: String,
    val avatarBackground: Color,
    val pickerSpeech: String,
)

private val MascotMetadataMap = mapOf(
    MascotCharacter.TIGER to MascotMetadata(
        character = MascotCharacter.TIGER,
        displayName = "Hổ",
        avatarBackground = Color(0xFFFFF0D6),
        pickerSpeech = "Gầm! Mình sẽ đồng hành cùng bạn!",
    ),
    MascotCharacter.CROCODILE to MascotMetadata(
        character = MascotCharacter.CROCODILE,
        displayName = "Cá sấu",
        avatarBackground = Color(0xFFE1F6D6),
        pickerSpeech = "Cạp cạp! Cùng học thôi nào!",
    ),
    MascotCharacter.PANDA to MascotMetadata(
        character = MascotCharacter.PANDA,
        displayName = "Gấu trúc",
        avatarBackground = Color(0xFFEBEBEB),
        pickerSpeech = "Mình sẽ học chăm cùng bạn nhé!",
    ),
    MascotCharacter.RABBIT to MascotMetadata(
        character = MascotCharacter.RABBIT,
        displayName = "Thỏ",
        avatarBackground = Color(0xFFF0E8FD),
        pickerSpeech = "Nhảy nhảy! Cùng tiến bộ mỗi ngày!",
    ),
)

fun mascotMetadata(character: MascotCharacter): MascotMetadata =
    MascotMetadataMap.getValue(character)

// Virtual coordinate space: 54 x 66 (extended upward to y = -10 for rabbit ears)
private const val VW = 54f
private const val VH = 66f

private data class MascotPalette(
    val body: Color,
    val bodyBorder: Color?,
    val limb: Color,
    val pawPad: Color,
    val belly: Color,
    val accent: Color,
    val head: Color,
    val eyeColor: Color,
    val mouthColor: Color,
)

private val TigerPalette = MascotPalette(
    body = Color(0xFFF5A623),
    bodyBorder = null,
    limb = Color(0xFFF5A623),
    pawPad = Color(0xFFC47A1A),
    belly = Color(0xFFFCE8C0),
    accent = Color(0xFFC47A1A),
    head = Color(0xFFF5A623),
    eyeColor = Color(0xFF1A1A18),
    mouthColor = Color(0xFF8B4513),
)

private val CrocodilePalette = MascotPalette(
    body = Color(0xFF6FCF4A),
    bodyBorder = null,
    limb = Color(0xFF5CBF3C),
    pawPad = Color(0xFF3F9A2C),
    belly = Color(0xFFF6F0C4),
    accent = Color(0xFF3F9A2C),
    head = Color(0xFF6FCF4A),
    eyeColor = Color(0xFF1A1A18),
    mouthColor = Color(0xFF2B6E1D),
)

private val PandaPalette = MascotPalette(
    body = Color(0xFFFFFFFF),
    bodyBorder = Color(0xFFE4E4E4),
    limb = Color(0xFF2B2B2B),
    pawPad = Color(0xFF555555),
    belly = Color(0xFFFFFFFF),
    accent = Color(0xFF2B2B2B),
    head = Color(0xFFFFFFFF),
    eyeColor = Color(0xFF1A1A18),
    mouthColor = Color(0xFF2B2B2B),
)

private val RabbitPalette = MascotPalette(
    body = Color(0xFFE3D4FB),
    bodyBorder = null,
    limb = Color(0xFFD3BDF5),
    pawPad = Color(0xFFF9B8D4),
    belly = Color(0xFFFFFFFF),
    accent = Color(0xFFF9B8D4),
    head = Color(0xFFE3D4FB),
    eyeColor = Color(0xFF1A1A18),
    mouthColor = Color(0xFF7B5EA7),
)

private fun paletteFor(character: MascotCharacter): MascotPalette = when (character) {
    MascotCharacter.TIGER -> TigerPalette
    MascotCharacter.CROCODILE -> CrocodilePalette
    MascotCharacter.PANDA -> PandaPalette
    MascotCharacter.RABBIT -> RabbitPalette
}

/** Pre-built cached Paths in 54x66 virtual coordinates to avoid per-frame allocations. */
private object MascotPathCache {
    val tigerTail = Path().apply {
        moveTo(VW * 0.22f, VH * 0.78f)
        cubicTo(VW * 0.02f, VH * 0.82f, 0f, VH * 0.60f, VW * 0.08f, VH * 0.52f)
    }
    val crocTail = Path().apply {
        moveTo(VW * 0.22f, VH * 0.80f)
        cubicTo(VW * 0.00f, VH * 0.86f, -VW * 0.04f, VH * 0.58f, VW * 0.10f, VH * 0.44f)
        cubicTo(VW * 0.04f, VH * 0.58f, VW * 0.09f, VH * 0.72f, VW * 0.24f, VH * 0.72f)
        close()
    }
    val tigerLeftEarOuter = Path().apply {
        moveTo(VW * 0.16f, VH * 0.24f)
        lineTo(VW * 0.22f, VH * 0.05f)
        lineTo(VW * 0.38f, VH * 0.18f)
        close()
    }
    val tigerLeftEarInner = Path().apply {
        moveTo(VW * 0.20f, VH * 0.21f)
        lineTo(VW * 0.24f, VH * 0.09f)
        lineTo(VW * 0.34f, VH * 0.18f)
        close()
    }
    val tigerRightEarOuter = Path().apply {
        moveTo(VW * 0.62f, VH * 0.18f)
        lineTo(VW * 0.78f, VH * 0.05f)
        lineTo(VW * 0.84f, VH * 0.24f)
        close()
    }
    val tigerRightEarInner = Path().apply {
        moveTo(VW * 0.66f, VH * 0.18f)
        lineTo(VW * 0.76f, VH * 0.09f)
        lineTo(VW * 0.80f, VH * 0.21f)
        close()
    }
    val tigerLeftBodyStripe = Path().apply {
        moveTo(VW * 0.16f, VH * 0.60f)
        quadraticTo(VW * 0.24f, VH * 0.61f, VW * 0.28f, VH * 0.63f)
    }
    val tigerRightBodyStripe = Path().apply {
        moveTo(VW * 0.84f, VH * 0.60f)
        quadraticTo(VW * 0.76f, VH * 0.61f, VW * 0.72f, VH * 0.63f)
    }
    val crocLeftSpikes = listOf(
        Path().apply {
            moveTo(VW * 0.14f, VH * 0.56f)
            lineTo(VW * 0.06f, VH * 0.58f)
            lineTo(VW * 0.13f, VH * 0.62f)
            close()
        },
        Path().apply {
            moveTo(VW * 0.12f, VH * 0.65f)
            lineTo(VW * 0.04f, VH * 0.67f)
            lineTo(VW * 0.12f, VH * 0.71f)
            close()
        },
    )
    val crocRightSpikes = listOf(
        Path().apply {
            moveTo(VW * 0.86f, VH * 0.56f)
            lineTo(VW * 0.94f, VH * 0.58f)
            lineTo(VW * 0.87f, VH * 0.62f)
            close()
        },
        Path().apply {
            moveTo(VW * 0.88f, VH * 0.65f)
            lineTo(VW * 0.96f, VH * 0.67f)
            lineTo(VW * 0.88f, VH * 0.71f)
            close()
        },
    )
    val rabbitNose = Path().apply {
        moveTo(VW * 0.46f, VH * 0.375f)
        lineTo(VW * 0.54f, VH * 0.375f)
        lineTo(VW * 0.50f, VH * 0.42f)
        close()
    }
    val leftEyeHappy = Path().apply {
        moveTo(VW * 0.26f, VH * 0.35f)
        quadraticTo(VW * 0.34f, VH * 0.27f, VW * 0.42f, VH * 0.35f)
    }
    val rightEyeHappy = Path().apply {
        moveTo(VW * 0.58f, VH * 0.35f)
        quadraticTo(VW * 0.66f, VH * 0.27f, VW * 0.74f, VH * 0.35f)
    }
    val sadTear = Path().apply {
        moveTo(VW * 0.76f, VH * 0.37f)
        cubicTo(VW * 0.79f, VH * 0.41f, VW * 0.81f, VH * 0.44f, VW * 0.77f, VH * 0.46f)
        cubicTo(VW * 0.73f, VH * 0.46f, VW * 0.74f, VH * 0.41f, VW * 0.76f, VH * 0.37f)
        close()
    }
    val openMouth = Path().apply {
        moveTo(VW * 0.43f, VH * 0.43f)
        quadraticTo(VW * 0.50f, VH * 0.45f, VW * 0.57f, VH * 0.43f)
        quadraticTo(VW * 0.50f, VH * 0.53f, VW * 0.43f, VH * 0.43f)
        close()
    }
    val tongue = Path().apply {
        moveTo(VW * 0.46f, VH * 0.48f)
        quadraticTo(VW * 0.50f, VH * 0.46f, VW * 0.54f, VH * 0.48f)
        quadraticTo(VW * 0.50f, VH * 0.53f, VW * 0.46f, VH * 0.48f)
        close()
    }
    val sadMouth = Path().apply {
        moveTo(VW * 0.43f, VH * 0.47f)
        quadraticTo(VW * 0.50f, VH * 0.43f, VW * 0.57f, VH * 0.47f)
    }
    val gentleSmile = Path().apply {
        moveTo(VW * 0.43f, VH * 0.44f)
        quadraticTo(VW * 0.50f, VH * 0.48f, VW * 0.57f, VH * 0.44f)
    }
    val wMouth = Path().apply {
        moveTo(VW * 0.43f, VH * 0.44f)
        quadraticTo(VW * 0.465f, VH * 0.475f, VW * 0.50f, VH * 0.445f)
        quadraticTo(VW * 0.535f, VH * 0.475f, VW * 0.57f, VH * 0.44f)
    }
}

@Composable
fun MascotView(
    character: MascotCharacter = LocalMascot.current,
    expression: MascotExpression = MascotExpression.IDLE,
    size: Dp = 66.dp,
    modifier: Modifier = Modifier,
    animateIdle: Boolean = expression == MascotExpression.IDLE,
) {
    val width = size * (VW / VH)
    val infiniteTransition = rememberInfiniteTransition(label = "MascotIdle")
    val idleRotation by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "MascotRotation",
    )
    val idleTranslateY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "MascotTranslateY",
    )
    val rotation = if (animateIdle) idleRotation else 0f
    val translateY = if (animateIdle) idleTranslateY else 0f

    Canvas(
        modifier = modifier
            .size(width = width, height = size)
            .graphicsLayer {
                rotationZ = rotation
                translationY = translateY.dp.toPx()
            },
    ) {
        val sx = this.size.width / VW
        val sy = this.size.height / VH
        scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
            drawMascot(character, expression)
        }
    }
}

private fun DrawScope.drawMascot(character: MascotCharacter, expression: MascotExpression) {
    val palette = paletteFor(character)

    // 1. Tail
    when (character) {
        MascotCharacter.TIGER -> {
            drawPath(
                path = MascotPathCache.tigerTail,
                color = palette.body,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round),
            )
            drawCircle(
                color = palette.accent,
                radius = 2f,
                center = Offset(VW * 0.08f, VH * 0.52f),
            )
        }
        MascotCharacter.CROCODILE -> {
            drawPath(MascotPathCache.crocTail, color = palette.limb, style = Fill)
        }
        MascotCharacter.RABBIT -> {
            drawCircle(
                color = Color.White,
                radius = 5.2f,
                center = Offset(VW * 0.14f, VH * 0.77f),
            )
        }
        MascotCharacter.PANDA -> Unit
    }

    // 2. Ears (behind head)
    when (character) {
        MascotCharacter.TIGER -> {
            drawPath(MascotPathCache.tigerLeftEarOuter, palette.body, style = Fill)
            drawPath(MascotPathCache.tigerLeftEarInner, Color(0xFFF9C0B0), style = Fill)
            drawPath(MascotPathCache.tigerRightEarOuter, palette.body, style = Fill)
            drawPath(MascotPathCache.tigerRightEarInner, Color(0xFFF9C0B0), style = Fill)
        }
        MascotCharacter.PANDA -> {
            drawCircle(color = palette.limb, radius = 8.5f, center = Offset(VW * 0.20f, VH * 0.14f))
            drawCircle(color = palette.limb, radius = 8.5f, center = Offset(VW * 0.80f, VH * 0.14f))
        }
        MascotCharacter.RABBIT -> {
            rotate(degrees = -8f, pivot = Offset(VW * 0.30f, VH * 0.16f)) {
                drawOval(
                    color = palette.body,
                    topLeft = Offset(VW * 0.21f, -10f),
                    size = Size(10f, 24f),
                )
                drawOval(
                    color = palette.accent,
                    topLeft = Offset(VW * 0.24f, -6f),
                    size = Size(5.5f, 17f),
                )
            }
            rotate(degrees = 8f, pivot = Offset(VW * 0.70f, VH * 0.16f)) {
                drawOval(
                    color = palette.body,
                    topLeft = Offset(VW * 0.61f, -10f),
                    size = Size(10f, 24f),
                )
                drawOval(
                    color = palette.accent,
                    topLeft = Offset(VW * 0.645f, -6f),
                    size = Size(5.5f, 17f),
                )
            }
        }
        MascotCharacter.CROCODILE -> Unit
    }

    // 3. Shared Body + Belly + Body Details
    val bodyW = VW * 0.76f
    val bodyH = VH * 0.48f
    val bodyTopLeft = Offset((VW - bodyW) / 2f, VH * 0.44f)
    drawOval(color = palette.body, topLeft = bodyTopLeft, size = Size(bodyW, bodyH))
    palette.bodyBorder?.let { border ->
        drawOval(
            color = border,
            topLeft = bodyTopLeft,
            size = Size(bodyW, bodyH),
            style = Stroke(width = 1.4f),
        )
    }

    val bellyW = VW * 0.52f
    val bellyH = VH * 0.34f
    val bellyTopLeft = Offset((VW - bellyW) / 2f, VH * 0.52f)
    drawOval(color = palette.belly, topLeft = bellyTopLeft, size = Size(bellyW, bellyH))

    when (character) {
        MascotCharacter.TIGER -> {
            drawPath(
                MascotPathCache.tigerLeftBodyStripe,
                palette.accent,
                style = Stroke(width = 2f, cap = StrokeCap.Round),
            )
            drawPath(
                MascotPathCache.tigerRightBodyStripe,
                palette.accent,
                style = Stroke(width = 2f, cap = StrokeCap.Round),
            )
        }
        MascotCharacter.CROCODILE -> {
            val stripeColor = Color(0xFFE3DCA0)
            listOf(0.58f, 0.66f, 0.74f).forEach { yFrac ->
                drawLine(
                    color = stripeColor,
                    start = Offset(VW * 0.34f, VH * yFrac),
                    end = Offset(VW * 0.66f, VH * yFrac),
                    strokeWidth = 1.5f,
                    cap = StrokeCap.Round,
                )
            }
            MascotPathCache.crocLeftSpikes.forEach { drawPath(it, palette.accent, style = Fill) }
            MascotPathCache.crocRightSpikes.forEach { drawPath(it, palette.accent, style = Fill) }
        }
        else -> Unit
    }

    // 4. Shared Paws & Pose Limbs
    drawSharedLimbs(palette, expression)

    // 5. Head
    val headW = VW * 0.88f
    val headH = VH * 0.44f
    val headTopLeft = Offset((VW - headW) / 2f, VH * 0.12f)

    if (character == MascotCharacter.CROCODILE) {
        // Two eye bumps r = 6 on top of head
        drawCircle(color = palette.head, radius = 6f, center = Offset(VW * 0.34f, VH * 0.15f))
        drawCircle(color = palette.head, radius = 6f, center = Offset(VW * 0.66f, VH * 0.15f))
    }

    drawOval(color = palette.head, topLeft = headTopLeft, size = Size(headW, headH))
    palette.bodyBorder?.let { border ->
        drawOval(
            color = border,
            topLeft = headTopLeft,
            size = Size(headW, headH),
            style = Stroke(width = 1.4f),
        )
    }

    // 6. Character Head Details (stripes, snout, patches, muzzle)
    when (character) {
        MascotCharacter.TIGER -> drawTigerHeadDetails(palette.accent)
        MascotCharacter.CROCODILE -> {
            // Rounded long snout #8fe06a + 2 nostrils #3f9a2c
            drawOval(
                color = Color(0xFF8FE06A),
                topLeft = Offset(VW * 0.20f, VH * 0.30f),
                size = Size(VW * 0.60f, VH * 0.24f),
            )
            drawCircle(color = palette.accent, radius = 1.4f, center = Offset(VW * 0.41f, VH * 0.355f))
            drawCircle(color = palette.accent, radius = 1.4f, center = Offset(VW * 0.59f, VH * 0.355f))
        }
        MascotCharacter.PANDA -> {
            // Tilted black oval eye patches ±18°
            rotate(degrees = -18f, pivot = Offset(VW * 0.34f, VH * 0.33f)) {
                drawOval(
                    color = palette.accent,
                    topLeft = Offset(VW * 0.22f, VH * 0.255f),
                    size = Size(13f, 10f),
                )
            }
            rotate(degrees = 18f, pivot = Offset(VW * 0.66f, VH * 0.33f)) {
                drawOval(
                    color = palette.accent,
                    topLeft = Offset(VW * 0.54f, VH * 0.255f),
                    size = Size(13f, 10f),
                )
            }
        }
        MascotCharacter.RABBIT -> {
            // White muzzle + pink cheeks
            drawOval(
                color = Color.White,
                topLeft = Offset(VW * 0.33f, VH * 0.35f),
                size = Size(VW * 0.34f, VH * 0.17f),
            )
            drawOval(
                color = palette.accent.copy(alpha = 0.7f),
                topLeft = Offset(VW * 0.16f, VH * 0.36f),
                size = Size(VW * 0.13f, VH * 0.07f),
            )
            drawOval(
                color = palette.accent.copy(alpha = 0.7f),
                topLeft = Offset(VW * 0.71f, VH * 0.36f),
                size = Size(VW * 0.13f, VH * 0.07f),
            )
        }
    }

    // 7. Shared Expressions (Eyes + Nose + Mouth)
    drawSharedEyes(character, expression, palette)
    drawCharacterNose(character)
    drawSharedMouth(character, expression, palette.mouthColor)

    if (character == MascotCharacter.TIGER) {
        drawTigerWhiskers()
    }
}

private fun DrawScope.drawSharedLimbs(palette: MascotPalette, expression: MascotExpression) {
    // Hind feet at bottom
    drawOval(
        color = palette.limb,
        topLeft = Offset(VW * 0.22f, VH * 0.84f),
        size = Size(VW * 0.22f, VH * 0.13f),
    )
    drawOval(
        color = palette.pawPad,
        topLeft = Offset(VW * 0.26f, VH * 0.87f),
        size = Size(VW * 0.14f, VH * 0.08f),
    )
    drawOval(
        color = palette.limb,
        topLeft = Offset(VW * 0.56f, VH * 0.84f),
        size = Size(VW * 0.22f, VH * 0.13f),
    )
    drawOval(
        color = palette.pawPad,
        topLeft = Offset(VW * 0.60f, VH * 0.87f),
        size = Size(VW * 0.14f, VH * 0.08f),
    )

    when (expression) {
        MascotExpression.CELEBRATE -> {
            // Raised arms cheering
            drawOval(
                color = palette.limb,
                topLeft = Offset(VW * 0.08f, VH * 0.18f),
                size = Size(VW * 0.20f, VH * 0.16f),
            )
            drawOval(
                color = palette.pawPad,
                topLeft = Offset(VW * 0.11f, VH * 0.21f),
                size = Size(VW * 0.13f, VH * 0.10f),
            )
            drawOval(
                color = palette.limb,
                topLeft = Offset(VW * 0.72f, VH * 0.18f),
                size = Size(VW * 0.20f, VH * 0.16f),
            )
            drawOval(
                color = palette.pawPad,
                topLeft = Offset(VW * 0.76f, VH * 0.21f),
                size = Size(VW * 0.13f, VH * 0.10f),
            )
        }
        MascotExpression.ENCOURAGE -> {
            // Hands on hips
            drawOval(
                color = palette.limb,
                topLeft = Offset(VW * 0.12f, VH * 0.55f),
                size = Size(VW * 0.18f, VH * 0.14f),
            )
            drawOval(
                color = palette.pawPad,
                topLeft = Offset(VW * 0.15f, VH * 0.58f),
                size = Size(VW * 0.11f, VH * 0.08f),
            )
            drawOval(
                color = palette.limb,
                topLeft = Offset(VW * 0.70f, VH * 0.55f),
                size = Size(VW * 0.18f, VH * 0.14f),
            )
            drawOval(
                color = palette.pawPad,
                topLeft = Offset(VW * 0.74f, VH * 0.58f),
                size = Size(VW * 0.11f, VH * 0.08f),
            )
        }
        else -> Unit
    }
}

private fun DrawScope.drawTigerHeadDetails(stripeColor: Color) {
    drawLine(stripeColor, Offset(VW * 0.5f, VH * 0.14f), Offset(VW * 0.5f, VH * 0.24f), 2.2f, StrokeCap.Round)
    drawLine(stripeColor, Offset(VW * 0.42f, VH * 0.16f), Offset(VW * 0.58f, VH * 0.16f), 1.8f, StrokeCap.Round)
    drawLine(stripeColor, Offset(VW * 0.44f, VH * 0.20f), Offset(VW * 0.56f, VH * 0.20f), 1.8f, StrokeCap.Round)
    drawLine(stripeColor, Offset(VW * 0.10f, VH * 0.30f), Offset(VW * 0.20f, VH * 0.31f), 1.8f, StrokeCap.Round)
    drawLine(stripeColor, Offset(VW * 0.12f, VH * 0.37f), Offset(VW * 0.22f, VH * 0.37f), 1.8f, StrokeCap.Round)
    drawLine(stripeColor, Offset(VW * 0.90f, VH * 0.30f), Offset(VW * 0.80f, VH * 0.31f), 1.8f, StrokeCap.Round)
    drawLine(stripeColor, Offset(VW * 0.88f, VH * 0.37f), Offset(VW * 0.78f, VH * 0.37f), 1.8f, StrokeCap.Round)
}

private fun DrawScope.drawTigerWhiskers() {
    val whiskerColor = Color(0x66C47A1A)
    drawLine(whiskerColor, Offset(VW * 0.22f, VH * 0.40f), Offset(VW * 0.04f, VH * 0.38f), 0.8f, StrokeCap.Round)
    drawLine(whiskerColor, Offset(VW * 0.22f, VH * 0.43f), Offset(VW * 0.05f, VH * 0.45f), 0.8f, StrokeCap.Round)
    drawLine(whiskerColor, Offset(VW * 0.78f, VH * 0.40f), Offset(VW * 0.96f, VH * 0.38f), 0.8f, StrokeCap.Round)
    drawLine(whiskerColor, Offset(VW * 0.78f, VH * 0.43f), Offset(VW * 0.95f, VH * 0.45f), 0.8f, StrokeCap.Round)
}

private fun DrawScope.drawSharedEyes(
    character: MascotCharacter,
    expression: MascotExpression,
    palette: MascotPalette,
) {
    val eyeY = if (character == MascotCharacter.CROCODILE) VH * 0.18f else VH * 0.33f
    val leftEyeCenter = Offset(VW * 0.34f, eyeY)
    val rightEyeCenter = Offset(VW * 0.66f, eyeY)

    when (expression) {
        MascotExpression.HAPPY, MascotExpression.CELEBRATE -> {
            val arcColor = if (character == MascotCharacter.PANDA) Color.White else palette.eyeColor
            val eyeStroke = Stroke(width = 2.4f, cap = StrokeCap.Round)
            if (character == MascotCharacter.CROCODILE) {
                val leftArc = Path().apply {
                    moveTo(VW * 0.27f, eyeY + 1.5f)
                    quadraticTo(VW * 0.34f, eyeY - 3.5f, VW * 0.41f, eyeY + 1.5f)
                }
                val rightArc = Path().apply {
                    moveTo(VW * 0.59f, eyeY + 1.5f)
                    quadraticTo(VW * 0.66f, eyeY - 3.5f, VW * 0.73f, eyeY + 1.5f)
                }
                drawPath(leftArc, arcColor, style = eyeStroke)
                drawPath(rightArc, arcColor, style = eyeStroke)
            } else {
                drawPath(MascotPathCache.leftEyeHappy, arcColor, style = eyeStroke)
                drawPath(MascotPathCache.rightEyeHappy, arcColor, style = eyeStroke)
            }
            if (character != MascotCharacter.RABBIT) {
                drawOval(
                    color = Color(0xFFFF7A7A).copy(alpha = 0.45f),
                    topLeft = Offset(VW * 0.16f, VH * 0.36f),
                    size = Size(VW * 0.13f, VH * 0.07f),
                )
                drawOval(
                    color = Color(0xFFFF7A7A).copy(alpha = 0.45f),
                    topLeft = Offset(VW * 0.71f, VH * 0.36f),
                    size = Size(VW * 0.13f, VH * 0.07f),
                )
            }
        }
        MascotExpression.SAD -> {
            val browColor = if (character == MascotCharacter.PANDA) Color(0xFF888888) else palette.accent
            drawLine(
                color = browColor,
                start = Offset(VW * 0.27f, eyeY - 4.5f),
                end = Offset(VW * 0.41f, eyeY - 2.5f),
                strokeWidth = 2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = browColor,
                start = Offset(VW * 0.73f, eyeY - 4.5f),
                end = Offset(VW * 0.59f, eyeY - 2.5f),
                strokeWidth = 2f,
                cap = StrokeCap.Round,
            )
            val r = VW * 0.072f
            drawEyeWithHighlight(character, leftEyeCenter, r, palette.eyeColor, singleHighlight = true)
            drawEyeWithHighlight(character, rightEyeCenter, r, palette.eyeColor, singleHighlight = true)
            drawPath(MascotPathCache.sadTear, Color(0xFF7AD7FF), style = Fill)
        }
        MascotExpression.IDLE, MascotExpression.ENCOURAGE -> {
            val r = if (character == MascotCharacter.CROCODILE) VW * 0.076f else VW * 0.082f
            drawEyeWithHighlight(character, leftEyeCenter, r, palette.eyeColor, singleHighlight = false)
            drawEyeWithHighlight(character, rightEyeCenter, r, palette.eyeColor, singleHighlight = false)
        }
    }
}

private fun DrawScope.drawEyeWithHighlight(
    character: MascotCharacter,
    center: Offset,
    radius: Float,
    pupilColor: Color,
    singleHighlight: Boolean,
) {
    if (character == MascotCharacter.PANDA || character == MascotCharacter.CROCODILE) {
        drawCircle(color = Color.White, radius = radius, center = center)
        drawCircle(color = pupilColor, radius = radius * 0.60f, center = center)
        drawCircle(
            color = Color.White,
            radius = radius * 0.24f,
            center = Offset(center.x + radius * 0.20f, center.y - radius * 0.20f),
        )
    } else {
        drawCircle(color = pupilColor, radius = radius, center = center)
        drawCircle(
            color = Color.White,
            radius = radius * (if (singleHighlight) 0.35f else 0.42f),
            center = Offset(center.x + radius * 0.26f, center.y - radius * 0.26f),
        )
        if (!singleHighlight) {
            drawCircle(
                color = Color.White,
                radius = radius * 0.20f,
                center = Offset(center.x - radius * 0.32f, center.y + radius * 0.30f),
            )
        }
    }
}

private fun DrawScope.drawCharacterNose(character: MascotCharacter) {
    when (character) {
        MascotCharacter.TIGER -> {
            drawOval(
                color = Color(0xFFE8864A),
                topLeft = Offset(VW * 0.45f, VH * 0.38f),
                size = Size(VW * 0.10f, VH * 0.055f),
            )
        }
        MascotCharacter.PANDA -> {
            drawOval(
                color = Color(0xFF2B2B2B),
                topLeft = Offset(VW * 0.44f, VH * 0.37f),
                size = Size(VW * 0.12f, VH * 0.06f),
            )
        }
        MascotCharacter.RABBIT -> {
            drawPath(MascotPathCache.rabbitNose, Color(0xFFF08CB4), style = Fill)
        }
        MascotCharacter.CROCODILE -> Unit
    }
}

private fun DrawScope.drawSharedMouth(
    character: MascotCharacter,
    expression: MascotExpression,
    mouthColor: Color,
) {
    when (expression) {
        MascotExpression.HAPPY, MascotExpression.CELEBRATE -> {
            drawPath(MascotPathCache.openMouth, Color(0xFF8B2500), style = Fill)
            drawPath(MascotPathCache.tongue, Color(0xFFFF8B8B), style = Fill)
            drawPath(
                MascotPathCache.openMouth,
                mouthColor,
                style = Stroke(width = 1.4f, cap = StrokeCap.Round),
            )
        }
        MascotExpression.SAD -> {
            drawPath(
                MascotPathCache.sadMouth,
                mouthColor,
                style = Stroke(width = 1.8f, cap = StrokeCap.Round),
            )
        }
        MascotExpression.ENCOURAGE -> {
            drawPath(
                MascotPathCache.gentleSmile,
                mouthColor,
                style = Stroke(width = 1.6f, cap = StrokeCap.Round),
            )
        }
        MascotExpression.IDLE -> {
            if (character == MascotCharacter.CROCODILE) {
                drawPath(
                    MascotPathCache.gentleSmile,
                    mouthColor,
                    style = Stroke(width = 1.5f, cap = StrokeCap.Round),
                )
                val leftTooth = Path().apply {
                    moveTo(VW * 0.45f, VH * 0.45f)
                    lineTo(VW * 0.465f, VH * 0.49f)
                    lineTo(VW * 0.48f, VH * 0.455f)
                    close()
                }
                val rightTooth = Path().apply {
                    moveTo(VW * 0.52f, VH * 0.455f)
                    lineTo(VW * 0.535f, VH * 0.49f)
                    lineTo(VW * 0.55f, VH * 0.45f)
                    close()
                }
                drawPath(leftTooth, Color.White, style = Fill)
                drawPath(rightTooth, Color.White, style = Fill)
            } else if (character == MascotCharacter.RABBIT) {
                drawPath(
                    MascotPathCache.wMouth,
                    mouthColor,
                    style = Stroke(width = 1.4f, cap = StrokeCap.Round),
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset(VW * 0.472f, VH * 0.455f),
                    size = Size(1.3f, 2.2f),
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset(VW * 0.503f, VH * 0.455f),
                    size = Size(1.3f, 2.2f),
                )
            } else {
                drawPath(
                    MascotPathCache.wMouth,
                    mouthColor,
                    style = Stroke(width = 1.4f, cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
fun MascotBubble(
    message: String,
    modifier: Modifier = Modifier,
    character: MascotCharacter = LocalMascot.current,
    expression: MascotExpression = MascotExpression.IDLE,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MascotView(
            character = character,
            expression = expression,
            size = 66.dp,
        )
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomEnd = 12.dp,
                bottomStart = 4.dp,
            ),
            color = Surface2,
            border = BorderStroke(0.5.dp, Border),
            shadowElevation = 1.dp,
        ) {
            Crossfade(
                targetState = message,
                animationSpec = tween(200),
                label = "mascot message",
            ) { text ->
                Text(
                    text = text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = TextPrimary,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4FAF6, widthDp = 360, heightDp = 520)
@Composable
private fun MascotGalleryPreview54dp() {
    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MascotCharacter.entries.forEach { character ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MascotExpression.entries.forEach { expression ->
                    Box(
                        modifier = Modifier
                            .background(mascotMetadata(character).avatarBackground, RoundedCornerShape(10.dp))
                            .padding(6.dp),
                    ) {
                        MascotView(
                            character = character,
                            expression = expression,
                            size = 66.dp,
                            animateIdle = false,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4FAF6, widthDp = 640, heightDp = 620)
@Composable
private fun MascotGalleryPreview110dp() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MascotCharacter.entries.forEach { character ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MascotExpression.entries.forEach { expression ->
                    Box(
                        modifier = Modifier
                            .background(mascotMetadata(character).avatarBackground, RoundedCornerShape(14.dp))
                            .padding(8.dp),
                    ) {
                        MascotView(
                            character = character,
                            expression = expression,
                            size = 110.dp,
                            animateIdle = false,
                        )
                    }
                }
            }
        }
    }
}
