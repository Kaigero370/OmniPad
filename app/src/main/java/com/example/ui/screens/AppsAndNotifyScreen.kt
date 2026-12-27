package com.example.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.model.CustomNotification
import com.example.model.LinkedApp
import com.example.model.NotificationPriority
import com.example.model.RichNote
import com.example.util.AppLinkAndNotifyHelper
import com.example.util.InstalledShareApp
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsAndNotifyScreen(
    linkedAppsState: UiState<List<LinkedApp>>,
    notificationsState: UiState<List<CustomNotification>>,
    notesState: UiState<List<RichNote>>,
    prefilledNotification: Pair<String, String>?,
    onConsumePrefill: () -> Unit,
    onLinkApp: (appName: String, packageName: String, categoryLabel: String, customScheme: String?, onDone: () -> Unit) -> Unit,
    onUnlinkApp: (String) -> Unit,
    onRecordNotification: (title: String, message: String, priority: NotificationPriority, targetAppName: String, targetPackageName: String) -> Unit,
    onDeleteNotification: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    var showLinkSheet by remember { mutableStateOf(false) }
    var showNotePicker by remember { mutableStateOf(false) }

    var notifTitle by remember { mutableStateOf("") }
    var notifMessage by remember { mutableStateOf("") }
    var notifPriority by remember { mutableStateOf(NotificationPriority.REMINDER) }
    var selectedTargetApp by remember { mutableStateOf<LinkedApp?>(null) }

    LaunchedEffect(prefilledNotification) {
        if (prefilledNotification != null) {
            notifTitle = prefilledNotification.first
            notifMessage = prefilledNotification.second
            onConsumePrefill()
        }
    }

    var pendingSendPayload by remember {
        mutableStateOf<Triple<String, String, LinkedApp?>?>(null)
    }

    fun dispatchNotificationAndShare(
        title: String,
        message: String,
        priority: NotificationPriority,
        targetApp: LinkedApp?,
        postSystemBanner: Boolean
    ) {
        val targetName = targetApp?.appName ?: "Android Share Sheet"
        val targetPkg = targetApp?.packageName ?: ""

        if (postSystemBanner) {
            AppLinkAndNotifyHelper.postSystemNotification(
                context = context,
                title = title,
                message = message,
                priority = priority,
                targetAppName = targetName,
                targetPackageName = targetPkg,
                customScheme = targetApp?.customScheme
            )
        }

        onRecordNotification(title, message, priority, targetName, targetPkg)

        val shareIntent = AppLinkAndNotifyHelper.buildShareIntent(
            context = context,
            title = title,
            message = message,
            priority = priority,
            targetPackageName = targetPkg,
            customScheme = targetApp?.customScheme
        )
        try {
            context.startActivity(shareIntent)
        } catch (_: Exception) {
            onShowMessage("Saved notification; no compatible app activity found on this device.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val payload = pendingSendPayload
        pendingSendPayload = null
        if (payload != null) {
            dispatchNotificationAndShare(
                title = payload.first,
                message = payload.second,
                priority = notifPriority,
                targetApp = payload.third,
                postSystemBanner = granted
            )
            if (!granted) {
                onShowMessage("Notification permission denied; shared via app intent.")
            }
        }
    }

    fun handleSendAndShare(title: String, message: String, targetApp: LinkedApp?) {
        if (title.isBlank() || message.isBlank()) {
            onShowMessage("Enter both a notification title and message.")
            return
        }
        if (AppLinkAndNotifyHelper.hasNotificationPermission(context)) {
            dispatchNotificationAndShare(
                title = title,
                message = message,
                priority = notifPriority,
                targetApp = targetApp,
                postSystemBanner = true
            )
        } else {
            pendingSendPayload = Triple(title, message, targetApp)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                dispatchNotificationAndShare(title, message, notifPriority, targetApp, true)
            }
        }
    }

    val linkedApps = (linkedAppsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Linked Apps Section
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Linked Apps (${linkedApps.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap an app to route your custom notification",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showLinkSheet = true },
                            modifier = Modifier.testTag("link_app_button")
                        ) {
                            Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Link App")
                        }
                    }

                    if (linkedAppsState is UiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else if (linkedApps.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.linked_apps_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            linkedApps.forEach { app ->
                                val isSelected = selectedTargetApp?.id == app.id
                                LinkedAppChipCard(
                                    app = app,
                                    selected = isSelected,
                                    onSelect = {
                                        selectedTargetApp = if (isSelected) null else app
                                    },
                                    onUnlink = {
                                        if (isSelected) selectedTargetApp = null
                                        onUnlinkApp(app.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Custom Notification Composer
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Custom Notification Composer",
                            style = MaterialTheme.typography.titleMedium
                        )
                        val hasNotes = (notesState as? UiState.Success)?.data?.isNotEmpty() == true
                        if (hasNotes) {
                            TextButton(onClick = { showNotePicker = true }) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("From Note")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notifTitle,
                        onValueChange = { notifTitle = it.take(120) },
                        label = { Text("Notification title") },
                        placeholder = { Text("e.g., Design Review Update") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notification_title_input")
                    )

                    OutlinedTextField(
                        value = notifMessage,
                        onValueChange = { notifMessage = it.take(2000) },
                        label = { Text("Custom message body") },
                        placeholder = { Text("Write the custom alert or summary to share…") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notification_message_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NotificationPriority.entries.forEach { priority ->
                            FilterChip(
                                selected = notifPriority == priority,
                                onClick = { notifPriority = priority },
                                label = { Text(priority.label) }
                            )
                        }
                    }

                    Text(
                        text = "Destination: ${selectedTargetApp?.appName ?: "Android Share Sheet (Choose App)"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Button(
                        onClick = {
                            handleSendAndShare(notifTitle, notifMessage, selectedTargetApp)
                        },
                        enabled = notifTitle.isNotBlank() && notifMessage.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("send_notification_button")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedTargetApp != null) {
                                "Notify & Share to ${selectedTargetApp?.appName}"
                            } else {
                                "Notify & Share via Share Sheet"
                            }
                        )
                    }
                }
            }
        }

        // 3. Sent Custom Notifications Log
        item {
            Text(
                text = "Shared Notifications History",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        when (notificationsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = notificationsState.message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val logs = notificationsState.data
                if (logs.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { item ->
                        NotificationHistoryCard(
                            item = item,
                            onReshare = {
                                val priority = NotificationPriority.fromWire(item.priorityTag)
                                val matchingLinked = linkedApps.firstOrNull { it.packageName == item.targetPackageName }
                                dispatchNotificationAndShare(
                                    title = item.title,
                                    message = item.message,
                                    priority = priority,
                                    targetApp = matchingLinked ?: LinkedApp(
                                        appName = item.targetAppName,
                                        packageName = item.targetPackageName
                                    ),
                                    postSystemBanner = AppLinkAndNotifyHelper.hasNotificationPermission(context)
                                )
                            },
                            onDelete = { onDeleteNotification(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showLinkSheet) {
        LinkAppBottomSheet(
            alreadyLinkedPackages = linkedApps.map { it.packageName }.toSet(),
            onDismiss = { showLinkSheet = false },
            onLinkApp = { name, pkg, category, scheme ->
                onLinkApp(name, pkg, category, scheme) {
                    showLinkSheet = false
                }
            }
        )
    }

    if (showNotePicker) {
        val notes = (notesState as? UiState.Success)?.data.orEmpty()
        AlertDialog(
            onDismissRequest = { showNotePicker = false },
            title = { Text("Import from Rich Note") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    notifTitle = note.title.ifBlank { "Inkfolio Note" }
                                    notifMessage = note.plainText
                                    showNotePicker = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = note.title.ifBlank { "Untitled Note" },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = note.plainText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotePicker = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun LinkedAppChipCard(
    app: LinkedApp,
    selected: Boolean,
    onSelect: () -> Unit,
    onUnlink: () -> Unit
) {
    val context = LocalContext.current
    val appIconBitmap = remember(app.packageName) {
        AppLinkAndNotifyHelper.loadAppIcon(context, app.packageName)
            ?.toBitmap(width = 72, height = 72)
            ?.asImageBitmap()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .clickable(onClick = onSelect)
            .testTag("linked_app_${app.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (appIconBitmap != null) {
                Image(
                    bitmap = appIconBitmap,
                    contentDescription = "${app.appName} icon",
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = app.appName.take(1).uppercase(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Column {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
                Text(
                    text = app.categoryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onUnlink,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Unlink ${app.appName}",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationHistoryCard(
    item: CustomNotification,
    onReshare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.priorityTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "→ ${item.targetAppName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onReshare,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Share notification again",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete notification record",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = item.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkAppBottomSheet(
    alreadyLinkedPackages: Set<String>,
    onDismiss: () -> Unit,
    onLinkApp: (appName: String, packageName: String, categoryLabel: String, customScheme: String?) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledShareApp>>(emptyList()) }

    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            AppLinkAndNotifyHelper.queryShareCapableApps(context)
        }
    }

    var customName by remember { mutableStateOf("") }
    var customPackage by remember { mutableStateOf("") }
    var customCategory by remember { mutableStateOf("Messaging") }
    var customScheme by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Link an App for Custom Notifications",
                style = MaterialTheme.typography.titleLarge
            )

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Device Share Apps") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Custom App Link") }
                )
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            scope.launch {
                                installedApps = withContext(Dispatchers.IO) {
                                    AppLinkAndNotifyHelper.queryShareCapableApps(context)
                                }
                            }
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh device apps")
                        }
                    },
                    placeholder = { Text("Search installed apps…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                val filtered = remember(installedApps, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) installedApps
                    else installedApps.filter {
                        it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                    }
                }

                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No matching share-capable apps found. Use the Custom App Link tab to add any package name.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val isLinked = alreadyLinkedPackages.contains(app.packageName)
                            val bmp = remember(app.packageName) {
                                app.icon?.toBitmap(width = 72, height = 72)?.asImageBitmap()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "${app.appName} icon",
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        onLinkApp(app.appName, app.packageName, "Share App", null)
                                    },
                                    enabled = !isLinked
                                ) {
                                    Text(if (isLinked) "Linked" else "Link")
                                }
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it.take(100) },
                        label = { Text("App display name") },
                        placeholder = { Text("e.g., WhatsApp, Slack, Gmail") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_app_name_input")
                    )
                    OutlinedTextField(
                        value = customPackage,
                        onValueChange = { customPackage = it.take(200) },
                        label = { Text("Android package name") },
                        placeholder = { Text("e.g., com.whatsapp") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_app_package_input")
                    )
                    OutlinedTextField(
                        value = customScheme,
                        onValueChange = { customScheme = it.take(200) },
                        label = { Text("Optional URI scheme (e.g., whatsapp://)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf("Messaging", "Email", "Work", "Notes", "Custom").forEach { cat ->
                            FilterChip(
                                selected = customCategory == cat,
                                onClick = { customCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onLinkApp(
                                customName,
                                customPackage,
                                customCategory,
                                customScheme.takeIf { it.isNotBlank() }
                            )
                        },
                        enabled = customName.isNotBlank() && customPackage.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_link_custom_app_button")
                    ) {
                        Text("Save Linked App")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
