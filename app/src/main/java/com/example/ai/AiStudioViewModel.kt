package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StudioAiMode {
    NOTES,
    SKETCH
}

enum class StudioAiTab(val label: String) {
    IMAGE("Image"),
    PLAN("Plan"),
    CHAT("Chat")
}

sealed interface StudioImageState {
    data object Idle : StudioImageState
    data class Loading(val statusLabel: String) : StudioImageState
    data class Success(
        val bitmap: Bitmap,
        val analysisText: String? = null,
        val promptOrLabel: String = ""
    ) : StudioImageState
    data class Error(val message: String) : StudioImageState
}

data class NotePlanSection(
    val heading: String,
    val body: String,
    val keywords: List<String>
)

data class NotePlanResult(
    val title: String,
    val summary: String,
    val sections: List<NotePlanSection>,
    val actionTasks: List<String>
)

data class SketchPlanZone(
    val zoneName: String,
    val placementHint: String,
    val suggestedColor: String,
    val details: String
)

data class SketchPlanResult(
    val title: String,
    val conceptSummary: String,
    val zones: List<SketchPlanZone>,
    val stepByStepGuide: List<String>
)

sealed interface StudioPlanState {
    data object Idle : StudioPlanState
    data object Loading : StudioPlanState
    data class NotePlanReady(val plan: NotePlanResult) : StudioPlanState
    data class SketchPlanReady(val plan: SketchPlanResult) : StudioPlanState
    data class Error(val message: String) : StudioPlanState
}

class AiStudioViewModel : ViewModel() {

    private val generalSystemInstruction = content {
        text(
            "You are Inkfolio Studio AI assisting inside the user's active Notes or Sketch editor. " +
                "Provide clear, creative, accurate, and concise help."
        )
    }

