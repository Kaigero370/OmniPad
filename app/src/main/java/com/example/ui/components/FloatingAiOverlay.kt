package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.AiChatMessage
import com.example.ai.AiChatViewModel
import com.example.ai.AiMessageFeedback
import com.example.ai.AiStreamState
import com.example.ui.theme.CobaltInk
import com.example.ui.theme.CoralVermilion
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.StudioGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class AiComposerMode {
    CHAT,
    IMAGE
}

@Composable
internal fun rememberAppBrandLogoBitmap(): ImageBitmap? {
    val context = LocalContext.current
    val logoBitmap by produceState<ImageBitmap?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, R.drawable.app_icon_inkfolio_1795358810632, bounds)
            var sample = 1
            while ((bounds.outWidth / sample) > 256 || (bounds.outHeight / sample) > 256) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeResource(
                context.resources,
                R.drawable.app_icon_inkfolio_1795358810632,
                opts
            )?.asImageBitmap()
        }
    }
    return logoBitmap
}

@Composable
internal fun AiBrandAvatar(
    logoBitmap: ImageBitmap?,
    sizeDp: Dp,
    borderWidthDp: Dp = 1.5.dp,
    contentDescription: String? = null
) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF1A263A),
        modifier = Modifier
            .size(sizeDp)
            .border(
                width = borderWidthDp,
                brush = Brush.sweepGradient(
                    colors = listOf(CobaltInk, CoralVermilion, StudioGold, CobaltInk)
                ),
                shape = CircleShape
            )
    ) {
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1A263A)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "IF",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingAiOverlay(
    aiViewModel: AiChatViewModel,
    isSheetOpen: Boolean,
    onOpenSheet: () -> Unit,
    onDismissSheet: () -> Unit,
    workspaceContextSummary: String? = null,
    userDisplayName: String = "You",
    userAvatarBitmap: ImageBitmap? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val appLogoBitmap = rememberAppBrandLogoBitmap()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        if (containerSize.width > 0 && containerSize.height > 0) {
            val orbSizeDp = 58.dp
            val orbSizePx = with(density) { orbSizeDp.toPx() }
            val minX = with(density) { (safePadding.calculateLeftPadding(layoutDirection) + 12.dp).toPx() }
            val maxX = (containerSize.width - orbSizePx - with(density) {
                (safePadding.calculateRightPadding(layoutDirection) + 12.dp).toPx()
            }).coerceAtLeast(minX)
            val minY = with(density) { (safePadding.calculateTopPadding() + 58.dp).toPx() }
            val maxY = (containerSize.height - orbSizePx - with(density) {
                (safePadding.calculateBottomPadding() + 92.dp).toPx()
            }).coerceAtLeast(minY)

            val defaultX = maxX
            val defaultY = (maxY - with(density) { 64.dp.toPx() }).coerceIn(minY, maxY)
            var hasUserPositioned by remember { mutableStateOf(false) }
            var targetX by remember { mutableFloatStateOf(defaultX) }
            var targetY by remember { mutableFloatStateOf(defaultY) }
            var isDragging by remember { mutableStateOf(false) }

            val resolvedX = if (hasUserPositioned) targetX.coerceIn(minX, maxX) else defaultX
            val resolvedY = if (hasUserPositioned) targetY.coerceIn(minY, maxY) else defaultY

            val animatedX by animateFloatAsState(
                targetValue = resolvedX,
                animationSpec = spring(),
                label = "orb_x"
            )
            val animatedY by animateFloatAsState(
                targetValue = resolvedY,
                animationSpec = spring(),
                label = "orb_y"
            )

            val displayX = if (isDragging || !hasUserPositioned) resolvedX else animatedX
            val displayY = if (isDragging || !hasUserPositioned) resolvedY else animatedY

            // Floating Draggable AI Logo Orb (uses the exact same Inkfolio App Logo)
            val dragScale by animateFloatAsState(
                targetValue = if (isDragging) 1.08f else 1f,
                animationSpec = spring(),
                label = "orb_drag_scale"
            )
            Surface(
                shape = CircleShape,
                shadowElevation = 2.dp,
                tonalElevation = 2.dp,
                color = Color(0xFF1A263A),
                modifier = Modifier
                    .offset { IntOffset(displayX.roundToInt(), displayY.roundToInt()) }
                    .size(orbSizeDp)
                    .graphicsLayer {
                        scaleX = dragScale
                        scaleY = dragScale
                    }
                    .pointerInput(minX, maxX, minY, maxY) {
                        detectDragGestures(
                            onDragStart = {
                                isDragging = true
                                hasUserPositioned = true
                            },
                            onDragEnd = {
                                isDragging = false
                                val midX = (minX + maxX) / 2f
                                targetX = if (targetX >= midX) maxX else minX
                            },
                            onDragCancel = {
                                isDragging = false
                                val midX = (minX + maxX) / 2f
                                targetX = if (targetX >= midX) maxX else minX
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                targetX = (targetX + dragAmount.x).coerceIn(minX, maxX)
                                targetY = (targetY + dragAmount.y).coerceIn(minY, maxY)
                            }
                        )
                    }
                    .clip(CircleShape)
                    .border(
                        width = 2.5.dp,
                        brush = Brush.sweepGradient(
                            colors = listOf(CobaltInk, CoralVermilion, StudioGold, CobaltInk)
                        ),
                        shape = CircleShape
                    )
                    .clickable(onClick = onOpenSheet)
                    .semantics { contentDescription = context.getString(R.string.ai_orb_desc) }
                    .testTag("floating_ai_orb")
            ) {
                if (appLogoBitmap != null) {
                    Image(
                        bitmap = appLogoBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF1A263A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "IF",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    if (isSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissSheet,
            sheetState = sheetState,
            dragHandle = null
        ) {
            AiAssistantSheetContent(
                aiViewModel = aiViewModel,
                appLogoBitmap = appLogoBitmap,
                userDisplayName = userDisplayName.ifBlank { "You" },
                userAvatarBitmap = userAvatarBitmap,
                workspaceContextSummary = workspaceContextSummary,
                onClose = onDismissSheet
            )
        }
    }
}

@Composable
private fun AiAssistantSheetContent(
    aiViewModel: AiChatViewModel,
    appLogoBitmap: ImageBitmap?,
    userDisplayName: String,
    userAvatarBitmap: ImageBitmap?,
    workspaceContextSummary: String?,
    onClose: () -> Unit
) {
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val streamState by aiViewModel.streamState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val aiDisplayName = stringResource(R.string.ai_chat_title)

    var promptInput by remember { mutableStateOf("") }
    var composerMode by remember { mutableStateOf(AiComposerMode.CHAT) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }
    var feedbackEditorMessageId by remember { mutableStateOf<String?>(null) }

    val timeBadge = remember {
        SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date())
    }

    val isBusy = streamState is AiStreamState.Loading ||
        streamState is AiStreamState.Streaming ||
        streamState is AiStreamState.GeneratingImage

    LaunchedEffect(messages.size, streamState) {
        val total = messages.size + if (streamState !is AiStreamState.Idle) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 410.dp, max = 660.dp)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Sheet Header with matching App/AI logo
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AiBrandAvatar(
                    logoBitmap = appLogoBitmap,
                    sizeDp = 42.dp,
                    borderWidthDp = 1.8.dp,
                    contentDescription = "$aiDisplayName logo"
                )
                Column {
                    Text(
                        text = aiDisplayName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = timeBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            feedbackEditorMessageId = null
                            aiViewModel.clearConversation()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear AI conversation"
                        )
                    }
                }
                TextButton(onClick = onClose) {
                    Text("Done")
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // Message List / Starter Chips
        if (messages.isEmpty() && streamState is AiStreamState.Idle) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AiBrandAvatar(
                    logoBitmap = appLogoBitmap,
                    sizeDp = 56.dp,
                    borderWidthDp = 2.dp,
                    contentDescription = "$aiDisplayName logo"
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Ask or create right on time",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Chat for timely answers, brainstorm paragraphs, organize tasks, or generate custom images.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { aiViewModel.sendMessage("What should I focus on today?", workspaceContextSummary) },
                        label = { Text("What should I focus on today?") }
                    )
                    AssistChip(
                        onClick = {
                            aiViewModel.generateImageMessage("Warm watercolor studio desk with colorful fountain pens")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Generate desk illustration") },
                        modifier = Modifier.testTag("ai_starter_generate_image")
                    )
                    AssistChip(
                        onClick = { aiViewModel.sendMessage("Summarize my studio workspace", workspaceContextSummary) },
                        label = { Text("Summarize my studio workspace") }
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        senderName = if (msg.isUser) userDisplayName else aiDisplayName,
                        userAvatarBitmap = userAvatarBitmap,
                        aiLogoBitmap = appLogoBitmap,
                        copied = copiedMessageId == msg.id,
                        showFeedbackEditor = feedbackEditorMessageId == msg.id,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            copiedMessageId = msg.id
                        },
                        onLike = {
                            feedbackEditorMessageId = null
                            aiViewModel.setMessageFeedback(msg.id, AiMessageFeedback.LIKE)
                        },
                        onDislikeToggle = {
                            feedbackEditorMessageId = if (feedbackEditorMessageId == msg.id) null else msg.id
                            if (msg.feedback != AiMessageFeedback.DISLIKE) {
                                aiViewModel.setMessageFeedback(msg.id, AiMessageFeedback.DISLIKE, msg.feedbackNote)
                            }
                        },
                        onSubmitDislikeNote = { note ->
                            aiViewModel.setMessageFeedback(msg.id, AiMessageFeedback.DISLIKE, note)
                            feedbackEditorMessageId = null
                        },
                        onCancelDislikeNote = {
                            feedbackEditorMessageId = null
                        }
                    )
                }

                when (val s = streamState) {
                    is AiStreamState.Loading -> {
                        item {
                            AiStatusBubble(
                                aiName = aiDisplayName,
                                aiLogoBitmap = appLogoBitmap,
                                label = "Thinking…"
                            )
                        }
                    }
                    is AiStreamState.GeneratingImage -> {
                        item {
                            AiStatusBubble(
                                aiName = aiDisplayName,
                                aiLogoBitmap = appLogoBitmap,
                                label = "Generating image with Gemini (30–60s)…"
                            )
                        }
                    }
                    is AiStreamState.Streaming -> {
                        item {
                            ChatBubble(
                                message = AiChatMessage(
                                    id = "streaming",
                                    isUser = false,
                                    text = s.partialText,
                                    timestampLabel = "Live"
                                ),
                                senderName = aiDisplayName,
                                userAvatarBitmap = userAvatarBitmap,
                                aiLogoBitmap = appLogoBitmap,
                                copied = false,
                                showFeedbackEditor = false,
                                onCopy = {},
                                onLike = {},
                                onDislikeToggle = {},
                                onSubmitDislikeNote = {},
                                onCancelDislikeNote = {}
                            )
                        }
                    }
                    is AiStreamState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = s.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { aiViewModel.retryLastMessage() }) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                    is AiStreamState.Idle -> Unit
                }
            }
        }

        // Composer Mode Selector: Chat | Image
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = composerMode == AiComposerMode.CHAT,
                onClick = { composerMode = AiComposerMode.CHAT },
                label = { Text(stringResource(R.string.ai_mode_chat)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("ai_mode_chat_chip")
            )
            FilterChip(
                selected = composerMode == AiComposerMode.IMAGE,
                onClick = { composerMode = AiComposerMode.IMAGE },
                label = { Text(stringResource(R.string.ai_mode_image)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("ai_mode_image_chip")
            )
        }

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it.take(1500) },
                placeholder = {
                    Text(
                        stringResource(
                            if (composerMode == AiComposerMode.IMAGE) {
                                R.string.ai_image_placeholder
                            } else {
                                R.string.ai_chat_placeholder
                            }
                        )
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input")
            )
            FilledIconButton(
                onClick = {
                    val toSend = promptInput.trim()
                    if (toSend.isNotEmpty() && !isBusy) {
                        promptInput = ""
                        if (composerMode == AiComposerMode.IMAGE) {
                            aiViewModel.generateImageMessage(toSend)
                        } else {
                            aiViewModel.sendMessage(toSend, workspaceContextSummary)
                        }
                    }
                },
                enabled = promptInput.isNotBlank() && !isBusy,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("ai_chat_send_button")
            ) {
                Icon(
                    imageVector = if (composerMode == AiComposerMode.IMAGE) {
                        Icons.Default.Image
                    } else {
                        Icons.AutoMirrored.Filled.Send
                    },
                    contentDescription = if (composerMode == AiComposerMode.IMAGE) {
                        "Generate image with Inkfolio AI"
                    } else {
                        "Send prompt to Inkfolio AI"
                    }
                )
            }
        }
    }
}

