package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.AiStudioViewModel
import com.example.ai.NotePlanResult
import com.example.ai.StudioAiMode
import com.example.ai.StudioAiTab
import com.example.model.RichNote
import com.example.model.StyledSpanRecord
import com.example.ui.components.StudioAiSheet
import com.example.ui.components.StudioColorPickerDialog
import com.example.ui.theme.HighlightColorSwatches
import com.example.ui.theme.InkColorSwatches
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.util.ActiveTextStyle
import com.example.util.RichTextEngine
import com.example.util.RichTextVisualTransformation
import com.example.viewmodel.UiState
import kotlin.math.roundToInt

private enum class ColorDockMode {
    INK,
    HIGHLIGHT
}

@Composable
fun NotesScreen(
    notesState: UiState<List<RichNote>>,
    createTrigger: Int = 0,
    onSaveNote: (noteId: String?, title: String, plainText: String, spans: List<StyledSpanRecord>, accentColorHex: Long, onSaved: (String) -> Unit) -> Unit,
    onDeleteNote: (String) -> Unit,
    onShareNoteAsNotification: (title: String, body: String) -> Unit,
    onAddTodoTask: (title: String, note: String?, category: String) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit = {},
    aiStudioViewModel: AiStudioViewModel = viewModel()
) {
    var editingNote by remember { mutableStateOf<RichNote?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var handledCreateTrigger by remember { mutableIntStateOf(createTrigger) }

    LaunchedEffect(createTrigger) {
        if (createTrigger > handledCreateTrigger) {
            handledCreateTrigger = createTrigger
            editingNote = null
            isCreatingNew = true
        }
    }

    if (editingNote != null || isCreatingNew) {
        RichNoteEditor(
            initialNote = editingNote,
            onBack = {
                editingNote = null
                isCreatingNew = false
            },
            onSave = { id, title, text, spans, accent, onDone ->
                onSaveNote(id, title, text, spans, accent) { savedId ->
                    onDone(savedId)
                }
            },
            onShareToNotify = { title, text ->
                onShareNoteAsNotification(title, text)
            },
            onAddTodoTask = onAddTodoTask,
            onShowMessage = onShowMessage,
            aiStudioViewModel = aiStudioViewModel
        )
    } else {
        NotesLibraryView(
            notesState = notesState,
            onCreateNew = {
                editingNote = null
                isCreatingNew = true
            },
            onOpenNote = { note ->
                editingNote = note
                isCreatingNew = false
            },
            onDeleteNote = onDeleteNote,
            onShareNoteAsNotification = onShareNoteAsNotification
        )
    }
}

@Composable
private fun NotesLibraryView(
    notesState: UiState<List<RichNote>>,
    onCreateNew: () -> Unit,
    onOpenNote: (RichNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onShareNoteAsNotification: (String, String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (notesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = notesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                val notes = notesState.data
                if (notes.isEmpty()) {
                    EmptyStudioState(
                        icon = Icons.AutoMirrored.Filled.Notes,
                        title = stringResource(R.string.notes_empty_title),
                        subtitle = stringResource(R.string.notes_empty_subtitle),
                        actionLabel = "New Rich Note",
                        onAction = onCreateNew
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(notes, key = { it.id }) { note ->
                            NoteSummaryCard(
                                note = note,
                                onClick = { onOpenNote(note) },
                                onDelete = { onDeleteNote(note.id) },
                                onShare = {
                                    onShareNoteAsNotification(
                                        note.title.ifBlank { "Inkfolio Note" },
                                        note.plainText
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateNew,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("new_note_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create rich note")
        }
    }
}

@Composable
private fun NoteSummaryCard(
    note: RichNote,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val parsedSpans = remember(note.spans) { note.parsedSpans() }
    val defaultInk = MaterialTheme.colorScheme.onSurface
    val previewAnnotated = remember(note.plainText, parsedSpans, defaultInk) {
        RichTextEngine.buildStyledAnnotatedString(
            plainText = note.plainText.ifBlank { "Empty paragraph" },
            spans = parsedSpans,
            defaultInkColor = defaultInk
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("note_card_${note.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(132.dp)
                    .background(Color(note.accentColorHex))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = note.title.ifBlank { "Untitled Paragraph" },
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Share note as notification",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete note",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = previewAnnotated,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val wordCount = note.plainText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                    val highlightCount = parsedSpans.count { it.highlightColorHex != ActiveTextStyle.NO_HIGHLIGHT_HEX }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (highlightCount > 0) {
                                "$wordCount words • ${parsedSpans.size} styled • $highlightCount highlighted"
                            } else {
                                "$wordCount words • ${parsedSpans.size} styled spans"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RichNoteEditor(
    initialNote: RichNote?,
    onBack: () -> Unit,
    onSave: (noteId: String?, title: String, plainText: String, spans: List<StyledSpanRecord>, accentColorHex: Long, onDone: (String) -> Unit) -> Unit,
    onShareToNotify: (String, String) -> Unit,
    onAddTodoTask: (title: String, note: String?, category: String) -> Unit,
    onShowMessage: (String) -> Unit,
    aiStudioViewModel: AiStudioViewModel
) {
    BackHandler { onBack() }

    var currentNoteId by remember(initialNote?.id) { mutableStateOf(initialNote?.id) }
    var title by remember(initialNote?.id) { mutableStateOf(initialNote?.title.orEmpty()) }
    var accentColorHex by remember(initialNote?.id) {
        mutableLongStateOf(initialNote?.accentColorHex ?: InkColorSwatches[2].colorHex)
    }
    var spans by remember(initialNote?.id) {
        mutableStateOf(initialNote?.parsedSpans().orEmpty())
    }
    var textValue by remember(initialNote?.id) {
        val text = initialNote?.plainText.orEmpty()
        mutableStateOf(TextFieldValue(text = text, selection = TextRange(text.length)))
    }
    var activeStyle by remember { mutableStateOf(ActiveTextStyle()) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var colorDockMode by remember { mutableStateOf(ColorDockMode.INK) }
    var showSizeSlider by remember { mutableStateOf(false) }
    var showCustomColorPickerFor by remember { mutableStateOf<ColorDockMode?>(null) }
    var activeAiTab by remember { mutableStateOf<StudioAiTab?>(null) }

    val defaultInkColor = MaterialTheme.colorScheme.onSurface
    val visualTransformation = remember(spans, defaultInkColor) {
        RichTextVisualTransformation(spans = spans, defaultInkColor = defaultInkColor)
    }

    // Keep activeStyle synced when user moves cursor without selection
    LaunchedEffect(textValue.selection, textValue.text) {
        if (textValue.selection.collapsed && textValue.text.isNotEmpty()) {
            val probe = textValue.selection.start.coerceIn(0, textValue.text.length)
            activeStyle = RichTextEngine.styleAtOffset(spans, probe)
        }
    }

    val targetRange: IntRange? = remember(textValue) {
        val sel = textValue.selection
        if (!sel.collapsed) {
            minOf(sel.start, sel.end) until maxOf(sel.start, sel.end)
        } else {
            RichTextEngine.findWordRangeAtCursor(textValue.text, sel.start)
        }
    }

    fun applyStyleChange(transform: (ActiveTextStyle) -> ActiveTextStyle) {
        activeStyle = transform(activeStyle)
        val range = targetRange
        if (range != null && range.last >= range.first) {
            spans = RichTextEngine.applyStyleToRange(
                spans = spans,
                textLength = textValue.text.length,
                rangeStart = range.first,
                rangeEnd = range.last + 1,
                transform = transform
            )
            hasUnsavedChanges = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Editor Top Action Bar
        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to notes"
                        )
                    }
                    Text(
                        text = if (hasUnsavedChanges) "Editing • Unsaved" else "Rich Paragraph Studio",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = {
                            if (textValue.text.isNotBlank()) {
                                onShareToNotify(title.ifBlank { "Inkfolio Note" }, textValue.text)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Share note as custom notification"
                        )
                    }
                    Button(
                        onClick = {
                            onSave(currentNoteId, title, textValue.text, spans, accentColorHex) { savedId ->
                                currentNoteId = savedId
                                hasUnsavedChanges = false
                            }
                        },
                        modifier = Modifier.testTag("save_note_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }
        }

        // Direct AI Studio Strip for Notes (Image | Plan | Chat)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = { activeAiTab = StudioAiTab.IMAGE },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("notes_ai_image_button")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("AI Image", style = MaterialTheme.typography.labelLarge)
            }
            FilledTonalButton(
                onClick = { activeAiTab = StudioAiTab.PLAN },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("notes_ai_plan_button")
            ) {
                Icon(Icons.Default.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("AI Plan", style = MaterialTheme.typography.labelLarge)
            }
            FilledTonalButton(
                onClick = { activeAiTab = StudioAiTab.CHAT },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("notes_ai_chat_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("AI Chat", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Scrollable Paper Canvas
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(120)
                    hasUnsavedChanges = true
                },
                placeholder = {
                    Text(
                        "Heading or Note Title…",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input")
            )

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    if (textValue.text.isEmpty()) {
                        Text(
                            text = "Type your paragraph here…\nSelect any word or place the cursor on a word, then pick a color or tap A+ / A- / H1 / Sentence below.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                    BasicTextField(
                        value = textValue,
                        onValueChange = { next ->
                            val oldText = textValue.text
                            val newText = next.text
                            if (oldText != newText) {
                                spans = RichTextEngine.adjustSpansForTextEdit(
                                    oldText = oldText,
                                    newText = newText,
                                    oldSpans = spans,
                                    activeStyle = activeStyle
                                )
                                hasUnsavedChanges = true
                            }
                            textValue = next
                        },
                        visualTransformation = visualTransformation,
                        textStyle = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 26.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .testTag("note_paragraph_input")
                    )
                }
            }
        }

        // Formatting Studio Dock
        Surface(
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Target Word Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val targetLabel = when {
                        !textValue.selection.collapsed -> {
                            val len = kotlin.math.abs(textValue.selection.end - textValue.selection.start)
                            "Styling $len selected characters"
                        }
                        targetRange != null -> {
                            val word = textValue.text.substring(targetRange)
                            "Word at cursor: \"$word\""
                        }
                        else -> "Styling next typed words"
                    }
                    Text(
                        text = targetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (targetRange != null && textValue.selection.collapsed) {
                        TextButton(
                            onClick = {
                                textValue = textValue.copy(
                                    selection = TextRange(targetRange.first, targetRange.last + 1)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Select Word", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Size & Heading Controls (A- / Size / Slider Toggle / A+ / H1 / H2 / H3 / Sentence / B / I)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            applyStyleChange {
                                it.copy(
                                    fontSizeSp = (it.fontSizeSp - 2).coerceAtLeast(ActiveTextStyle.MIN_FONT_SIZE_SP)
                                )
                            }
                        },
                        modifier = Modifier.testTag("decrease_font_button")
                    ) {
                        Icon(Icons.Default.TextDecrease, contentDescription = "Decrease word size")
                    }

                    Surface(
                        color = if (showSizeSlider) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showSizeSlider = !showSizeSlider }
                            .testTag("toggle_size_slider_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Toggle custom size slider",
                                modifier = Modifier.size(14.dp),
                                tint = if (showSizeSlider) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "${activeStyle.fontSizeSp}sp",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = {
                            applyStyleChange {
                                it.copy(
                                    fontSizeSp = (it.fontSizeSp + 2).coerceAtMost(ActiveTextStyle.MAX_FONT_SIZE_SP)
                                )
                            }
                        },
                        modifier = Modifier.testTag("increase_font_button")
                    ) {
                        Icon(Icons.Default.TextIncrease, contentDescription = "Increase word size")
                    }

                    FilterChip(
                        selected = activeStyle.fontSizeSp >= 26 && activeStyle.bold,
                        onClick = {
                            applyStyleChange { it.copy(fontSizeSp = 28, bold = true) }
                        },
                        label = { Text("H1") }
                    )
                    FilterChip(
                        selected = activeStyle.fontSizeSp in 20..25 && activeStyle.bold,
                        onClick = {
                            applyStyleChange { it.copy(fontSizeSp = 22, bold = true) }
                        },
                        label = { Text("H2") }
                    )
                    FilterChip(
                        selected = activeStyle.fontSizeSp in 18..19,
                        onClick = {
                            applyStyleChange { it.copy(fontSizeSp = 18, bold = true) }
                        },
                        label = { Text("H3") }
                    )
                    FilterChip(
                        selected = activeStyle.fontSizeSp == 16 && !activeStyle.bold,
                        onClick = {
                            applyStyleChange { it.copy(fontSizeSp = 16, bold = false) }
                        },
                        label = { Text("Sentence") }
                    )
                    FilterChip(
                        selected = activeStyle.fontSizeSp <= 13,
                        onClick = {
                            applyStyleChange { it.copy(fontSizeSp = 13, bold = false) }
                        },
                        label = { Text("Small") }
                    )

                    FilledTonalIconButton(
                        onClick = { applyStyleChange { it.copy(bold = !it.bold) } }
                    ) {
                        Icon(
                            Icons.Default.FormatBold,
                            contentDescription = "Toggle bold",
                            tint = if (activeStyle.bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { applyStyleChange { it.copy(italic = !it.italic) } }
                    ) {
                        Icon(
                            Icons.Default.FormatItalic,
                            contentDescription = "Toggle italic",
                            tint = if (activeStyle.italic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Expandable Custom Size Slider (10sp - 56sp)
                AnimatedVisibility(visible = showSizeSlider) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "10sp",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = activeStyle.fontSizeSp.toFloat(),
                            onValueChange = { nextSize ->
                                applyStyleChange {
                                    it.copy(
                                        fontSizeSp = nextSize.roundToInt().coerceIn(
                                            ActiveTextStyle.MIN_FONT_SIZE_SP,
                                            ActiveTextStyle.MAX_FONT_SIZE_SP
                                        )
                                    )
                                }
                            },
                            valueRange = ActiveTextStyle.MIN_FONT_SIZE_SP.toFloat()..ActiveTextStyle.MAX_FONT_SIZE_SP.toFloat(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_font_size_slider")
                        )
                        Text(
                            text = "56sp",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Ink vs Highlight Mode Switcher + Swatches + Custom Color Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = colorDockMode == ColorDockMode.INK,
                        onClick = { colorDockMode = ColorDockMode.INK },
                        label = { Text("Ink") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.FormatColorText,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("mode_ink_chip")
                    )
                    FilterChip(
                        selected = colorDockMode == ColorDockMode.HIGHLIGHT,
                        onClick = { colorDockMode = ColorDockMode.HIGHLIGHT },
                        label = { Text("Highlight") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.FormatColorFill,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("mode_highlight_chip")
                    )

                    Spacer(Modifier.weight(1f))

                    // Current active Ink + Highlight preview badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeStyle.highlightColorHex != ActiveTextStyle.NO_HIGHLIGHT_HEX) {
                            Color(activeStyle.highlightColorHex)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Aa",
                            color = Color(activeStyle.colorHex),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (colorDockMode == ColorDockMode.INK) {
                        val isCustomInk = InkColorSwatches.none { it.colorHex == activeStyle.colorHex }
                        // Custom Color Picker Trigger
                        CustomColorCircleButton(
                            isSelected = isCustomInk,
                            selectedColor = if (isCustomInk) Color(activeStyle.colorHex) else null,
                            contentDesc = "Open custom word ink color picker",
                            testTag = "custom_ink_color_button",
                            onClick = { showCustomColorPickerFor = ColorDockMode.INK }
                        )
                        InkColorSwatches.forEach { swatch ->
                            val isSelected = activeStyle.colorHex == swatch.colorHex
                            SwatchCircleButton(
                                color = swatch.color,
                                isSelected = isSelected,
                                contentDesc = "Word color ${swatch.name}",
                                testTag = "word_color_${swatch.name.lowercase()}",
                                onClick = {
                                    accentColorHex = swatch.colorHex
                                    applyStyleChange { it.copy(colorHex = swatch.colorHex) }
                                }
                            )
                        }
                    } else {
                        // Clear Highlight Chip
                        FilterChip(
                            selected = activeStyle.highlightColorHex == ActiveTextStyle.NO_HIGHLIGHT_HEX,
                            onClick = {
                                applyStyleChange { it.copy(highlightColorHex = ActiveTextStyle.NO_HIGHLIGHT_HEX) }
                            },
                            label = { Text("None") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.FormatColorReset,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("clear_highlight_chip")
                        )
                        val isCustomHighlight = activeStyle.highlightColorHex != ActiveTextStyle.NO_HIGHLIGHT_HEX &&
                            HighlightColorSwatches.none { it.colorHex == activeStyle.highlightColorHex }
                        CustomColorCircleButton(
                            isSelected = isCustomHighlight,
                            selectedColor = if (isCustomHighlight) Color(activeStyle.highlightColorHex) else null,
                            contentDesc = "Open custom word highlight color picker",
                            testTag = "custom_highlight_color_button",
                            onClick = { showCustomColorPickerFor = ColorDockMode.HIGHLIGHT }
                        )
                        HighlightColorSwatches.forEach { swatch ->
                            val isSelected = activeStyle.highlightColorHex == swatch.colorHex
                            SwatchCircleButton(
                                color = swatch.color,
                                isSelected = isSelected,
                                contentDesc = "Word highlight ${swatch.name}",
                                testTag = "word_highlight_${swatch.name.lowercase().replace(" ", "_")}",
                                onClick = {
                                    applyStyleChange { it.copy(highlightColorHex = swatch.colorHex) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val pickerMode = showCustomColorPickerFor
    if (pickerMode != null) {
        StudioColorPickerDialog(
            title = if (pickerMode == ColorDockMode.INK) "Custom Word Ink" else "Custom Highlighter",
            initialColorHex = if (pickerMode == ColorDockMode.INK) {
                activeStyle.colorHex
            } else {
                activeStyle.highlightColorHex
            },
            isHighlightMode = pickerMode == ColorDockMode.HIGHLIGHT,
            onDismiss = { showCustomColorPickerFor = null },
            onColorSelected = { chosenHex ->
                if (pickerMode == ColorDockMode.INK) {
                    accentColorHex = chosenHex
                    applyStyleChange { it.copy(colorHex = chosenHex) }
                } else {
                    applyStyleChange { it.copy(highlightColorHex = chosenHex) }
                }
                showCustomColorPickerFor = null
            }
        )
    }

    val openAiTab = activeAiTab
    if (openAiTab != null) {
        StudioAiSheet(
            mode = StudioAiMode.NOTES,
            initialTab = openAiTab,
            aiStudioViewModel = aiStudioViewModel,
            documentTitle = title,
            documentContextText = textValue.text,
            onInsertTextToNote = { snippet ->
                val cleanSnippet = snippet.trim()
                if (cleanSnippet.isNotEmpty()) {
                    val oldText = textValue.text
                    val separator = if (oldText.isBlank()) "" else "\n\n"
                    val newText = oldText + separator + cleanSnippet
                    spans = RichTextEngine.adjustSpansForTextEdit(
                        oldText = oldText,
                        newText = newText,
                        oldSpans = spans,
                        activeStyle = ActiveTextStyle()
                    )
                    textValue = TextFieldValue(
                        text = newText,
                        selection = TextRange(newText.length)
                    )
                    hasUnsavedChanges = true
                }
            },
            onInsertPlanToNote = { plan ->
                val (updatedText, updatedSpans) = appendStyledNotePlan(
                    existingText = textValue.text,
                    existingSpans = spans,
                    plan = plan
                )
                if (title.isBlank() && plan.title.isNotBlank()) {
                    title = plan.title.take(120)
                }
                spans = updatedSpans
                textValue = TextFieldValue(
                    text = updatedText,
                    selection = TextRange(updatedText.length)
                )
                hasUnsavedChanges = true
            },
            onSendTasksToTodos = { tasks ->
                tasks.forEach { taskTitle ->
                    onAddTodoTask(taskTitle, "From AI Note Plan", "Work")
                }
            },
            onShowToast = onShowMessage,
            onDismiss = { activeAiTab = null }
        )
    }
}

private fun appendStyledNotePlan(
    existingText: String,
    existingSpans: List<StyledSpanRecord>,
    plan: NotePlanResult
): Pair<String, List<StyledSpanRecord>> {
    val sb = StringBuilder(existingText)
    val addedSpans = existingSpans.toMutableList()
    val cobaltHex = InkColorSwatches[2].colorHex
    val emeraldHex = InkColorSwatches[4].colorHex
    val sunbeamHighlight = HighlightColorSwatches[0].colorHex

    if (sb.isNotBlank()) {
        sb.append("\n\n")
    }

    if (plan.title.isNotBlank()) {
        val h1Start = sb.length
        sb.append(plan.title)
        val h1End = sb.length
        addedSpans.add(
            StyledSpanRecord(
                start = h1Start,
                end = h1End,
                colorHex = cobaltHex,
                highlightColorHex = ActiveTextStyle.NO_HIGHLIGHT_HEX,
                fontSizeSp = 26,
                bold = true,
                italic = false
            )
        )
        sb.append("\n")
    }

    if (plan.summary.isNotBlank()) {
        sb.append(plan.summary).append("\n")
    }

    plan.sections.forEach { section ->
        sb.append("\n")
        val h2Start = sb.length
        sb.append(section.heading)
        val h2End = sb.length
        addedSpans.add(
            StyledSpanRecord(
                start = h2Start,
                end = h2End,
                colorHex = emeraldHex,
                highlightColorHex = ActiveTextStyle.NO_HIGHLIGHT_HEX,
                fontSizeSp = 20,
                bold = true,
                italic = false
            )
        )
        sb.append("\n")

        val bodyStart = sb.length
        sb.append(section.body)
        section.keywords.forEach { kw ->
            val trimmedKw = kw.trim()
            if (trimmedKw.isNotEmpty()) {
                val matchIdx = section.body.indexOf(trimmedKw, ignoreCase = true)
                if (matchIdx >= 0) {
                    addedSpans.add(
                        StyledSpanRecord(
                            start = bodyStart + matchIdx,
                            end = bodyStart + matchIdx + trimmedKw.length,
                            colorHex = cobaltHex,
                            highlightColorHex = sunbeamHighlight,
                            fontSizeSp = ActiveTextStyle.DEFAULT_FONT_SIZE_SP,
                            bold = true,
                            italic = false
                        )
                    )
                }
            }
        }
        sb.append("\n")
    }

    val fullText = sb.toString()
    val normalized = RichTextEngine.normalizeSpans(addedSpans, fullText.length)
    return fullText to normalized
}

@Composable
private fun SwatchCircleButton(
    color: Color,
    isSelected: Boolean,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    val checkTint = if (color.luminance() > 0.6f) Color(0xFF1B2230) else Color.White
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (isSelected) 34.dp else 28.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (isSelected) {
                        Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomColorCircleButton(
    isSelected: Boolean,
    selectedColor: Color?,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    val sweepBrush = remember {
        Brush.sweepGradient(
            colors = listOf(
                Color(0xFFD32F2F),
                Color(0xFFD97706),
                Color(0xFF1C7C54),
                Color(0xFF1E56D9),
                Color(0xFF7B2CBF),
                Color(0xFFD32F2F)
            )
        )
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (isSelected) 34.dp else 30.dp)
                .clip(CircleShape)
                .then(
                    if (selectedColor != null) {
                        Modifier.background(selectedColor)
                    } else {
                        Modifier.background(sweepBrush)
                    }
                )
                .border(
                    width = if (isSelected) 3.dp else 1.5.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun EmptyStudioState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(onClick = onAction) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}
