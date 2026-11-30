package io.github.docdru.rowerdisplay.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * One line of text at the largest font size that fits the available width and height.
 * It never wraps: a longer value shrinks instead. The size is found by measuring, so
 * it adapts to phone and tablet alike. A space between digits (the thousands separator,
 * "1 720") is drawn narrower than a normal space.
 */
@Composable
fun AutoSizeText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.CenterStart,
    maxFontSize: TextUnit = 400.sp,
    minFontSize: TextUnit = 8.sp,
) {
    val measurer = rememberTextMeasurer()
    val styled = remember(text) { narrowDigitGroups(text) }
    val tightStyle = remember(style) {
        style.copy(
            lineHeight = 1.em,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )
    }
    BoxWithConstraints(modifier = modifier, contentAlignment = alignment) {
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        val fontSize = remember(text, tightStyle, maxWidth, maxHeight) {
            var fits = minFontSize.value
            var tooBig = maxFontSize.value
            repeat(SEARCH_STEPS) {
                val candidate = (fits + tooBig) / 2
                val size = measurer.measure(
                    text = styled,
                    style = tightStyle.copy(fontSize = candidate.sp),
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints(),
                ).size
                if (size.width <= maxWidth && size.height <= maxHeight) {
                    fits = candidate
                } else {
                    tooBig = candidate
                }
            }
            fits.sp
        }
        Box {
            BasicText(
                text = styled,
                style = tightStyle.copy(fontSize = fontSize),
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

private const val SEARCH_STEPS = 10

/** A normal space is about a quarter of the font size; this makes it about a tenth. */
private const val DIGIT_GAP_SCALE = 0.4f

/** Draws each space that sits between two digits at a smaller size, so the gap narrows. */
internal fun narrowDigitGroups(text: String): AnnotatedString = buildAnnotatedString {
    text.forEachIndexed { i, c ->
        val betweenDigits = c == ' ' &&
            text.getOrNull(i - 1)?.isDigit() == true &&
            text.getOrNull(i + 1)?.isDigit() == true
        if (betweenDigits) {
            withStyle(SpanStyle(fontSize = DIGIT_GAP_SCALE.em)) { append(c) }
        } else {
            append(c)
        }
    }
}
