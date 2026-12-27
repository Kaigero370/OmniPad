package com.example.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp
import com.example.model.StyledSpanRecord

data class ActiveTextStyle(
    val colorHex: Long = DEFAULT_INK_COLOR_HEX,
    val highlightColorHex: Long = NO_HIGHLIGHT_HEX,
    val fontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    val bold: Boolean = false,
    val italic: Boolean = false
) {
    fun isDefault(): Boolean =
        colorHex == DEFAULT_INK_COLOR_HEX &&
            highlightColorHex == NO_HIGHLIGHT_HEX &&
            fontSizeSp == DEFAULT_FONT_SIZE_SP &&
            !bold &&
            !italic

    companion object {
        const val DEFAULT_INK_COLOR_HEX = 0xFF1B2230L
        const val NO_HIGHLIGHT_HEX = 0L
        const val DEFAULT_FONT_SIZE_SP = 16
        const val MIN_FONT_SIZE_SP = 10
        const val MAX_FONT_SIZE_SP = 56
    }
}

object RichTextEngine {

    /**
     * Finds the word range [start, end) at [cursorIndex] so tapping a word or placing the cursor
     * inside a word allows styling that word without requiring manual handle dragging.
     */
    fun findWordRangeAtCursor(text: String, cursorIndex: Int): IntRange? {
        if (text.isEmpty()) return null
        val safeIdx = cursorIndex.coerceIn(0, text.length)
        val probe = when {
            safeIdx < text.length && !text[safeIdx].isWhitespace() -> safeIdx
            safeIdx > 0 && !text[safeIdx - 1].isWhitespace() -> safeIdx - 1
            else -> return null
        }
        var start = probe
        while (start > 0 && !text[start - 1].isWhitespace()) {
            start--
        }
        var end = probe + 1
        while (end < text.length && !text[end].isWhitespace()) {
            end++
        }
        return if (end > start) start until end else null
    }

    /**
     * Returns the effective style at [offset] (preferring the span covering [offset - 1] or [offset]).
     */
    fun styleAtOffset(spans: List<StyledSpanRecord>, offset: Int): ActiveTextStyle {
        val hit = spans.firstOrNull { offset > it.start && offset <= it.end }
            ?: spans.firstOrNull { offset >= it.start && offset < it.end }
        return if (hit != null) {
            ActiveTextStyle(
                colorHex = hit.colorHex,
                highlightColorHex = hit.highlightColorHex,
                fontSizeSp = hit.fontSizeSp.coerceIn(ActiveTextStyle.MIN_FONT_SIZE_SP, ActiveTextStyle.MAX_FONT_SIZE_SP),
                bold = hit.bold,
                italic = hit.italic
            )
        } else {
            ActiveTextStyle()
        }
    }

    /**
     * Applies a transform to [rangeStart]..[rangeEnd) on [spans], splitting overlapping spans
     * and normalizing adjacent identical spans.
     */
    fun applyStyleToRange(
        spans: List<StyledSpanRecord>,
        textLength: Int,
        rangeStart: Int,
        rangeEnd: Int,
        transform: (ActiveTextStyle) -> ActiveTextStyle
    ): List<StyledSpanRecord> {
        val start = rangeStart.coerceIn(0, textLength)
        val end = rangeEnd.coerceIn(0, textLength)
        if (end <= start) return normalizeSpans(spans, textLength)

        val boundaries = sortedSetOf(0, textLength, start, end)
        spans.forEach {
            val s = it.start.coerceIn(0, textLength)
            val e = it.end.coerceIn(0, textLength)
            if (e > s) {
                boundaries.add(s)
                boundaries.add(e)
            }
        }

        val sortedPoints = boundaries.toList()
        val result = mutableListOf<StyledSpanRecord>()

        for (i in 0 until sortedPoints.size - 1) {
            val segStart = sortedPoints[i]
            val segEnd = sortedPoints[i + 1]
            if (segEnd <= segStart) continue

            val existing = spans.firstOrNull { it.start <= segStart && it.end >= segEnd }
            val currentStyle = if (existing != null) {
                ActiveTextStyle(
                    colorHex = existing.colorHex,
                    highlightColorHex = existing.highlightColorHex,
                    fontSizeSp = existing.fontSizeSp,
                    bold = existing.bold,
                    italic = existing.italic
                )
            } else {
                ActiveTextStyle()
            }

            val updatedStyle = if (segStart >= start && segEnd <= end) {
                transform(currentStyle)
            } else {
                currentStyle
            }

            if (!updatedStyle.isDefault()) {
                result.add(
                    StyledSpanRecord(
                        start = segStart,
                        end = segEnd,
                        colorHex = updatedStyle.colorHex,
                        highlightColorHex = updatedStyle.highlightColorHex,
                        fontSizeSp = updatedStyle.fontSizeSp.coerceIn(
                            ActiveTextStyle.MIN_FONT_SIZE_SP,
                            ActiveTextStyle.MAX_FONT_SIZE_SP
                        ),
                        bold = updatedStyle.bold,
                        italic = updatedStyle.italic
                    )
                )
            }
        }
        return normalizeSpans(result, textLength)
    }

