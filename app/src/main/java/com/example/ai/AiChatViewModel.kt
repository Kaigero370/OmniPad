package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AiMessageFeedback {
    NONE,
    LIKE,
    DISLIKE
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampLabel: String,
    val generatedImage: Bitmap? = null,
    val isImageRequest: Boolean = false,
    val feedback: AiMessageFeedback = AiMessageFeedback.NONE,
    val feedbackNote: String? = null
)

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class GeneratingImage(val prompt: String) : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

internal fun applyFeedbackToMessages(
    messages: List<AiChatMessage>,
    messageId: String,
    feedback: AiMessageFeedback,
    note: String?
): List<AiChatMessage> {
    val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
    return messages.map { msg ->
        if (msg.id == messageId && !msg.isUser) {
            val nextFeedback = if (msg.feedback == feedback && cleanNote == null && feedback != AiMessageFeedback.DISLIKE) {
                AiMessageFeedback.NONE
            } else {
                feedback
            }
            msg.copy(
                feedback = nextFeedback,
                feedbackNote = if (nextFeedback == AiMessageFeedback.DISLIKE) cleanNote else null
            )
        } else {
            msg
        }
    }
}

class AiChatViewModel : ViewModel() {

    private val systemPromptContent = content {
        text(
            "You are Inkfolio AI, a helpful, warm, and concise assistant embedded in the Inkfolio creative studio Android app. " +
                "Help users find timely information, brainstorm colorful paragraph writing, plan diagrams, prioritize tasks, " +
                "and draft custom app notifications. Each prompt includes the device's current local date and time, plus optional " +
                "studio context—use them when relevant and stay concise and actionable."
        )
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.PRIMARY_TEXT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemPromptContent
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPromptContent
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _streamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val streamState: StateFlow<AiStreamState> = _streamState.asStateFlow()

    private var lastFailedPrompt: String? = null
    private var lastFailedContext: String? = null
    private var lastFailedImagePrompt: String? = null

    private fun isBusy(): Boolean {
        val state = _streamState.value
        return state is AiStreamState.Loading ||
            state is AiStreamState.Streaming ||
            state is AiStreamState.GeneratingImage
    }

    fun sendMessage(rawPrompt: String, workspaceContextSummary: String? = null) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty() || isBusy()) return

        val now = Date()
        val shortTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        val fullTime = SimpleDateFormat("EEEE, MMM d, yyyy 'at' h:mm a z", Locale.getDefault()).format(now)

        val priorMessages = _messages.value
        val userMessage = AiChatMessage(
            isUser = true,
            text = trimmed,
            timestampLabel = shortTime
        )
        _messages.value = priorMessages + userMessage
        lastFailedPrompt = trimmed
        lastFailedContext = workspaceContextSummary
        lastFailedImagePrompt = null

