package com.example.chineselearningapp.feature.review

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chineselearningapp.R
import com.example.chineselearningapp.core.designsystem.*
import com.example.chineselearningapp.feature.roadmap.PinyinToneConverter

/** Local editing with live tone-mark conversion matching Roadmap's PinyinInputScreen. */
internal fun insertPinyinKey(value: TextFieldValue, key: String): TextFieldValue {
    val tone = key.toIntOrNull()
    if (tone != null && tone in 1..5) {
        val cursor = value.selection.end.coerceIn(0, value.text.length)
        val baseValue = if (value.selection.collapsed && cursor > 0 && value.text[cursor - 1] in '1'..'5') {
            val trimmed = value.text.removeRange(cursor - 1, cursor)
            TextFieldValue(trimmed, TextRange(cursor - 1))
        } else {
            value
        }
        return PinyinToneConverter.applyToneToCurrentSyllable(baseValue, tone)
    }
    val start = value.selection.min.coerceIn(0, value.text.length)
    val end = value.selection.max.coerceIn(start, value.text.length)
    val text = value.text.replaceRange(start, end, key).take(500)
    return TextFieldValue(text, TextRange((start + key.length).coerceAtMost(text.length)))
}

@Composable
internal fun ReviewPinyinInput(
    draftKey: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onDone: () -> Unit = {}
) {
    var field by rememberSaveable(draftKey, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(value, TextRange(value.length)))
    }
    // The VM owns the draft. Keep the cursor locally, including ordinary recreation.
    LaunchedEffect(value) {
        if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    }
    val focus = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = if (isFocused) CorrectGlowColor else LessonBorder
    val shadowColor = if (isFocused) PinyinBorder else LessonShadow

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 3D Pinyin Input Box matching PinyinInputScreen
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(73.dp)
                        .background(CorrectGlowColor.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = 5.dp)
                        .height(60.dp)
                        .background(shadowColor, RoundedCornerShape(18.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .background(Color.White, RoundedCornerShape(18.dp))
                        .border(2.dp, borderColor, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        value = field,
                        onValueChange = { next ->
                            val clamped = next.copy(
                                text = next.text.take(500),
                                selection = TextRange(
                                    next.selection.start.coerceAtMost(500),
                                    next.selection.end.coerceAtMost(500)
                                )
                            )
                            val processed = PinyinToneConverter.processTextFieldValue(clamped)
                            field = processed
                            if (processed.text != value) onValueChange(processed.text)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("review_answer_PINYIN"),
                        enabled = enabled,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (enabled) TextPrimary else TextMuted,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(Primary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            focus.clearFocus()
                            onDone()
                        }),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (field.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.srs_pinyin_input),
                                        fontSize = 18.sp,
                                        color = PinyinPlaceholder,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            }
        }

        // 3D Tone / Umlaut key row matching PinyinInputScreen
        val keyItems = listOf(
            Triple("ü", "ü", "ü"),
            Triple("1", "ā", "thanh 1"),
            Triple("2", "á", "thanh 2"),
            Triple("3", "ǎ", "thanh 3"),
            Triple("4", "à", "thanh 4"),
            Triple("5", "a", "nhẹ")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            keyItems.forEach { (key, display, subLabel) ->
                val label = if (key == "ü") stringResource(R.string.srs_insert_umlaut)
                else stringResource(R.string.srs_insert_tone, key)
                ReviewToneKeyButton(
                    text = display,
                    subLabel = subLabel,
                    enabled = enabled,
                    onClick = {
                        val updated = insertPinyinKey(field, key)
                        field = updated
                        if (updated.text != value) onValueChange(updated.text)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pinyin_key_$key")
                        .semantics { contentDescription = label }
                )
            }
        }

        Text(
            text = "Gõ v thay ü (vd: nv3 → nǚ) · Gõ số: hao3 → hǎo",
            style = FontCaption.copy(color = SubtitleCaptionColor),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ReviewToneKeyButton(
    text: String,
    subLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressed = isPressed && enabled
    val offsetY = if (pressed) 3.dp else 0.dp
    val bgColor = if (pressed) PinyinBg else Color.White

    Box(
        modifier = modifier.height(53.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!pressed) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = 3.dp)
                    .height(50.dp)
                    .background(LessonShadow, RoundedCornerShape(14.dp))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = offsetY)
                .height(50.dp)
                .background(bgColor, RoundedCornerShape(14.dp))
                .border(2.dp, LessonBorder, RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) Primary else TextMuted
                )
                Text(
                    text = subLabel,
                    fontSize = 9.sp,
                    color = SubtitleCaptionColor
                )
            }
        }
    }
}
