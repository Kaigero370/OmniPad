package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.AiStudioViewModel
import com.example.ai.StudioAiMode
import com.example.ai.StudioAiTab
import com.example.model.SketchDiagram
import com.example.model.StrokeRecord
import com.example.ui.components.StudioAiSheet
import com.example.ui.components.StudioColorPickerDialog
import com.example.ui.theme.DiagramPaperColors
import com.example.ui.theme.InkColorSwatches
import com.example.viewmodel.UiState
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class PenTool(
    val label: String,
    val widthDp: Float,
    val alpha: Float
) {
    FINE_PEN("Fine Pen", 3.5f, 1f),
    MARKER("Marker", 8f, 1f),
    BRUSH("Brush", 15f, 1f),
    HIGHLIGHTER("Highlight", 24f, 0.42f),
    ERASER("Eraser", 18f, 1f)
}

@Composable
fun SketchScreen(
    diagramsState: UiState<List<SketchDiagram>>,
    createTrigger: Int = 0,
    onSaveDiagram: (diagramId: String?, title: String, paperColorHex: Long, showGrid: Boolean, strokes: List<StrokeRecord>, onSaved: (String) -> Unit) -> Unit,
    onDeleteDiagram: (String) -> Unit,
    onShowMessage: (String) -> Unit = {},
    aiStudioViewModel: AiStudioViewModel = viewModel()
) {
    var editingDiagram by remember { mutableStateOf<SketchDiagram?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var handledCreateTrigger by remember { mutableIntStateOf(createTrigger) }

    LaunchedEffect(createTrigger) {
        if (createTrigger > handledCreateTrigger) {
            handledCreateTrigger = createTrigger
            editingDiagram = null
            isCreatingNew = true
        }
    }

    if (editingDiagram != null || isCreatingNew) {
        DiagramCanvasEditor(
            initialDiagram = editingDiagram,
            aiStudioViewModel = aiStudioViewModel,
            onBack = {
                editingDiagram = null
                isCreatingNew = false
            },
            onSave = onSaveDiagram,
            onShowMessage = onShowMessage
        )
    } else {
        DiagramsGalleryView(
            diagramsState = diagramsState,
            onCreateNew = {
                editingDiagram = null
                isCreatingNew = true
            },
            onOpenDiagram = { diagram ->
                editingDiagram = diagram
                isCreatingNew = false
            },
            onDeleteDiagram = onDeleteDiagram
        )
    }
}

@Composable
private fun DiagramsGalleryView(
    diagramsState: UiState<List<SketchDiagram>>,
    onCreateNew: () -> Unit,
    onOpenDiagram: (SketchDiagram) -> Unit,
    onDeleteDiagram: (String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (diagramsState) {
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
                        text = diagramsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                val diagrams = diagramsState.data
                if (diagrams.isEmpty()) {
                    EmptyStudioState(
                        icon = Icons.Default.Brush,
                        title = stringResource(R.string.sketch_empty_title),
                        subtitle = stringResource(R.string.sketch_empty_subtitle),
                        actionLabel = "Open Sketch Pad",
                        onAction = onCreateNew
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 164.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(diagrams, key = { it.id }) { diagram ->
                            DiagramGalleryCard(
                                diagram = diagram,
                                onClick = { onOpenDiagram(diagram) },
                                onDelete = { onDeleteDiagram(diagram.id) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateNew,
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("new_diagram_fab")
        ) {
            Icon(Icons.Default.Draw, contentDescription = "Create new pen diagram")
        }
    }
}

@Composable
private fun DiagramGalleryCard(
    diagram: SketchDiagram,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val strokes = remember(diagram.strokes) { diagram.parsedStrokes() }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("diagram_card_${diagram.id}")
    ) {
        Column {
            DiagramPreviewCanvas(
                diagram = diagram,
                strokes = strokes,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = diagram.title.ifBlank { "Untitled Diagram" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strokes.size} strokes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete diagram",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagramCanvasEditor(
    initialDiagram: SketchDiagram?,
    aiStudioViewModel: AiStudioViewModel,
    onBack: () -> Unit,
    onSave: (diagramId: String?, title: String, paperColorHex: Long, showGrid: Boolean, strokes: List<StrokeRecord>, onSaved: (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }

    var currentDiagramId by remember(initialDiagram?.id) { mutableStateOf(initialDiagram?.id) }
    var title by remember(initialDiagram?.id) {
        mutableStateOf(initialDiagram?.title?.ifBlank { "New Diagram" } ?: "New Diagram")
    }
    var paperIndex by remember(initialDiagram?.id) {
        val idx = DiagramPaperColors.indexOfFirst { it.colorHex == initialDiagram?.paperColorHex }
        mutableIntStateOf(if (idx >= 0) idx else 0)
    }
    var showGrid by remember(initialDiagram?.id) {
        mutableStateOf(initialDiagram?.showGrid ?: true)
    }

    val strokes = remember(initialDiagram?.id) {
        mutableStateListOf<StrokeRecord>().apply {
            addAll(initialDiagram?.parsedStrokes().orEmpty())
        }
    }
    val redoStack = remember(initialDiagram?.id) { mutableStateListOf<StrokeRecord>() }

    var activeTool by remember { mutableStateOf(PenTool.FINE_PEN) }
    var activeColorHex by remember { mutableLongStateOf(InkColorSwatches[2].colorHex) }
    val toolWidths = remember {
        mutableStateMapOf<PenTool, Float>().apply {
            PenTool.entries.forEach { put(it, it.widthDp) }
        }
    }
    val activeStrokeWidth = toolWidths[activeTool] ?: activeTool.widthDp
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var showCustomPenPicker by remember { mutableStateOf(false) }

    // Zoom & Pan state (1x - 5x via two-finger pinch)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Optional AI Tracing Underlay & AI Studio Sheet
    var underlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var underlayAlpha by remember { mutableFloatStateOf(0.45f) }
    var activeAiTab by remember { mutableStateOf<StudioAiTab?>(null) }

    val currentTool by rememberUpdatedState(activeTool)
    val currentColorHex by rememberUpdatedState(activeColorHex)
    val currentStrokeWidth by rememberUpdatedState(activeStrokeWidth)
    val currentZoom by rememberUpdatedState(zoomScale)
    val currentPan by rememberUpdatedState(panOffset)
    val currentSize by rememberUpdatedState(canvasSize)
    val currentPaper = DiagramPaperColors[paperIndex]

    fun updateZoom(newScale: Float, additionalPan: Offset = Offset.Zero) {
        val clampedScale = newScale.coerceIn(1f, 5f)
        zoomScale = clampedScale
        panOffset = clampPan(currentPan + additionalPan, clampedScale, currentSize)
    }

    fun updateActiveThickness(newWidthDp: Float) {
        toolWidths[activeTool] = newWidthDp.coerceIn(MIN_INK_WIDTH_DP, MAX_INK_WIDTH_DP)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Editor Header
        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to diagrams")
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(120) },
                        singleLine = true,
                        placeholder = { Text("Diagram title") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diagram_title_input")
                    )
                    IconButton(onClick = { showGrid = !showGrid }) {
                        Icon(
                            imageVector = Icons.Default.GridOn,
                            contentDescription = "Toggle dot grid",
                            tint = if (showGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { paperIndex = (paperIndex + 1) % DiagramPaperColors.size }) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Change canvas paper color"
                        )
                    }
                    Button(
                        onClick = {
                            onSave(
                                currentDiagramId,
                                title,
                                currentPaper.colorHex,
                                showGrid,
                                strokes.toList()
                            ) { savedId ->
                                currentDiagramId = savedId
                            }
                        },
                        modifier = Modifier.testTag("save_diagram_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }

                // Direct AI Actions Strip for Sketch Mode (AI Image, AI Plan, AI Chat)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SketchAiActionChip(
                        icon = Icons.Default.Image,
                        label = "AI Image",
                        testTag = "sketch_ai_image_button",
                        onClick = { activeAiTab = StudioAiTab.IMAGE }
                    )
                    SketchAiActionChip(
                        icon = Icons.Default.EventNote,
                        label = "AI Plan",
                        testTag = "sketch_ai_plan_button",
                        onClick = { activeAiTab = StudioAiTab.PLAN }
                    )
                    SketchAiActionChip(
                        icon = Icons.Default.ChatBubbleOutline,
                        label = "AI Chat",
                        testTag = "sketch_ai_chat_button",
                        onClick = { activeAiTab = StudioAiTab.CHAT }
                    )
                }
            }
        }

        // Drawing Canvas Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(20.dp))
                .clipToBounds()
                .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    // Two fingers: pinch to zoom & pan; One finger: continuous draw / brush erase
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        var isDrawingSingle = true
                        val firstNorm = screenToNormalized(
                            screenPos = firstDown.position,
                            scale = currentZoom,
                            pan = currentPan,
                            size = size
                        )
                        activeStrokePoints = listOf(firstNorm)

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedChanges = event.changes.filter { it.pressed }

                            if (pressedChanges.isEmpty()) {
                                // Finger lifted — commit single-finger stroke if drawing
                                if (isDrawingSingle && activeStrokePoints.isNotEmpty()) {
                                    if (strokes.size < 250) {
                                        val isEraser = currentTool == PenTool.ERASER
                                        strokes.add(
                                            StrokeRecord(
                                                colorHex = if (isEraser) 0xFF000000L else currentColorHex,
                                                strokeWidth = currentStrokeWidth,
                                                alpha = if (isEraser) 1f else currentTool.alpha,
                                                isEraser = isEraser,
                                                xs = activeStrokePoints.map { it.x },
                                                ys = activeStrokePoints.map { it.y }
                                            )
                                        )
                                        redoStack.clear()
                                    }
                                }
                                activeStrokePoints = emptyList()
                                break
                            }

                            if (pressedChanges.size >= 2) {
                                // Multi-touch: switch seamlessly to Pinch-Zoom & Pan
                                if (isDrawingSingle) {
                                    isDrawingSingle = false
                                    activeStrokePoints = emptyList()
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    updateZoom(currentZoom * zoomChange, panChange)
                                }
                                event.changes.forEach { it.consume() }
                            } else if (isDrawingSingle) {
                                val change = pressedChanges.first()
                                change.consume()
                                val norm = screenToNormalized(
                                    screenPos = change.position,
                                    scale = currentZoom,
                                    pan = currentPan,
                                    size = size
                                )
                                val last = activeStrokePoints.lastOrNull()
                                if (last == null || hypot(norm.x - last.x, norm.y - last.y) >= 0.003f) {
                                    activeStrokePoints = activeStrokePoints + norm
                                }
                            }
                        }
                    }
                }
        ) {
            // Zoomed & Panned Paper + Tracing Underlay + Offscreen Eraser-Capable Ink Layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
            ) {
                // Base Paper & Dot Grid
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(currentPaper.color)
                        .testTag("diagram_canvas")
                ) {
                    if (showGrid) {
                        drawDotGrid(currentPaper.color)
                    }
                }

                // Optional AI Reference Tracing Underlay
                val traceBmp = underlayBitmap
                if (traceBmp != null) {
                    Image(
                        bitmap = traceBmp.asImageBitmap(),
                        contentDescription = "AI tracing reference layer",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(underlayAlpha)
                    )
                }

                // Offscreen Compositing Ink Layer only when Eraser uses BlendMode.Clear
                val hasEraserStrokes = remember(strokes) { strokes.any { it.isEraser } }
                val needsOffscreen = hasEraserStrokes || activeTool == PenTool.ERASER
                val editorPath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (needsOffscreen) {
                                Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    strokes.forEach { stroke ->
                        drawNormalizedStroke(stroke, reusablePath = editorPath)
                    }
                    if (activeStrokePoints.isNotEmpty()) {
                        val isEraser = activeTool == PenTool.ERASER
                        drawNormalizedStroke(
                            StrokeRecord(
                                colorHex = if (isEraser) 0xFF000000L else activeColorHex,
                                strokeWidth = activeStrokeWidth,
                                alpha = if (isEraser) 1f else activeTool.alpha,
                                isEraser = isEraser,
                                xs = activeStrokePoints.map { it.x },
                                ys = activeStrokePoints.map { it.y }
                            ),
                            reusablePath = editorPath
                        )
                    }
                }
            }

            // Tall, Slim Vertical Ink Thickness Slider along the left edge
            SlimVerticalInkThicknessToolbar(
                thicknessDp = activeStrokeWidth,
                isEraser = activeTool == PenTool.ERASER,
                previewColor = Color(activeColorHex),
                onThicknessChange = { next -> updateActiveThickness(next) },
                onResetThickness = { updateActiveThickness(activeTool.widthDp) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
            )

            // Compact reset pill shown only when canvas is pinch-zoomed
            androidx.compose.animation.AnimatedVisibility(
                visible = zoomScale > 1.05f,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Surface(
                    onClick = {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    },
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("sketch_zoom_reset_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Reset zoom to 100%",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${(zoomScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Tracing Layer quick controls (when underlay active)
            if (underlayBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Trace", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = underlayAlpha,
                            onValueChange = { underlayAlpha = it },
                            valueRange = 0.1f..0.85f,
                            modifier = Modifier.width(86.dp)
                        )
                        IconButton(
                            onClick = { underlayBitmap = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove tracing layer", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Floating Undo / Redo / Clear toolbar
            Surface(
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                val removed = strokes.removeAt(strokes.lastIndex)
                                redoStack.add(removed)
                            }
                        },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.testTag("diagram_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke")
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                val restored = redoStack.removeAt(redoStack.lastIndex)
                                strokes.add(restored)
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("diagram_redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo stroke")
                    }
                    IconButton(
                        onClick = {
                            strokes.clear()
                            redoStack.clear()
                        },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.testTag("diagram_clear_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear canvas")
                    }
                }
            }
        }

        // Pen Tools, Eraser Thickness & Color Palette Dock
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PenTool.entries.forEach { tool ->
                        FilterChip(
                            selected = activeTool == tool,
                            onClick = { activeTool = tool },
                            label = { Text(tool.label) },
                            leadingIcon = {
                                val icon = when (tool) {
                                    PenTool.ERASER -> Icons.Default.AutoFixHigh
                                    PenTool.HIGHLIGHTER -> Icons.Default.Brush
                                    else -> Icons.Default.Edit
                                }
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("pen_tool_${tool.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pen:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val isCustomPen = activeTool != PenTool.ERASER &&
                        InkColorSwatches.none { it.colorHex == activeColorHex }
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
                            .clickable { showCustomPenPicker = true }
                            .semantics { contentDescription = "Open custom pen color picker" }
                            .testTag("custom_pen_color_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCustomPen) 34.dp else 30.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isCustomPen) {
                                        Modifier.background(Color(activeColorHex))
                                    } else {
                                        Modifier.background(sweepBrush)
                                    }
                                )
                                .border(
                                    width = if (isCustomPen) 3.dp else 1.5.dp,
                                    color = if (isCustomPen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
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

                    InkColorSwatches.forEach { swatch ->
                        val isSelected = activeColorHex == swatch.colorHex && activeTool != PenTool.ERASER
                        val checkTint = if (swatch.color.luminance() > 0.6f) Color(0xFF1B2230) else Color.White
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    activeColorHex = swatch.colorHex
                                    if (activeTool == PenTool.ERASER) {
                                        activeTool = PenTool.FINE_PEN
                                    }
                                }
                                .semantics { contentDescription = "Pen color ${swatch.name}" }
                                .testTag("pen_color_${swatch.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 34.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        } else {
                                            Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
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
                }
            }
        }
    }

    if (showCustomPenPicker) {
        StudioColorPickerDialog(
            title = "Custom Pen Color",
            initialColorHex = activeColorHex,
            isHighlightMode = false,
            onDismiss = { showCustomPenPicker = false },
            onColorSelected = { chosenHex ->
                activeColorHex = chosenHex
                if (activeTool == PenTool.ERASER) {
                    activeTool = PenTool.FINE_PEN
                }
                showCustomPenPicker = false
            }
        )
    }

    val openAiTab = activeAiTab
    if (openAiTab != null) {
        StudioAiSheet(
            mode = StudioAiMode.SKETCH,
            initialTab = openAiTab,
            aiStudioViewModel = aiStudioViewModel,
            documentTitle = title,
            documentContextText = "Diagram \"$title\" with ${strokes.size} ink strokes on ${currentPaper.name} paper.",
            onProvideSketchBitmap = {
                renderSketchToBitmap(
                    paperColorHex = currentPaper.colorHex,
                    strokes = strokes.toList()
                )
            },
            onApplySketchUnderlay = { bmp, _ ->
                underlayBitmap = bmp
            },
            onApplySuggestedTitle = { suggested ->
                title = suggested.take(120)
            },
            onShowToast = onShowMessage,
            onDismiss = { activeAiTab = null }
        )
    }
}

private const val MIN_INK_WIDTH_DP = 1.5f
private const val MAX_INK_WIDTH_DP = 42f

@Composable
private fun SlimVerticalInkThicknessToolbar(
    thicknessDp: Float,
    isEraser: Boolean,
    previewColor: Color,
    onThicknessChange: (Float) -> Unit,
    onResetThickness: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thicknessRange = MAX_INK_WIDTH_DP - MIN_INK_WIDTH_DP
    val fraction = ((thicknessDp - MIN_INK_WIDTH_DP) / thicknessRange).coerceIn(0f, 1f)
    val labelText = if (thicknessDp < 10f) {
        String.format(java.util.Locale.getDefault(), "%.1f", thicknessDp).removeSuffix(".0")
    } else {
        thicknessDp.roundToInt().toString()
    }
    val previewDotSize = (5f + fraction * 15f).dp

    Surface(
        shape = RoundedCornerShape(21.dp),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = modifier
            .width(42.dp)
            .height(250.dp)
            .testTag("sketch_slim_ink_thickness_toolbar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Increase thickness (+)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(enabled = thicknessDp < MAX_INK_WIDTH_DP - 0.1f) {
                        val step = if (thicknessDp < 6f) 1f else 2f
                        onThicknessChange((thicknessDp + step).coerceAtMost(MAX_INK_WIDTH_DP))
                    }
                    .semantics { contentDescription = "Increase ink thickness" }
                    .testTag("sketch_ink_increase_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = if (thicknessDp < MAX_INK_WIDTH_DP - 0.1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Live stroke dot preview & dp readout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(previewDotSize)
                            .clip(CircleShape)
                            .then(
                                if (isEraser) {
                                    Modifier
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier.background(previewColor)
                                }
                            )
                    )
                }
                Text(
                    text = "${labelText}dp",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Slim vertical track (up = thicker, down = thinner)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(28.dp)
                    .padding(vertical = 4.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val frac = (1f - (offset.y / h)).coerceIn(0f, 1f)
                            onThicknessChange(MIN_INK_WIDTH_DP + frac * thicknessRange)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val frac = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                            onThicknessChange(MIN_INK_WIDTH_DP + frac * thicknessRange)
                        }
                    }
                    .semantics {
                        contentDescription = if (isEraser) "Eraser thickness slider" else "Ink thickness slider"
                    }
                    .testTag("sketch_ink_thickness_track"),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .fillMaxHeight(fraction.coerceAtLeast(0.08f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isEraser) MaterialTheme.colorScheme.secondary else previewColor)
                )
            }

            // Decrease thickness (-)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(enabled = thicknessDp > MIN_INK_WIDTH_DP + 0.1f) {
                        val step = if (thicknessDp <= 6f) 1f else 2f
                        onThicknessChange((thicknessDp - step).coerceAtLeast(MIN_INK_WIDTH_DP))
                    }
                    .semantics { contentDescription = "Decrease ink thickness" }
                    .testTag("sketch_ink_decrease_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = null,
                    tint = if (thicknessDp > MIN_INK_WIDTH_DP + 0.1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Reset to tool default thickness
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onResetThickness)
                    .semantics { contentDescription = "Reset ink thickness to default" }
                    .testTag("sketch_ink_reset_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SketchAiActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun DiagramPreviewCanvas(
    diagram: SketchDiagram,
    strokes: List<StrokeRecord> = remember(diagram.strokes) { diagram.parsedStrokes() },
    modifier: Modifier = Modifier
) {
    val hasEraser = remember(strokes) { strokes.any { it.isEraser } }
    val previewPath = remember { Path() }
    Box(modifier = modifier.background(Color(diagram.paperColorHex))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (diagram.showGrid) {
                drawDotGrid(Color(diagram.paperColorHex))
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hasEraser) {
                        Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    } else {
                        Modifier
                    }
                )
        ) {
            strokes.forEach { stroke ->
                drawNormalizedStroke(stroke, scaleStroke = 0.55f, reusablePath = previewPath)
            }
        }
    }
}

private fun screenToNormalized(
    screenPos: Offset,
    scale: Float,
    pan: Offset,
    size: IntSize
): Offset {
    val w = size.width.toFloat().coerceAtLeast(1f)
    val h = size.height.toFloat().coerceAtLeast(1f)
    val center = Offset(w / 2f, h / 2f)
    val unscaled = ((screenPos - center - pan) / scale.coerceAtLeast(1f)) + center
    return Offset(
        x = (unscaled.x / w).coerceIn(0f, 1f),
        y = (unscaled.y / h).coerceIn(0f, 1f)
    )
}

private fun clampPan(pan: Offset, scale: Float, size: IntSize): Offset {
    if (scale <= 1.01f || size.width == 0 || size.height == 0) return Offset.Zero
    val maxX = (size.width * (scale - 1f)) / 2f
    val maxY = (size.height * (scale - 1f)) / 2f
    return Offset(
        x = pan.x.coerceIn(-maxX, maxX),
        y = pan.y.coerceIn(-maxY, maxY)
    )
}

private fun renderSketchToBitmap(
    paperColorHex: Long,
    strokes: List<StrokeRecord>,
    widthPx: Int = 640,
    heightPx: Int = 640
): Bitmap {
    val result = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(result)
    canvas.drawColor(Color(paperColorHex).toArgb())

    val inkLayer = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val inkCanvas = android.graphics.Canvas(inkLayer)
    val clearXfer = PorterDuffXfermode(PorterDuff.Mode.CLEAR)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    strokes.forEach { stroke ->
        if (stroke.xs.isEmpty() || stroke.ys.isEmpty()) return@forEach
        val count = minOf(stroke.xs.size, stroke.ys.size)
        val pxWidth = stroke.strokeWidth * 2f
        if (stroke.isEraser) {
            paint.xfermode = clearXfer
            paint.color = android.graphics.Color.BLACK
            paint.alpha = 255
        } else {
            paint.xfermode = null
            paint.color = Color(stroke.colorHex).toArgb()
            paint.alpha = (stroke.alpha * 255).toInt().coerceIn(0, 255)
        }
        paint.strokeWidth = pxWidth

        if (count == 1) {
            paint.style = Paint.Style.FILL
            inkCanvas.drawCircle(
                stroke.xs[0] * widthPx,
                stroke.ys[0] * heightPx,
                pxWidth / 2f,
                paint
            )
            paint.style = Paint.Style.STROKE
        } else {
            val path = android.graphics.Path().apply {
                moveTo(stroke.xs[0] * widthPx, stroke.ys[0] * heightPx)
                for (i in 1 until count) {
                    val prevX = stroke.xs[i - 1] * widthPx
                    val prevY = stroke.ys[i - 1] * heightPx
                    val curX = stroke.xs[i] * widthPx
                    val curY = stroke.ys[i] * heightPx
                    quadTo(prevX, prevY, (prevX + curX) / 2f, (prevY + curY) / 2f)
                }
                lineTo(stroke.xs[count - 1] * widthPx, stroke.ys[count - 1] * heightPx)
            }
            inkCanvas.drawPath(path, paint)
        }
    }

    canvas.drawBitmap(inkLayer, 0f, 0f, null)
    inkLayer.recycle()
    return result
}

private fun DrawScope.drawDotGrid(paperColor: Color) {
    val isDarkPaper = (paperColor.red + paperColor.green + paperColor.blue) / 3f < 0.4f
    val dotColor = if (isDarkPaper) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
    val step = 28.dp.toPx()
    var x = step
    while (x < size.width) {
        var y = step
        while (y < size.height) {
            drawCircle(color = dotColor, radius = 1.4.dp.toPx(), center = Offset(x, y))
            y += step
        }
        x += step
    }
}

private fun DrawScope.drawNormalizedStroke(
    stroke: StrokeRecord,
    scaleStroke: Float = 1f,
    reusablePath: Path = Path()
) {
    if (stroke.xs.isEmpty() || stroke.ys.isEmpty()) return
    val color = if (stroke.isEraser) Color.Black else Color(stroke.colorHex).copy(alpha = stroke.alpha)
    val blendMode = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
    val strokePx = (stroke.strokeWidth * scaleStroke).dp.toPx()
    val count = minOf(stroke.xs.size, stroke.ys.size)

    if (count == 1) {
        drawCircle(
            color = color,
            radius = strokePx / 2f,
            center = Offset(stroke.xs[0] * size.width, stroke.ys[0] * size.height),
            blendMode = blendMode
        )
        return
    }

    reusablePath.reset()
    val x0 = stroke.xs[0] * size.width
    val y0 = stroke.ys[0] * size.height
    reusablePath.moveTo(x0, y0)
    for (i in 1 until count) {
        val prevX = stroke.xs[i - 1] * size.width
        val prevY = stroke.ys[i - 1] * size.height
        val curX = stroke.xs[i] * size.width
        val curY = stroke.ys[i] * size.height
        reusablePath.quadraticTo(prevX, prevY, (prevX + curX) / 2f, (prevY + curY) / 2f)
    }
    reusablePath.lineTo(stroke.xs[count - 1] * size.width, stroke.ys[count - 1] * size.height)

    drawPath(
        path = reusablePath,
        color = color,
        style = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        ),
        blendMode = blendMode
    )
}