        streamReply(
            userPrompt = trimmed,
            fullTimestamp = fullTime,
            workspaceContextSummary = workspaceContextSummary,
            priorMessages = priorMessages
        )
    }

    fun generateImageMessage(rawPrompt: String) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty() || isBusy()) return

        val shortTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        val userMessage = AiChatMessage(
            isUser = true,
            text = "Generate image: $trimmed",
            timestampLabel = shortTime,
            isImageRequest = true
        )
        _messages.value = _messages.value + userMessage
        lastFailedImagePrompt = trimmed
        lastFailedPrompt = null
        lastFailedContext = null

        runImageGeneration(trimmed)
    }

    private fun runImageGeneration(prompt: String) {
        viewModelScope.launch {
            _streamState.value = AiStreamState.GeneratingImage(prompt)
            try {
                val bitmap = withTimeout(AiFailover.IMAGE_TIMEOUT_MS) {
                    val response = imageModel.generateContent(prompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts
                        ?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                        ?.image
                }
                if (bitmap != null) {
                    val replyTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    _messages.value = _messages.value + AiChatMessage(
                        isUser = false,
                        text = "Here is your generated image for \"$prompt\".",
                        timestampLabel = replyTime,
                        generatedImage = bitmap
                    )
                    _streamState.value = AiStreamState.Idle
                    lastFailedImagePrompt = null
                } else {
                    _streamState.value = AiStreamState.Error("No image was returned by Gemini.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat image generation timed out", e)
                _streamState.value = AiStreamState.Error(
                    "Image generation timed out after 60 seconds. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat image generation failed", e)
                _streamState.value = AiStreamState.Error(
                    AiFailover.formatAiErrorMessage(e, "Image generation failed.")
                )
            }
        }
    }

    fun setMessageFeedback(
        messageId: String,
        feedback: AiMessageFeedback,
        note: String? = null
    ) {
        _messages.value = applyFeedbackToMessages(
            messages = _messages.value,
            messageId = messageId,
            feedback = feedback,
            note = note
        )
    }

    fun retryLastMessage() {
        if (isBusy()) return
        val imagePrompt = lastFailedImagePrompt
        if (imagePrompt != null) {
            runImageGeneration(imagePrompt)
            return
        }
        val prompt = lastFailedPrompt ?: return
        val priorWithoutFailed = _messages.value.dropLastWhile { it.isUser }
        val fullTime = SimpleDateFormat("EEEE, MMM d, yyyy 'at' h:mm a z", Locale.getDefault()).format(Date())
        streamReply(
            userPrompt = prompt,
            fullTimestamp = fullTime,
            workspaceContextSummary = lastFailedContext,
            priorMessages = priorWithoutFailed
        )
    }

    fun clearConversation() {
        _messages.value = emptyList()
        _streamState.value = AiStreamState.Idle
        lastFailedPrompt = null
        lastFailedContext = null
        lastFailedImagePrompt = null
    }

    private fun streamReply(
        userPrompt: String,
        fullTimestamp: String,
        workspaceContextSummary: String?,
        priorMessages: List<AiChatMessage>
    ) {
        viewModelScope.launch {
            _streamState.value = AiStreamState.Loading
            val accumulated = StringBuilder()

            val contextualPrompt = buildString {
                append("[Current Local Time: ").append(fullTimestamp).append("]\n")
                if (!workspaceContextSummary.isNullOrBlank()) {
                    append("[Inkfolio Studio Context: ").append(workspaceContextSummary).append("]\n")
                }
                append("User request: ").append(userPrompt)
            }

            val historyContent = priorMessages
                .filter { !it.isImageRequest && it.generatedImage == null }
                .takeLast(12)
                .map { msg ->
                    content(role = if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                }

            try {
                AiFailover.runWithFallback(
                    tag = TAG,
                    primary = primaryModel,
                    fallback = fallbackModel,
                    onBeforeFallback = {
                        accumulated.clear()
                        _streamState.value = AiStreamState.Loading
                    }
                ) { activeModel ->
                    val chat = activeModel.startChat(history = historyContent)
                    chat.sendMessageStream(contextualPrompt).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            _streamState.value = AiStreamState.Streaming(accumulated.toString())
                        }
                    }
                }

                val finalReply = accumulated.toString().trim()
                if (finalReply.isNotEmpty()) {
                    val replyTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    _messages.value = _messages.value + AiChatMessage(
                        isUser = false,
                        text = finalReply,
                        timestampLabel = replyTime
                    )
                    _streamState.value = AiStreamState.Idle
                    lastFailedPrompt = null
                } else {
                    _streamState.value = AiStreamState.Error("Inkfolio AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat request timed out", e)
                _streamState.value = AiStreamState.Error(
                    "Request timed out after 60 seconds. Check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat generation failed", e)
                _streamState.value = AiStreamState.Error(
                    AiFailover.formatAiErrorMessage(e, "Unable to reach Inkfolio AI right now.")
                )
            }
        }
    }

    private companion object {
        const val TAG = "AiChatVM"
    }
}
