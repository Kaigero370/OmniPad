package com.example

import com.example.ai.AiChatMessage
import com.example.ai.AiMessageFeedback
import com.example.ai.applyFeedbackToMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiChatFeedbackTest {

    @Test
    fun applyFeedback_togglesLikeAndClearsOnSecondTap() {
        val initial = listOf(
            AiChatMessage(id = "u1", isUser = true, text = "Hi", timestampLabel = "1:00 PM"),
            AiChatMessage(id = "a1", isUser = false, text = "Hello!", timestampLabel = "1:00 PM")
        )

        val liked = applyFeedbackToMessages(initial, "a1", AiMessageFeedback.LIKE, null)
        assertEquals(AiMessageFeedback.LIKE, liked[1].feedback)
        assertNull(liked[1].feedbackNote)

        val toggledOff = applyFeedbackToMessages(liked, "a1", AiMessageFeedback.LIKE, null)
        assertEquals(AiMessageFeedback.NONE, toggledOff[1].feedback)
    }

    @Test
    fun applyFeedback_savesDislikeNoteAndIgnoresUserMessages() {
        val initial = listOf(
            AiChatMessage(id = "u1", isUser = true, text = "Hi", timestampLabel = "1:00 PM"),
            AiChatMessage(id = "a1", isUser = false, text = "Hello!", timestampLabel = "1:00 PM")
        )

        val disliked = applyFeedbackToMessages(initial, "a1", AiMessageFeedback.DISLIKE, "  Needs more detail  ")
        assertEquals(AiMessageFeedback.DISLIKE, disliked[1].feedback)
        assertEquals("Needs more detail", disliked[1].feedbackNote)

        val unchangedUser = applyFeedbackToMessages(disliked, "u1", AiMessageFeedback.LIKE, "ignored")
        assertEquals(AiMessageFeedback.NONE, unchangedUser[0].feedback)
    }
}
