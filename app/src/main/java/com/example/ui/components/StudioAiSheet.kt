package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiChatMessage
import com.example.ai.AiStreamState
import com.example.ai.AiStudioViewModel
import com.example.ai.NotePlanResult
import com.example.ai.SketchPlanResult
import com.example.ai.StudioAiMode
import com.example.ai.StudioAiTab
import com.example.ai.StudioImageState
import com.example.ai.StudioPlanState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioAiSheet(
    mode: StudioAiMode,
    initialTab: StudioAiTab,
    aiStudioViewModel: AiStudioViewModel,
    documentTitle: String,
    documentContextText: String,
    onProvideSketchBitmap: (() -> Bitmap?)? = null,
    onInsertTextToNote: ((String) -> Unit)? = null,
    onInsertPlanToNote: ((NotePlanResult) -> Unit)? = null,
    onSendTasksToTodos: ((List<String>) -> Unit)? = null,
    onApplySketchUnderlay: ((Bitmap, String) -> Unit)? = null,
    onApplySuggestedTitle: ((String) -> Unit)? = null,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(mode) {
        aiStudioViewModel.ensureMode(mode)
    }

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val imageState by aiStudioViewModel.imageState.collectAsStateWithLifecycle()
    val planState by aiStudioViewModel.planState.collectAsStateWithLifecycle()
    val chatMessages by aiStudioViewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreamState by aiStudioViewModel.chatStreamState.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 670.dp)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val brandLogoBitmap = rememberAppBrandLogoBitmap()
                    AiBrandAvatar(
                        logoBitmap = brandLogoBitmap,
                        sizeDp = 36.dp,
                        borderWidthDp = 1.5.dp,
                        contentDescription = "Inkfolio AI logo"
                    )
                    Column {
                        Text(
                            text = if (mode == StudioAiMode.NOTES) "Notes AI Studio" else "Sketch AI Studio",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = documentTitle.ifBlank {
                                if (mode == StudioAiMode.NOTES) "Active Rich Paragraph" else "Active Sketch Canvas"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }

            // Mode Tabs: Image | Plan | Chat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioAiTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        StudioAiTab.IMAGE -> Icons.Default.Image
                        StudioAiTab.PLAN -> Icons.Default.EventNote
                        StudioAiTab.CHAT -> Icons.Default.ChatBubbleOutline
                    }
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("studio_ai_tab_${tab.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            when (activeTab) {
                StudioAiTab.IMAGE -> {
                    StudioAiImagePane(
                        mode = mode,
                        context = context,
                        imageState = imageState,
                        documentTitle = documentTitle,
                        documentContextText = documentContextText,
                        onGenerate = { prompt -> aiStudioViewModel.generateImage(prompt, mode) },
                        onAnalyzePhoto = { bmp, instr ->
                            aiStudioViewModel.analyzePickedImage(bmp, instr, mode)
                        },
                        onAnalyzeExistingBitmap = { bmp, instr ->
                            aiStudioViewModel.analyzeCurrentImageAgain(bmp, instr)
                        },
                        onInsertTextToNote = onInsertTextToNote,
                        onApplySketchUnderlay = onApplySketchUnderlay,
                        onShowToast = onShowToast,
                        scope = scope
                    )
                }
                StudioAiTab.PLAN -> {
                    StudioAiPlanPane(
                        mode = mode,
                        planState = planState,
                        documentTitle = documentTitle,
                        documentContextText = documentContextText,
                        onGenerateNotePlan = { topic ->
                            aiStudioViewModel.generateNotePlan(topic, documentTitle, documentContextText)
                        },
                        onGenerateSketchPlan = { goal, includeCanvas ->
                            val bmp = if (includeCanvas) onProvideSketchBitmap?.invoke() else null
                            aiStudioViewModel.generateSketchPlan(goal, documentTitle, bmp)
                        },
                        onInsertPlanToNote = { plan ->
                            onInsertPlanToNote?.invoke(plan)
                            onShowToast("Inserted structured plan into Note")
                            onDismiss()
                        },
                        onSendTasksToTodos = { tasks ->
                            onSendTasksToTodos?.invoke(tasks)
                            onShowToast("Added ${tasks.size} tasks to checklist")
                        },
                        onApplySuggestedTitle = onApplySuggestedTitle
                    )
                }
                StudioAiTab.CHAT -> {
                    StudioAiChatPane(
                        mode = mode,
                        messages = chatMessages,
                        streamState = chatStreamState,
                        hasCanvasSnapshot = onProvideSketchBitmap != null,
                        onSend = { prompt, attachCanvas ->
                            val bmp = if (attachCanvas) onProvideSketchBitmap?.invoke() else null
                            aiStudioViewModel.sendScopedChat(
                                rawPrompt = prompt,
                                mode = mode,
                                contextDetails = "Title=$documentTitle\n$documentContextText",
                                attachedBitmap = bmp
                            )
                        },
                        onClear = { aiStudioViewModel.clearScopedChat() },
                        onInsertToNote = onInsertTextToNote
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioAiImagePane(
    mode: StudioAiMode,
    context: Context,
    imageState: StudioImageState,
    documentTitle: String,
    documentContextText: String,
    onGenerate: (String) -> Unit,
    onAnalyzePhoto: (Bitmap, String) -> Unit,
    onAnalyzeExistingBitmap: (Bitmap, String) -> Unit,
    onInsertTextToNote: ((String) -> Unit)?,
    onApplySketchUnderlay: ((Bitmap, String) -> Unit)?,
    onShowToast: (String) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    var imagePrompt by remember {
        mutableStateOf(
            if (documentTitle.isNotBlank()) documentTitle else ""
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    decodeScaledBitmapFromUri(context, uri, 1280)
                }
                if (decoded != null) {
                    onAnalyzePhoto(decoded, imagePrompt)
                } else {
                    onShowToast("Could not load selected photo.")
                }
            }
        }
    }

    var bitmapToSave by remember { mutableStateOf<Bitmap?>(null) }
    val saveImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        val bmp = bitmapToSave
        if (uri != null && bmp != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                            out.flush()
                        } ?: error("Cannot open output stream.")
                    }
                }
                res.fold(
                    onSuccess = { onShowToast("Image saved to device") },
                    onFailure = { onShowToast(it.localizedMessage ?: "Failed to save image") }
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = imagePrompt,
            onValueChange = { imagePrompt = it.take(400) },
            label = {
                Text(
                    if (mode == StudioAiMode.SKETCH) {
                        "Describe diagram / sketch reference or photo question"
                    } else {
                        "Describe an illustration or photo question"
                    }
                )
            },
            placeholder = {
                Text(
                    if (mode == StudioAiMode.SKETCH) {
                        "e.g., Clean microservice architecture diagram or botanical line drawing"
                    } else {
                        "e.g., Warm watercolor desk scene for this article"
                    }
                )
            },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_ai_image_prompt_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val promptToUse = imagePrompt.ifBlank {
                        documentContextText.take(120).ifBlank { "Creative editorial studio artwork" }
                    }
                    onGenerate(promptToUse)
                },
                enabled = imageState !is StudioImageState.Loading,
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_ai_generate_image_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Generate")
            }
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = imageState !is StudioImageState.Loading,
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_ai_pick_photo_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick Photo")
            }
        }

        when (imageState) {
            is StudioImageState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (mode == StudioAiMode.SKETCH) {
                            "Generate a reference visual with Gemini or pick a photo—then pin it behind your canvas as a Tracing Layer or analyze it."
                        } else {
                            "Generate artwork with Gemini or pick a photo with Android Photo Picker to extract text and insert insights into your note."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is StudioImageState.Loading -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = imageState.statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is StudioImageState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = imageState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            is StudioImageState.Success -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = imageState.bitmap.asImageBitmap(),
                            contentDescription = imageState.promptOrLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )

                        if (!imageState.analysisText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = imageState.analysisText,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (mode == StudioAiMode.SKETCH && onApplySketchUnderlay != null) {
                                Button(
                                    onClick = {
                                        onApplySketchUnderlay(imageState.bitmap, imageState.promptOrLabel)
                                        onShowToast("Pinned as Tracing Layer under canvas")
                                    },
                                    modifier = Modifier.testTag("pin_sketch_underlay_button")
                                ) {
                                    Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Use as Trace Layer")
                                }
                            }
                            if (mode == StudioAiMode.NOTES && onInsertTextToNote != null) {
                                val textToInsert = imageState.analysisText
                                    ?: "Visual idea: ${imageState.promptOrLabel}"
                                Button(
                                    onClick = {
                                        onInsertTextToNote(textToInsert)
                                        onShowToast("Inserted into note")
                                    },
                                    modifier = Modifier.testTag("insert_image_text_note_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Insert into Note")
                                }
                            }
                            if (imageState.analysisText == null) {
                                FilledTonalButton(
                                    onClick = {
                                        onAnalyzeExistingBitmap(imageState.bitmap, imagePrompt)
                                    }
                                ) {
                                    Text("Describe Image")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    bitmapToSave = imageState.bitmap
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    saveImageLauncher.launch("Inkfolio_AI_$stamp.png")
                                }
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save PNG")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioAiPlanPane(
    mode: StudioAiMode,
    planState: StudioPlanState,
    documentTitle: String,
    documentContextText: String,
    onGenerateNotePlan: (String) -> Unit,
    onGenerateSketchPlan: (String, Boolean) -> Unit,
    onInsertPlanToNote: (NotePlanResult) -> Unit,
    onSendTasksToTodos: (List<String>) -> Unit,
    onApplySuggestedTitle: ((String) -> Unit)?
) {
    var topicInput by remember { mutableStateOf(documentTitle) }
    var includeCanvas by remember { mutableStateOf(mode == StudioAiMode.SKETCH) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = topicInput,
            onValueChange = { topicInput = it.take(300) },
            label = {
                Text(if (mode == StudioAiMode.NOTES) "Topic or planning goal" else "Diagram goal or layout request")
            },
            placeholder = {
                Text(
                    if (mode == StudioAiMode.NOTES) {
                        "e.g., Launch plan for Q1 app release with key milestones"
                    } else {
                        "e.g., Clean user onboarding flow with decision branches"
                    }
                )
            },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_ai_plan_input")
        )

        if (mode == StudioAiMode.SKETCH) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = includeCanvas,
                    onCheckedChange = { includeCanvas = it }
                )
                Text(
                    text = "Analyze my current canvas strokes when planning",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Button(
            onClick = {
                if (mode == StudioAiMode.NOTES) {
                    onGenerateNotePlan(topicInput.ifBlank { documentContextText.take(120) })
                } else {
                    onGenerateSketchPlan(topicInput, includeCanvas)
                }
            },
            enabled = planState !is StudioPlanState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_ai_generate_plan_button")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (mode == StudioAiMode.NOTES) "Create Note & Action Plan" else "Create Diagram Blueprint")
        }

        when (planState) {
            is StudioPlanState.Idle -> {
                Text(
                    text = if (mode == StudioAiMode.NOTES) {
                        "Generate a structured heading outline + action tasks and insert directly with colored keywords."
                    } else {
                        "Generate canvas zone recommendations, pen color suggestions, and drawing steps."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            is StudioPlanState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is StudioPlanState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = planState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            is StudioPlanState.NotePlanReady -> {
                val plan = planState.plan
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(plan.title, style = MaterialTheme.typography.titleLarge)
                        if (plan.summary.isNotBlank()) {
                            Text(
                                plan.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        plan.sections.forEach { sec ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(sec.heading, style = MaterialTheme.typography.titleMedium)
                                    Text(sec.body, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (plan.actionTasks.isNotEmpty()) {
                            Text("Suggested Tasks:", style = MaterialTheme.typography.labelLarge)
                            plan.actionTasks.forEach { task ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(task, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onInsertPlanToNote(plan) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("insert_plan_to_note_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Insert Note")
                            }
                            if (plan.actionTasks.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = { onSendTasksToTodos(plan.actionTasks) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("send_plan_tasks_button")
                                ) {
                                    Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Tasks")
                                }
                            }
                        }
                    }
                }
            }
            is StudioPlanState.SketchPlanReady -> {
                val plan = planState.plan
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(plan.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            if (onApplySuggestedTitle != null) {
                                TextButton(onClick = { onApplySuggestedTitle(plan.title) }) {
                                    Text("Use Title")
                                }
                            }
                        }
                        if (plan.conceptSummary.isNotBlank()) {
                            Text(
                                plan.conceptSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        plan.zones.forEach { zone ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "${zone.zoneName} • ${zone.placementHint} (${zone.suggestedColor})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(zone.details, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (plan.stepByStepGuide.isNotEmpty()) {
                            Text("Drawing Steps:", style = MaterialTheme.typography.labelLarge)
                            plan.stepByStepGuide.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioAiChatPane(
    mode: StudioAiMode,
    messages: List<AiChatMessage>,
    streamState: AiStreamState,
    hasCanvasSnapshot: Boolean,
    onSend: (String, Boolean) -> Unit,
    onClear: () -> Unit,
    onInsertToNote: ((String) -> Unit)?
) {
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var attachCanvas by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (messages.isEmpty() && streamState is AiStreamState.Idle) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val starters = if (mode == StudioAiMode.NOTES) {
                    listOf(
                        "Polish my paragraph tone",
                        "Suggest words to highlight",
                        "Summarize key points"
                    )
                } else {
                    listOf(
                        "How should I color-code this diagram?",
                        "Critique my sketch clarity",
                        "Suggest labels to add"
                    )
                }
                starters.forEach { q ->
                    AssistChip(onClick = { onSend(q, attachCanvas) }, label = { Text(q) })
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 330.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (msg.isUser) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            if (!msg.isUser) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = { clipboard.setText(AnnotatedString(msg.text)) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (mode == StudioAiMode.NOTES && onInsertToNote != null) {
                                        TextButton(
                                            onClick = { onInsertToNote(msg.text) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Insert", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (streamState) {
                is AiStreamState.Loading -> {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Thinking…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is AiStreamState.GeneratingImage -> {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Generating image…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Text(
                                text = streamState.partialText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                is AiStreamState.Error -> {
                    item {
                        Text(
                            text = streamState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                is AiStreamState.Idle -> Unit
            }
        }

        if (hasCanvasSnapshot) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = attachCanvas, onCheckedChange = { attachCanvas = it })
                    Text("Include current sketch image", style = MaterialTheme.typography.labelSmall)
                }
                if (messages.isNotEmpty()) {
                    TextButton(onClick = onClear) { Text("Clear") }
                }
            }
        }

        val busy = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(1000) },
                placeholder = { Text("Ask about this ${if (mode == StudioAiMode.NOTES) "note" else "sketch"}…") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_ai_chat_input")
            )
            FilledIconButton(
                onClick = {
                    val toSend = input.trim()
                    if (toSend.isNotEmpty() && !busy) {
                        input = ""
                        onSend(toSend, attachCanvas)
                    }
                },
                enabled = input.isNotBlank() && !busy,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("studio_ai_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}

private fun decodeScaledBitmapFromUri(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return try {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val largest = maxOf(w, h)
                if (largest > maxDim) {
                    val ratio = maxDim.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1)
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        if (raw.width > maxDim || raw.height > maxDim) {
            val ratio = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).toInt().coerceAtLeast(1),
                (raw.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            raw
        }
    } catch (_: Exception) {
        null
    }
}
