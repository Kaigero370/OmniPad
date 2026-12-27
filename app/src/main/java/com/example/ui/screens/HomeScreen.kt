package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CustomNotification
import com.example.model.LinkedApp
import com.example.model.RichNote
import com.example.model.SketchDiagram
import com.example.model.SyncHealth
import com.example.model.SyncStatusInfo
import com.example.model.TodoTask
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.theme.CobaltInk
import com.example.ui.theme.CoralVermilion
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.GlassBorderDark
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassSurfaceDark
import com.example.ui.theme.GlassSurfaceLight
import com.example.ui.theme.StudioGold
import com.example.util.RichTextEngine
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    userDisplayName: String,
    avatarBitmap: ImageBitmap? = null,
    notesState: UiState<List<RichNote>>,
    diagramsState: UiState<List<SketchDiagram>>,
    todosState: UiState<List<TodoTask>>,
    linkedAppsState: UiState<List<LinkedApp>>,
    notificationsState: UiState<List<CustomNotification>>,
    syncStatus: SyncStatusInfo = SyncStatusInfo(),
    onNewNote: () -> Unit,
    onNewSketch: () -> Unit,
    onOpenNotesTab: () -> Unit,
    onOpenSketchTab: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenNotifyTab: () -> Unit,
    onToggleTodo: (TodoTask) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenSyncAndBackup: () -> Unit = {},
    onOpenProfile: () -> Unit = {}
) {
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val diagrams = (diagramsState as? UiState.Success)?.data.orEmpty()
    val todos = (todosState as? UiState.Success)?.data.orEmpty()
    val linkedApps = (linkedAppsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    val pendingTodos = remember(todos) { todos.filter { !it.completed } }
    val firstName = remember(userDisplayName) {
        userDisplayName.trim().substringBefore(" ").substringBefore("@").ifBlank { "Creator" }
    }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val dateBanner = remember {
        SimpleDateFormat("EEEE, MMM d • h:mm a", Locale.getDefault()).format(Date())
    }

    val isDark = isSystemInDarkTheme()
    val glassSurface = if (isDark) GlassSurfaceDark else GlassSurfaceLight
    val glassBorder = if (isDark) GlassBorderDark else GlassBorderLight

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Studio Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_hero_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        MaterialTheme.colorScheme.surface,
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    ) {
                        // Subtle decorative ink curves
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val ribbon = Path().apply {
                                moveTo(size.width * 0.58f, 0f)
                                cubicTo(
                                    size.width * 0.72f,
                                    size.height * 0.45f,
                                    size.width * 0.85f,
                                    size.height * 0.25f,
                                    size.width,
                                    size.height * 0.72f
                                )
                            }
                            drawPath(
                                path = ribbon,
                                color = StudioGold.copy(alpha = 0.22f),
                                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawCircle(
                                color = CobaltInk.copy(alpha = 0.08f),
                                radius = 48.dp.toPx(),
                                center = Offset(size.width * 0.92f, size.height * 0.22f)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = glassSurface,
                                    border = BorderStroke(1.dp, glassBorder)
                                ) {
                                    Text(
                                        text = dateBanner,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable(onClick = onOpenAiAssistant)
                                        .testTag("home_ask_ai_chip")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "Ask Inkfolio AI",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Ask AI",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProfileAvatarBadge(
                                    displayName = userDisplayName,
                                    photoBitmap = avatarBitmap,
                                    sizeDp = 52.dp,
                                    showEditIndicator = true,
                                    onClick = onOpenProfile,
                                    modifier = Modifier.testTag("home_profile_avatar")
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "$greeting, $firstName",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Your creative studio for colorful words, ink diagrams, tasks & linked alerts.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Studio Metrics Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudioMetricPill(
                                    count = notes.size,
                                    label = "Notes",
                                    accent = CobaltInk,
                                    glassSurface = glassSurface,
                                    glassBorder = glassBorder,
                                    onClick = onOpenNotesTab
                                )
                                StudioMetricPill(
                                    count = diagrams.size,
                                    label = "Sketches",
                                    accent = CoralVermilion,
                                    glassSurface = glassSurface,
                                    glassBorder = glassBorder,
                                    onClick = onOpenSketchTab
                                )
                                StudioMetricPill(
                                    count = pendingTodos.size,
                                    label = "Pending",
                                    accent = EmeraldInk,
                                    glassSurface = glassSurface,
                                    glassBorder = glassBorder,
                                    onClick = onOpenTasksTab
                                )
                                StudioMetricPill(
                                    count = notifications.size,
                                    label = "Alerts",
                                    accent = StudioGold,
                                    glassSurface = glassSurface,
                                    glassBorder = glassBorder,
                                    onClick = onOpenNotifyTab
                                )
                            }
                        }
                    }
                }
            }

            // 2. Quick-Launch Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Studio Actions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            icon = Icons.Default.EditNote,
                            label = "New Note",
                            subtitle = "Color & Highlight",
                            accentColor = CobaltInk,
                            testTag = "home_quick_new_note",
                            onClick = onNewNote
                        )
                        QuickActionTile(
                            icon = Icons.Default.Draw,
                            label = "New Sketch",
                            subtitle = "Pen & Canvas",
                            accentColor = CoralVermilion,
                            testTag = "home_quick_new_sketch",
                            onClick = onNewSketch
                        )
                        QuickActionTile(
                            icon = Icons.Default.TaskAlt,
                            label = "Add Task",
                            subtitle = "Box to ✔️",
                            accentColor = EmeraldInk,
                            testTag = "home_quick_tasks",
                            onClick = onOpenTasksTab
                        )
                        QuickActionTile(
                            icon = Icons.Default.NotificationsActive,
                            label = "Share Alert",
                            subtitle = "${linkedApps.size} linked",
                            accentColor = StudioGold,
                            testTag = "home_quick_notify",
                            onClick = onOpenNotifyTab
                        )
                    }
                }
            }

            // 2b. Cloud Sync & Backup Shield Banner
            item {
                val (badgeTint, syncTitle, syncIcon) = when (syncStatus.health) {
                    SyncHealth.SYNCED -> Triple(EmeraldInk, "Cloud Synced & Protected", Icons.Default.CloudDone)
                    SyncHealth.SYNCING -> Triple(StudioGold, "Syncing Studio Changes…", Icons.Default.CloudSync)
                    SyncHealth.OFFLINE_CACHED -> Triple(CobaltInk, "Offline Cache Active", Icons.Default.CloudOff)
                    SyncHealth.ERROR -> Triple(CoralVermilion, "Sync Needs Attention", Icons.Default.CloudOff)
                }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSyncAndBackup)
                        .testTag("home_sync_backup_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = badgeTint.copy(alpha = 0.14f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = syncIcon,
                                    contentDescription = null,
                                    tint = badgeTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = syncTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Restore points & portable .json backups ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenSyncAndBackup,
                            modifier = Modifier.testTag("home_open_sync_backup_button")
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Backups")
                        }
                    }
                }
            }

            // 3. Latest Rich Note Spotlight
            item {
                HomeSectionHeader(
                    title = "Latest Rich Paragraph",
                    actionLabel = "All Notes",
                    onAction = onOpenNotesTab
                )
                Spacer(Modifier.height(8.dp))
                when (notesState) {
                    is UiState.Loading -> {
                        LoadingSpotlightCard()
                    }
                    is UiState.Error -> {
                        ErrorSpotlightCard(notesState.message)
                    }
                    is UiState.Success -> {
                        val latestNote = notes.firstOrNull()
                        if (latestNote == null) {
                            EmptySpotlightCard(
                                icon = Icons.AutoMirrored.Filled.Notes,
                                title = "Write your first colorful paragraph",
                                subtitle = "Style individual words with ink colors, highlights, and 10sp–56sp headings.",
                                buttonLabel = "Start Writing",
                                onClick = onNewNote
                            )
                        } else {
                            LatestNoteSpotlightCard(
                                note = latestNote,
                                onClick = onOpenNotesTab
                            )
                        }
                    }
                }
            }

            // 4. Latest Diagram Spotlight
            item {
                HomeSectionHeader(
                    title = "Latest Pen Diagram",
                    actionLabel = "All Sketches",
                    onAction = onOpenSketchTab
                )
                Spacer(Modifier.height(8.dp))
                when (diagramsState) {
                    is UiState.Loading -> LoadingSpotlightCard()
                    is UiState.Error -> ErrorSpotlightCard(diagramsState.message)
                    is UiState.Success -> {
                        val latestDiagram = diagrams.firstOrNull()
                        if (latestDiagram == null) {
                            EmptySpotlightCard(
                                icon = Icons.Default.Brush,
                                title = "Sketch an idea with colorful pens",
                                subtitle = "Use Fine Pen, Marker, Brush, or Highlighter on dot-grid paper.",
                                buttonLabel = "Open Canvas",
                                onClick = onNewSketch
                            )
                        } else {
                            val strokes = remember(latestDiagram.strokes) { latestDiagram.parsedStrokes() }
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenSketchTab)
                                    .testTag("home_latest_sketch_card")
                            ) {
                                Column {
                                    DiagramPreviewCanvas(
                                        diagram = latestDiagram,
                                        strokes = strokes,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(145.dp)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = latestDiagram.title.ifBlank { "Untitled Diagram" },
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${strokes.size} ink strokes",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Open diagrams",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Active Tasks Spotlight (Interactive Check -> ✔️ + Strikethrough!)
            item {
                HomeSectionHeader(
                    title = "Checklist Focus",
                    actionLabel = "All Tasks",
                    onAction = onOpenTasksTab
                )
                Spacer(Modifier.height(8.dp))
                when (todosState) {
                    is UiState.Loading -> LoadingSpotlightCard()
                    is UiState.Error -> ErrorSpotlightCard(todosState.message)
                    is UiState.Success -> {
                        val spotlightTodos = remember(todos) {
                            (pendingTodos + todos.filter { it.completed }).take(3)
                        }
                        if (spotlightTodos.isEmpty()) {
                            EmptySpotlightCard(
                                icon = Icons.Default.CheckBox,
                                title = "No tasks queued yet",
                                subtitle = "Add tasks and tap empty boxes to turn them into ✔️ with a cancelled line.",
                                buttonLabel = "Add a Task",
                                onClick = onOpenTasksTab
                            )
                        } else {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    spotlightTodos.forEach { task ->
                                        HomeTodoSpotlightRow(
                                            task = task,
                                            onToggle = { onToggleTodo(task) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioMetricPill(
    count: Int,
    label: String,
    accent: Color,
    glassSurface: Color,
    glassBorder: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = glassSurface,
        border = BorderStroke(1.dp, glassBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onAction) {
            Text(actionLabel)
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun LatestNoteSpotlightCard(
    note: RichNote,
    onClick: () -> Unit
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("home_latest_note_card")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(126.dp)
                    .background(Color(note.accentColorHex))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = note.title.ifBlank { "Untitled Paragraph" },
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = previewAnnotated,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Composable
private fun HomeTodoSpotlightRow(
    task: TodoTask,
    onToggle: () -> Unit
) {
    val boxFill by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = spring(),
        label = "home_todo_fill"
    )
    val boxBorder by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "home_todo_border"
    )
    val strike = if (task.completed) TextDecoration.LineThrough else TextDecoration.None

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("home_todo_${task.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clickable(role = Role.Checkbox, onClick = onToggle)
                .semantics {
                    contentDescription = if (task.completed) {
                        "Completed task ${task.title}"
                    } else {
                        "Pending task ${task.title}, tap to mark ✔️"
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(boxFill)
                    .border(2.dp, boxBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (task.completed) {
                    Text(
                        text = "✔️",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = task.title,
            style = MaterialTheme.typography.bodyLarge.copy(textDecoration = strike),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .alpha(if (task.completed) 0.58f else 1f)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = task.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun EmptySpotlightCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                FilledTonalButton(onClick = onClick) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun LoadingSpotlightCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
        }
    }
}

@Composable
private fun ErrorSpotlightCard(message: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}
