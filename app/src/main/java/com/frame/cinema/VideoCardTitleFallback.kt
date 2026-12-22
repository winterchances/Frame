package com.frame.cinema

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Keep the established Chinese/English title presentation, but don't split an
 * English-only title into a fake first-line/second-line pair.
 */
@Composable
internal fun VideoCardTitleWithEnglishFallback(
    name: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 16.sp,
    color: Color,
    englishFontSize: TextUnit = fontSize,
    englishColor: Color = color,
    fontWeight: FontWeight = FontWeight.Normal,
    englishFontWeight: FontWeight = fontWeight,
    maxLines: Int = 1,
    showEnglish: Boolean = true,
    combineEnglish: Boolean = false,
    textAlign: TextAlign = TextAlign.Start,
    lineHeight: TextUnit = TextUnit.Unspecified,
    englishSpacing: Dp = 0.dp
) {
    val containsChinese = remember(name) { containsChineseTitleCharacters(name) }
    if (containsChinese) {
        VideoCardTitle(
            name = name,
            modifier = modifier,
            fontSize = fontSize,
            color = color,
            englishFontSize = englishFontSize,
            englishColor = englishColor,
            fontWeight = fontWeight,
            englishFontWeight = englishFontWeight,
            maxLines = maxLines,
            showEnglish = showEnglish,
            combineEnglish = combineEnglish,
            textAlign = textAlign,
            lineHeight = lineHeight,
            englishSpacing = englishSpacing
        )
    } else {
        Text(
            text = name,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            textAlign = textAlign,
            lineHeight = fontSize * 1.3f,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun containsChineseTitleCharacters(title: String): Boolean = title.any { char ->
    char in '\u3400'..'\u4DBF' || char in '\u4E00'..'\u9FFF' || char in '\uF900'..'\uFAFF'
}