    /**
     * Adjusts existing spans when [oldText] changes to [newText], assigning [activeStyle]
     * to any newly inserted characters.
     */
    fun adjustSpansForTextEdit(
        oldText: String,
        newText: String,
        oldSpans: List<StyledSpanRecord>,
        activeStyle: ActiveTextStyle
    ): List<StyledSpanRecord> {
        if (oldText == newText) return normalizeSpans(oldSpans, newText.length)
        if (newText.isEmpty()) return emptyList()

        val minLen = minOf(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var suffix = 0
        while (
            suffix < (minLen - prefix) &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }

        val oldEditEnd = oldText.length - suffix
        val newEditEnd = newText.length - suffix
        val delta = newText.length - oldText.length

        val updated = mutableListOf<StyledSpanRecord>()

        for (span in oldSpans) {
            val s = span.start.coerceIn(0, oldText.length)
            val e = span.end.coerceIn(0, oldText.length)
            if (e <= s) continue

            if (s < prefix) {
                val leftEnd = minOf(e, prefix)
                if (leftEnd > s) {
                    updated.add(span.copy(start = s, end = leftEnd))
                }
            }
            if (e > oldEditEnd) {
                val rightStart = maxOf(s, oldEditEnd) + delta
                val rightEnd = e + delta
                if (rightEnd > rightStart) {
                    updated.add(span.copy(start = rightStart, end = rightEnd))
                }
            }
        }

        if (newEditEnd > prefix && !activeStyle.isDefault()) {
            updated.add(
                StyledSpanRecord(
                    start = prefix,
                    end = newEditEnd,
                    colorHex = activeStyle.colorHex,
                    highlightColorHex = activeStyle.highlightColorHex,
                    fontSizeSp = activeStyle.fontSizeSp.coerceIn(
                        ActiveTextStyle.MIN_FONT_SIZE_SP,
                        ActiveTextStyle.MAX_FONT_SIZE_SP
                    ),
                    bold = activeStyle.bold,
                    italic = activeStyle.italic
                )
            )
        }

        return normalizeSpans(updated, newText.length)
    }

    fun normalizeSpans(spans: List<StyledSpanRecord>, textLength: Int): List<StyledSpanRecord> {
        if (textLength <= 0 || spans.isEmpty()) return emptyList()
        val cleaned = spans
            .mapNotNull {
                val s = it.start.coerceIn(0, textLength)
                val e = it.end.coerceIn(0, textLength)
                if (e > s) {
                    it.copy(
                        start = s,
                        end = e,
                        fontSizeSp = it.fontSizeSp.coerceIn(
                            ActiveTextStyle.MIN_FONT_SIZE_SP,
                            ActiveTextStyle.MAX_FONT_SIZE_SP
                        )
                    )
                } else {
                    null
                }
            }
            .sortedWith(compareBy<StyledSpanRecord> { it.start }.thenBy { it.end })

        if (cleaned.isEmpty()) return emptyList()

        val merged = mutableListOf<StyledSpanRecord>()
        for (item in cleaned) {
            val prev = merged.lastOrNull()
            if (
                prev != null &&
                prev.end == item.start &&
                prev.colorHex == item.colorHex &&
                prev.highlightColorHex == item.highlightColorHex &&
                prev.fontSizeSp == item.fontSizeSp &&
                prev.bold == item.bold &&
                prev.italic == item.italic
            ) {
                merged[merged.lastIndex] = prev.copy(end = item.end)
            } else {
                merged.add(item)
            }
        }
        return merged.take(300)
    }

    fun buildStyledAnnotatedString(
        plainText: String,
        spans: List<StyledSpanRecord>,
        defaultInkColor: Color
    ): AnnotatedString {
        return buildAnnotatedString {
            append(plainText)
            for (span in spans) {
                val s = span.start.coerceIn(0, plainText.length)
                val e = span.end.coerceIn(0, plainText.length)
                if (e > s) {
                    val resolvedColor = if (span.colorHex == ActiveTextStyle.DEFAULT_INK_COLOR_HEX) {
                        defaultInkColor
                    } else {
                        Color(span.colorHex)
                    }
                    val resolvedBackground = if (span.highlightColorHex != ActiveTextStyle.NO_HIGHLIGHT_HEX) {
                        Color(span.highlightColorHex)
                    } else {
                        Color.Unspecified
                    }
                    addStyle(
                        style = SpanStyle(
                            color = resolvedColor,
                            background = resolvedBackground,
                            fontSize = span.fontSizeSp.sp,
                            fontWeight = if (span.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (span.italic) FontStyle.Italic else FontStyle.Normal
                        ),
                        start = s,
                        end = e
                    )
                }
            }
        }
    }
}

class RichTextVisualTransformation(
    private val spans: List<StyledSpanRecord>,
    private val defaultInkColor: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = RichTextEngine.buildStyledAnnotatedString(
            plainText = text.text,
            spans = spans,
            defaultInkColor = defaultInkColor
        )
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