@Composable
private fun AiStatusBubble(
    aiName: String,
    aiLogoBitmap: ImageBitmap?,
    label: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AiBrandAvatar(
            logoBitmap = aiLogoBitmap,
            sizeDp = 30.dp,
            borderWidthDp = 1.2.dp
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = aiName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: AiChatMessage,
    senderName: String,
    userAvatarBitmap: ImageBitmap?,
    aiLogoBitmap: ImageBitmap?,
    copied: Boolean,
    showFeedbackEditor: Boolean,
    onCopy: () -> Unit,
    onLike: () -> Unit,
    onDislikeToggle: () -> Unit,
    onSubmitDislikeNote: (String) -> Unit,
    onCancelDislikeNote: () -> Unit
) {
    val containerColor = if (message.isUser) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val textColor = if (message.isUser) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    var dislikeNote by remember(message.id, message.feedbackNote) {
        mutableStateOf(message.feedbackNote.orEmpty())
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!message.isUser) {
            AiBrandAvatar(
                logoBitmap = aiLogoBitmap,
                sizeDp = 30.dp,
                borderWidthDp = 1.2.dp,
                contentDescription = "$senderName avatar"
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier.widthIn(max = 284.dp),
            horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Sender Name & Timestamp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = senderName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }

            // Message Bubble Surface
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (message.isUser) 18.dp else 4.dp,
                    topEnd = if (message.isUser) 4.dp else 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = containerColor,
                border = if (message.isUser) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val generatedBmp = message.generatedImage
                    if (generatedBmp != null) {
                        Image(
                            bitmap = generatedBmp.asImageBitmap(),
                            contentDescription = "AI generated image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("ai_generated_image_${message.id}")
                        )
                    }

                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )

                    if (!message.isUser && message.id != "streaming") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                val liked = message.feedback == AiMessageFeedback.LIKE
                                val disliked = message.feedback == AiMessageFeedback.DISLIKE
                                IconButton(
                                    onClick = onLike,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_feedback_like_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                        contentDescription = "Mark response helpful",
                                        tint = if (liked) EmeraldInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onDislikeToggle,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_feedback_dislike_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = if (disliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                        contentDescription = "Give feedback on response",
                                        tint = if (disliked) CoralVermilion else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            TextButton(
                                onClick = onCopy,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy response",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (copied) "Copied" else "Copy",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (message.feedback == AiMessageFeedback.LIKE) {
                            Text(
                                text = stringResource(R.string.ai_feedback_thanks_like),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldInk
                            )
                        } else if (message.feedback == AiMessageFeedback.DISLIKE && !showFeedbackEditor) {
                            Text(
                                text = if (!message.feedbackNote.isNullOrBlank()) {
                                    "Feedback saved: ${message.feedbackNote}"
                                } else {
                                    stringResource(R.string.ai_feedback_thanks_dislike)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralVermilion
                            )
                        }
                    }
                }
            }

            // Inline Feedback Editor when Thumbs Down is tapped
            AnimatedVisibility(visible = !message.isUser && showFeedbackEditor) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ai_feedback_prompt),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Inaccurate", "Not helpful", "Wrong style", "Too brief").forEach { reason ->
                                AssistChip(
                                    onClick = { dislikeNote = reason },
                                    label = { Text(reason, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = dislikeNote,
                            onValueChange = { dislikeNote = it.take(240) },
                            placeholder = { Text("Optional feedback details…") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_feedback_note_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onCancelDislikeNote) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = { onSubmitDislikeNote(dislikeNote) },
                                modifier = Modifier.testTag("ai_feedback_submit_button")
                            ) {
                                Text("Send")
                            }
                        }
                    }
                }
            }
        }

        if (message.isUser) {
            Spacer(Modifier.width(8.dp))
            ProfileAvatarBadge(
                displayName = senderName,
                photoBitmap = userAvatarBitmap,
                sizeDp = 30.dp
            )
        }
    }
}