    private val primaryGeneralModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.PRIMARY_TEXT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = generalSystemInstruction
        )
    }

    private val fallbackGeneralModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = generalSystemInstruction
        )
    }

    private val notePlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Concise title for the note"),
                "summary" to Schema.string(description = "Short 1-2 sentence overview"),
                "sections" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "heading" to Schema.string(description = "Section heading"),
                            "body" to Schema.string(description = "Rich paragraph content"),
                            "keywords" to Schema.array(
                                items = Schema.string(),
                                description = "1 to 3 key words in body to highlight"
                            )
                        )
                    ),
                    description = "2 to 4 structured note sections"
                ),
                "actionTasks" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 5 actionable checklist tasks"
                )
            )
        )
    }

    private val primaryNotePlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.PRIMARY_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = notePlanSchema
                maxOutputTokens = AiFailover.STRUCTURED_JSON_MAX_OUTPUT_TOKENS
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackNotePlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = notePlanSchema
                maxOutputTokens = AiFailover.STRUCTURED_JSON_MAX_OUTPUT_TOKENS
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val sketchPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Diagram title"),
                "conceptSummary" to Schema.string(description = "Overview of the visual diagram layout"),
                "zones" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "zoneName" to Schema.string(description = "Node or area label"),
                            "placementHint" to Schema.string(description = "Where to draw on canvas (e.g. Top Left, Center)"),
                            "suggestedColor" to Schema.string(description = "Suggested pen color (e.g. Cobalt, Coral, Emerald, Gold)"),
                            "details" to Schema.string(description = "What shapes or arrows to draw here")
                        )
                    ),
                    description = "3 to 5 visual zones on the canvas"
                ),
                "stepByStepGuide" to Schema.array(
                    items = Schema.string(),
                    description = "Sequential steps for sketching the diagram"
                )
            )
        )
    }

    private val primarySketchPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.PRIMARY_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sketchPlanSchema
                maxOutputTokens = AiFailover.STRUCTURED_JSON_MAX_OUTPUT_TOKENS
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackSketchPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiFailover.FALLBACK_TEXT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sketchPlanSchema
                maxOutputTokens = AiFailover.STRUCTURED_JSON_MAX_OUTPUT_TOKENS
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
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

    private val _imageState = MutableStateFlow<StudioImageState>(StudioImageState.Idle)
    val imageState: StateFlow<StudioImageState> = _imageState.asStateFlow()

    private val _planState = MutableStateFlow<StudioPlanState>(StudioPlanState.Idle)
    val planState: StateFlow<StudioPlanState> = _planState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _chatStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val chatStreamState: StateFlow<AiStreamState> = _chatStreamState.asStateFlow()

    private var activeChatMode: StudioAiMode? = null

    fun ensureMode(mode: StudioAiMode) {
        if (activeChatMode != mode) {
            activeChatMode = mode
            _chatMessages.value = emptyList()
            _chatStreamState.value = AiStreamState.Idle
            _planState.value = StudioPlanState.Idle
        }
    }

    fun generateImage(prompt: String, mode: StudioAiMode) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _imageState.value = StudioImageState.Loading("Generating image with Gemini (30–60s)…")
            val styledPrompt = if (mode == StudioAiMode.SKETCH) {
                "Clean, high-contrast editorial diagram or line-art illustration on warm light paper, clear shapes for sketching reference: $clean"
            } else {
                "Editorial studio illustration with rich color and warm clarity: $clean"
            }
            try {
                val generated = withTimeout(AiFailover.IMAGE_TIMEOUT_MS) {
                    val response = imageModel.generateContent(styledPrompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts
                        ?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                        ?.image
                }
                if (generated != null) {
                    _imageState.value = StudioImageState.Success(
                        bitmap = generated,
                        analysisText = null,
                        promptOrLabel = clean
                    )
                } else {
                    _imageState.value = StudioImageState.Error("No image was returned by Gemini.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageState.value = StudioImageState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageState.value = StudioImageState.Error(
                    AiFailover.formatAiErrorMessage(e, "Image generation failed.")
                )
            }
        }
    }

    fun analyzePickedImage(bitmap: Bitmap, instruction: String, mode: StudioAiMode) {
        val cleanInstruction = instruction.trim().ifBlank {
            if (mode == StudioAiMode.NOTES) {
                "Extract any visible text, summarize key details, and write a clean paragraph ready for notes."
            } else {
                "Describe the composition, key shapes, and color palette so I can sketch or trace this clearly."
            }
        }
        viewModelScope.launch {
            _imageState.value = StudioImageState.Loading("Analyzing selected photo…")
            try {
                val reply = AiFailover.runWithFallback(
                    tag = TAG,
                    primary = primaryGeneralModel,
                    fallback = fallbackGeneralModel
                ) { activeModel ->
                    val response = activeModel.generateContent(
                        content {
                            image(bitmap)
                            text(cleanInstruction)
                        }
                    )
                    response.text
                }
                if (!reply.isNullOrBlank()) {
                    _imageState.value = StudioImageState.Success(
                        bitmap = bitmap,
                        analysisText = reply.trim(),
                        promptOrLabel = "Photo Analysis"
                    )
                } else {
                    _imageState.value = StudioImageState.Error("AI returned an empty analysis.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Photo analysis timed out", e)
                _imageState.value = StudioImageState.Error("Photo analysis timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo analysis failed", e)
                _imageState.value = StudioImageState.Error(
                    AiFailover.formatAiErrorMessage(e, "Photo analysis failed.")
                )
            }
        }
    }

    fun analyzeCurrentImageAgain(bitmap: Bitmap, instruction: String) {
        analyzePickedImage(bitmap, instruction, activeChatMode ?: StudioAiMode.NOTES)
    }

    fun generateNotePlan(topic: String, currentTitle: String, currentText: String) {
        val cleanTopic = topic.trim().ifBlank {
            currentTitle.ifBlank { "Organize and expand my note into clear sections and tasks" }
        }
        viewModelScope.launch {
            _planState.value = StudioPlanState.Loading
            try {
                val prompt = buildString {
                    append("Create a rich, practical structured note plan for: ").append(cleanTopic).append("\n")
                    if (currentTitle.isNotBlank() || currentText.isNotBlank()) {
                        append("Current Note Title: ").append(currentTitle).append("\n")
                        append("Current Note Draft: ").append(currentText.take(1500))
                    }
                }
                val jsonString = AiFailover.runWithFallback(
                    tag = TAG,
                    primary = primaryNotePlanModel,
                    fallback = fallbackNotePlanModel
                ) { activeModel ->
                    val buffer = StringBuilder()
                    activeModel.generateContentStream(prompt).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) buffer.append(piece)
                    }
                    buffer.toString().trim().takeIf { it.isNotEmpty() }
                } ?: throw IllegalStateException("Model returned empty plan JSON.")

                val obj = JSONObject(jsonString)
                val title = obj.optString("title", cleanTopic)
                val summary = obj.optString("summary", "")
                val sectionsArr = obj.optJSONArray("sections")
                val sections = mutableListOf<NotePlanSection>()
                if (sectionsArr != null) {
                    for (i in 0 until sectionsArr.length()) {
                        val s = sectionsArr.optJSONObject(i) ?: continue
                        val kwArr = s.optJSONArray("keywords")
                        val keywords = mutableListOf<String>()
                        if (kwArr != null) {
                            for (k in 0 until kwArr.length()) {
                                val kw = kwArr.optString(k, "").trim()
                                if (kw.isNotEmpty()) keywords.add(kw)
                            }
                        }
                        sections.add(
                            NotePlanSection(
                                heading = s.optString("heading", "Section ${i + 1}"),
                                body = s.optString("body", ""),
                                keywords = keywords
                            )
                        )
                    }
                }
                val tasksArr = obj.optJSONArray("actionTasks")
                val tasks = mutableListOf<String>()
                if (tasksArr != null) {
                    for (i in 0 until tasksArr.length()) {
                        val t = tasksArr.optString(i, "").trim()
                        if (t.isNotEmpty()) tasks.add(t)
                    }
                }

                _planState.value = StudioPlanState.NotePlanReady(
                    NotePlanResult(
                        title = title,
                        summary = summary,
                        sections = sections,
                        actionTasks = tasks
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Note plan timed out", e)
                _planState.value = StudioPlanState.Error("Note planning timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Note planning failed", e)
                _planState.value = StudioPlanState.Error(
                    AiFailover.formatAiErrorMessage(e, "Failed to generate note plan.")
                )
            }
        }
    }

    fun generateSketchPlan(
        goal: String,
        diagramTitle: String,
        currentCanvasBitmap: Bitmap? = null
    ) {
        val cleanGoal = goal.trim().ifBlank {
            diagramTitle.ifBlank { "Clear visual flowchart or mind map layout" }
        }
        viewModelScope.launch {
            _planState.value = StudioPlanState.Loading
            try {
                val jsonString = AiFailover.runWithFallback(
                    tag = TAG,
                    primary = primarySketchPlanModel,
                    fallback = fallbackSketchPlanModel
                ) { activeModel ->
                    val buffer = StringBuilder()
                    val stream = if (currentCanvasBitmap != null) {
                        activeModel.generateContentStream(
                            content {
                                image(currentCanvasBitmap)
                                text(
                                    "Look at this user sketch titled \"$diagramTitle\". " +
                                        "Create an improved structured visual diagram plan and next drawing steps for: $cleanGoal"
                                )
                            }
                        )
                    } else {
                        activeModel.generateContentStream(
                            "Create a structured visual diagram layout plan and drawing guide for: $cleanGoal (title: \"$diagramTitle\")"
                        )
                    }
                    stream.collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) buffer.append(piece)
                    }
                    buffer.toString().trim().takeIf { it.isNotEmpty() }
                } ?: throw IllegalStateException("Model returned empty sketch plan.")

                val obj = JSONObject(jsonString)
                val title = obj.optString("title", cleanGoal)
                val conceptSummary = obj.optString("conceptSummary", "")
                val zonesArr = obj.optJSONArray("zones")
                val zones = mutableListOf<SketchPlanZone>()
                if (zonesArr != null) {
                    for (i in 0 until zonesArr.length()) {
                        val z = zonesArr.optJSONObject(i) ?: continue
                        zones.add(
                            SketchPlanZone(
                                zoneName = z.optString("zoneName", "Zone ${i + 1}"),
                                placementHint = z.optString("placementHint", "Center"),
                                suggestedColor = z.optString("suggestedColor", "Cobalt"),
                                details = z.optString("details", "")
                            )
                        )
                    }
                }
                val guideArr = obj.optJSONArray("stepByStepGuide")
                val steps = mutableListOf<String>()
                if (guideArr != null) {
                    for (i in 0 until guideArr.length()) {
                        val st = guideArr.optString(i, "").trim()
                        if (st.isNotEmpty()) steps.add(st)
                    }
                }

                _planState.value = StudioPlanState.SketchPlanReady(
                    SketchPlanResult(
                        title = title,
                        conceptSummary = conceptSummary,
                        zones = zones,
                        stepByStepGuide = steps
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Sketch plan timed out", e)
                _planState.value = StudioPlanState.Error("Sketch planning timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sketch planning failed", e)
                _planState.value = StudioPlanState.Error(
                    AiFailover.formatAiErrorMessage(e, "Failed to generate sketch plan.")
                )
            }
        }
    }

    fun sendScopedChat(
        rawPrompt: String,
        mode: StudioAiMode,
        contextDetails: String,
        attachedBitmap: Bitmap? = null
    ) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return
        if (_chatStreamState.value is AiStreamState.Loading || _chatStreamState.value is AiStreamState.Streaming) {
            return
        }

        val now = Date()
        val shortTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        val fullTime = SimpleDateFormat("EEEE, MMM d, yyyy 'at' h:mm a z", Locale.getDefault()).format(now)

        val prior = _chatMessages.value
        _chatMessages.value = prior + AiChatMessage(
            isUser = true,
            text = trimmed,
            timestampLabel = shortTime
        )

        viewModelScope.launch {
            _chatStreamState.value = AiStreamState.Loading
            val accumulated = StringBuilder()
            val modeLabel = if (mode == StudioAiMode.NOTES) "Rich Notes Editor" else "Sketch Diagram Canvas"
            val promptWithContext = buildString {
                append("[Current Local Time: ").append(fullTime).append("]\n")
                append("[Active Studio Mode: ").append(modeLabel).append("]\n")
                if (contextDetails.isNotBlank()) {
                    append("[Active Document Context: ").append(contextDetails.take(1500)).append("]\n")
                }
                append("User request: ").append(trimmed)
            }

            try {
                AiFailover.runWithFallback(
                    tag = TAG,
                    primary = primaryGeneralModel,
                    fallback = fallbackGeneralModel,
                    onBeforeFallback = {
                        accumulated.clear()
                        _chatStreamState.value = AiStreamState.Loading
                    }
                ) { activeModel ->
                    val history = prior.takeLast(10).map { msg ->
                        content(role = if (msg.isUser) "user" else "model") { text(msg.text) }
                    }
                    val stream = if (attachedBitmap != null) {
                        activeModel.generateContentStream(
                            content {
                                image(attachedBitmap)
                                text(promptWithContext)
                            }
                        )
                    } else {
                        activeModel.startChat(history = history).sendMessageStream(promptWithContext)
                    }
                    stream.collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            _chatStreamState.value = AiStreamState.Streaming(accumulated.toString())
                        }
                    }
                }

                val reply = accumulated.toString().trim()
                if (reply.isNotEmpty()) {
                    val replyTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    _chatMessages.value = _chatMessages.value + AiChatMessage(
                        isUser = false,
                        text = reply,
                        timestampLabel = replyTime
                    )
                    _chatStreamState.value = AiStreamState.Idle
                } else {
                    _chatStreamState.value = AiStreamState.Error("Model returned an empty reply.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Scoped AI chat timed out", e)
                _chatStreamState.value = AiStreamState.Error("Chat timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scoped AI chat failed", e)
                _chatStreamState.value = AiStreamState.Error(
                    AiFailover.formatAiErrorMessage(e, "AI chat failed.")
                )
            }
        }
    }

    fun clearScopedChat() {
        _chatMessages.value = emptyList()
        _chatStreamState.value = AiStreamState.Idle
    }

    private companion object {
        const val TAG = "AiStudioVM"
    }
}
