package com.example

import com.example.model.StyledSpanRecord
import com.example.util.ActiveTextStyle
import com.example.util.RichTextEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class RichTextEngineTest {

    @Test
    fun findWordRangeAtCursor_detectsWordBounds() {
        val text = "Hello colorful world"
        val range = RichTextEngine.findWordRangeAtCursor(text, 8)
        assertNotNull(range)
        assertEquals("colorful", text.substring(range!!))
    }

    @Test
    fun applyStyleToRange_splitsAndUpdatesWordColorAndSize() {
        val text = "Heading and sentence"
        val spans = RichTextEngine.applyStyleToRange(
            spans = emptyList(),
            textLength = text.length,
            rangeStart = 0,
            rangeEnd = 7
        ) {
            it.copy(colorHex = 0xFFD32F2FL, fontSizeSp = 28, bold = true)
        }
        assertEquals(1, spans.size)
        assertEquals(0, spans[0].start)
        assertEquals(7, spans[0].end)
        assertEquals(0xFFD32F2FL, spans[0].colorHex)
        assertEquals(28, spans[0].fontSizeSp)
    }

    @Test
    fun applyStyleToRange_supportsHighlightAndCustomFontSizeBounds() {
        val text = "Highlight this oversized word"
        val highlighted = RichTextEngine.applyStyleToRange(
            spans = emptyList(),
            textLength = text.length,
            rangeStart = 15,
            rangeEnd = 24
        ) {
            it.copy(highlightColorHex = 0xB3FFF176L, fontSizeSp = 54)
        }
        assertEquals(1, highlighted.size)
        assertEquals(0xB3FFF176L, highlighted[0].highlightColorHex)
        assertEquals(54, highlighted[0].fontSizeSp)

        val cleared = RichTextEngine.applyStyleToRange(
            spans = highlighted,
            textLength = text.length,
            rangeStart = 15,
            rangeEnd = 24
        ) {
            it.copy(highlightColorHex = ActiveTextStyle.NO_HIGHLIGHT_HEX, fontSizeSp = 10)
        }
        assertEquals(1, cleared.size)
        assertEquals(ActiveTextStyle.NO_HIGHLIGHT_HEX, cleared[0].highlightColorHex)
        assertEquals(10, cleared[0].fontSizeSp)
    }

    @Test
    fun styledSpanRecord_mapRoundTripPreservesHighlightAndOmittedDefault() {
        val highlighted = StyledSpanRecord(
            start = 2,
            end = 6,
            colorHex = 0xFF1E56D9L,
            highlightColorHex = 0xB3A7F3D0L,
            fontSizeSp = 48,
            bold = true
        )
        val roundTrip = StyledSpanRecord.fromMap(highlighted.toMap())
        assertEquals(highlighted, roundTrip)

        val plain = StyledSpanRecord(start = 0, end = 4, fontSizeSp = 12)
        assertFalse(plain.toMap().containsKey("highlightColorHex"))
    }

    @Test
    fun adjustSpansForTextEdit_shiftsDownstreamSpansWhenInsertingBefore() {
        val oldText = "Hello world"
        val newText = "Hi Hello world"
        val oldSpans = listOf(
            StyledSpanRecord(start = 6, end = 11, colorHex = 0xFF1E56D9L, fontSizeSp = 22)
        )
        val adjusted = RichTextEngine.adjustSpansForTextEdit(
            oldText = oldText,
            newText = newText,
            oldSpans = oldSpans,
            activeStyle = ActiveTextStyle()
        )
        assertEquals(1, adjusted.size)
        assertEquals(9, adjusted[0].start)
        assertEquals(14, adjusted[0].end)
        assertEquals("world", newText.substring(adjusted[0].start, adjusted[0].end))
    }
}
