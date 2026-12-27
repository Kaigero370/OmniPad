package com.example

import com.example.ai.AiFailover
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFailoverTest {

    @Test
    fun isTransientServerMessage_matchesOverloadedAndRetryableErrors() {
        assertTrue(
            AiFailover.isTransientServerMessage(
                "Gemini Developer API is overloaded. Please try again later."
            )
        )
        assertTrue(AiFailover.isTransientServerMessage("503 Service Unavailable"))
        assertTrue(AiFailover.isTransientServerMessage("HTTP 429 rate limit exceeded"))
        assertTrue(AiFailover.isTransientServerMessage("504 Deadline Exceeded"))
        assertTrue(AiFailover.isTransientServerMessage("RESOURCE_EXHAUSTED: quota exceeded"))
        assertTrue(AiFailover.isTransientServerMessage("Model is experiencing high demand"))
        assertTrue(AiFailover.isTransientServerMessage("Too many requests"))
    }

    @Test
    fun isTransientServerMessage_rejectsNonRetryableAndAppCheckErrors() {
        assertFalse(AiFailover.isTransientServerMessage("400 Bad Request: invalid thinking level"))
        assertFalse(AiFailover.isTransientServerMessage("401 Unauthorized"))
        assertFalse(AiFailover.isTransientServerMessage("403 Forbidden"))
        assertFalse(AiFailover.isTransientServerMessage("App Check token invalid or missing"))
        assertFalse(AiFailover.isTransientServerMessage("App Check 503 check failed"))
        assertFalse(AiFailover.isTransientServerMessage(""))
        assertFalse(AiFailover.isTransientServerMessage(null))
    }
}
