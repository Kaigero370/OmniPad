package com.example.ai

import android.util.Log
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

object AiFailover {
    const val PRIMARY_TEXT_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
    const val IMAGE_MODEL = "gemini-nano-banana-2.1"

    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L
    const val IMAGE_TIMEOUT_MS = 60_000L
    const val STRUCTURED_JSON_MAX_OUTPUT_TOKENS = 4096

    private val NON_RETRYABLE_STATUS_REGEX = Regex("""\b(?:400|401|403)\b""")
    private val TRANSIENT_STATUS_REGEX = Regex("""\b(?:429|503|504)\b""")

    private val TRANSIENT_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    fun isTransientServerMessage(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        val normalized = message.lowercase()
        if (normalized.contains("app check") || NON_RETRYABLE_STATUS_REGEX.containsMatchIn(normalized)) {
            return false
        }
        return TRANSIENT_STATUS_REGEX.containsMatchIn(normalized) ||
            TRANSIENT_PHRASES.any { phrase -> normalized.contains(phrase) }
    }

    fun isTransientAiFailure(error: Throwable): Boolean {
        return when (error) {
            is RequestTimeoutException,
            is QuotaExceededException,
            is TimeoutCancellationException -> true
            is ServerException -> isTransientServerMessage(error.message)
            else -> false
        }
    }

    suspend fun <T> runWithFallback(
        tag: String,
        primary: GenerativeModel,
        fallback: GenerativeModel,
        onBeforeFallback: (() -> Unit)? = null,
        block: suspend (GenerativeModel) -> T
    ): T {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primary)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(tag, "Primary model ($PRIMARY_TEXT_MODEL) timed out; falling back to $FALLBACK_TEXT_MODEL", e)
            onBeforeFallback?.invoke()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                block(fallback)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(tag, "Primary model ($PRIMARY_TEXT_MODEL) unavailable; falling back to $FALLBACK_TEXT_MODEL", e)
            onBeforeFallback?.invoke()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                block(fallback)
            }
        }
    }

    fun formatAiErrorMessage(error: Exception, fallbackLabel: String): String {
        return if (isTransientAiFailure(error)) {
            "The AI service is temporarily busy right now. Please try again in a moment."
        } else {
            error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackLabel
        }
    }
}
