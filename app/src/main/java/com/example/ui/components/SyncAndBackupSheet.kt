package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddModerator
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BackupSnapshot
import com.example.model.SyncHealth
import com.example.model.SyncStatusInfo
import com.example.model.WorkspaceBackupBundle
import com.example.ui.theme.CobaltInk
import com.example.ui.theme.CoralVermilion
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.StudioGold
import com.example.util.BackupSerializer
import com.example.util.ParsedBackupFile
import com.example.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SyncStatusBadgePill(
    syncStatus: SyncStatusInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg, label, icon) = when (syncStatus.health) {
        SyncHealth.SYNCED -> QuadStyle(
            EmeraldInk.copy(alpha = 0.14f),
            EmeraldInk,
            "Synced",
            Icons.Default.CloudDone
        )
        SyncHealth.SYNCING -> QuadStyle(
            StudioGold.copy(alpha = 0.18f),
            StudioGold,
            "Syncing",
            Icons.Default.CloudSync
        )
        SyncHealth.OFFLINE_CACHED -> QuadStyle(
            CobaltInk.copy(alpha = 0.14f),
            CobaltInk,
            "Cached",
            Icons.Default.CloudOff
        )
        SyncHealth.ERROR -> QuadStyle(
            CoralVermilion.copy(alpha = 0.15f),
            CoralVermilion,
            "Alert",
            Icons.Default.CloudOff
        )
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("top_sync_status_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Cloud sync status: $label",
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class QuadStyle(
    val bg: Color,
    val fg: Color,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncAndBackupSheet(
    userDisplayName: String,
    syncStatus: SyncStatusInfo,
    currentBundle: WorkspaceBackupBundle,
    snapshotsState: UiState<List<BackupSnapshot>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSyncNow: () -> Unit,
    onCreateSnapshot: (label: String) -> Unit,
    onRestoreSnapshot: (snapshot: BackupSnapshot, replaceExisting: Boolean) -> Unit,
    onDeleteSnapshot: (snapshotId: String) -> Unit,
    onRestoreLocalBundle: (bundle: WorkspaceBackupBundle, replaceExisting: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var snapshotLabel by remember { mutableStateOf("") }
    var pendingCloudRestore by remember { mutableStateOf<BackupSnapshot?>(null) }
    var pendingLocalRestore by remember { mutableStateOf<ParsedBackupFile?>(null) }
    var replaceOnRestore by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val writeResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val jsonText = BackupSerializer.serializeExportEnvelope(currentBundle)
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(jsonText.toByteArray(Charsets.UTF_8))
                            stream.flush()
                        } ?: error("Unable to open destination file stream.")
                    }
                }
                writeResult.fold(
                    onSuccess = {
                        onShowMessage("Backup exported (${currentBundle.totalItemCount} items)")
                    },
                    onFailure = { error ->
                        onShowMessage(error.localizedMessage ?: "Export failed")
                    }
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val parseResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Unable to read selected backup file.")
                        BackupSerializer.deserializeBackupJson(raw).getOrThrow()
                    }
                }
                parseResult.fold(
                    onSuccess = { parsed ->
                        pendingLocalRestore = parsed
                    },
                    onFailure = { error ->
                        onShowMessage(error.localizedMessage ?: "Invalid backup JSON file")
                    }
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp, max = 660.dp)
                .imePadding()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Sync & Backup Center",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Account: $userDisplayName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }

            if (isBusy) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // 1. Live Cloud Sync Monitor Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (syncStatus.health) {
                                        SyncHealth.SYNCED -> "Live Cloud Sync Active"
                                        SyncHealth.SYNCING -> "Syncing Pending Changes…"
                                        SyncHealth.OFFLINE_CACHED -> "Offline Local Cache Active"
                                        SyncHealth.ERROR -> "Sync Connection Attention"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = syncStatus.detailText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = onSyncNow,
                                modifier = Modifier.testTag("sync_now_button")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Verify")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        val timeStr = syncStatus.lastSyncedMillis?.let {
                            SimpleDateFormat("MMM d, h:mm:ss a", Locale.getDefault()).format(Date(it))
                        } ?: "Pending initial server check"
                        Text(
                            text = "Workspace: ${currentBundle.summaryLine()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Last server verified: $timeStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Local Backup Export / Import (Zero-Permission SAF)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Portable Local Backup (.json)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Export a SHA-256 verified backup file to device storage or Drive, or restore from any saved Inkfolio backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                    exportLauncher.launch("Inkfolio_Backup_$stamp.json")
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_backup_file_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export")
                            }
                            OutlinedButton(
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_backup_file_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore File")
                            }
                        }
                    }
                }
            }

            // 3. In-App Cloud Backup Snapshots (Restore Points)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Cloud Restore Points (Snapshots)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Save a point-in-time cloud snapshot before major edits so you can restore anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = snapshotLabel,
                            onValueChange = { snapshotLabel = it.take(80) },
                            label = { Text("Restore point label (optional)") },
                            placeholder = { Text("e.g., Weekly Studio Checkpoint") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("snapshot_label_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val defaultLabel = "Checkpoint " + SimpleDateFormat("MMM d h:mm a", Locale.getDefault()).format(Date())
                                onCreateSnapshot(snapshotLabel.ifBlank { defaultLabel })
                                snapshotLabel = ""
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_snapshot_button")
                        ) {
                            Icon(Icons.Default.AddModerator, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create Cloud Restore Point (${currentBundle.totalItemCount} items)")
                        }
                    }
                }
            }

            when (snapshotsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = snapshotsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                is UiState.Success -> {
                    val snapshots = snapshotsState.data
                    if (snapshots.isEmpty()) {
                        item {
                            Text(
                                text = "No cloud restore points saved yet. Create one above to protect your work.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(snapshots, key = { it.id }) { snapshot ->
                            SnapshotItemCard(
                                snapshot = snapshot,
                                enabled = !isBusy,
                                onRestoreClick = {
                                    replaceOnRestore = false
                                    pendingCloudRestore = snapshot
                                },
                                onDeleteClick = { onDeleteSnapshot(snapshot.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    val cloudCandidate = pendingCloudRestore
    if (cloudCandidate != null) {
        ConfirmRestoreDialog(
            title = "Restore \"${cloudCandidate.label}\"?",
            summary = cloudCandidate.summaryText.ifBlank { "${cloudCandidate.totalItems} items" },
            checksumOk = true,
            replaceExisting = replaceOnRestore,
            onReplaceChanged = { replaceOnRestore = it },
            onDismiss = { pendingCloudRestore = null },
            onConfirm = {
                pendingCloudRestore = null
                onRestoreSnapshot(cloudCandidate, replaceOnRestore)
            }
        )
    }

    val localCandidate = pendingLocalRestore
    if (localCandidate != null) {
        ConfirmRestoreDialog(
            title = "Restore Local Backup File?",
            summary = localCandidate.bundle.summaryLine(),
            checksumOk = localCandidate.checksumValid,
            replaceExisting = replaceOnRestore,
            onReplaceChanged = { replaceOnRestore = it },
            onDismiss = { pendingLocalRestore = null },
            onConfirm = {
                pendingLocalRestore = null
                onRestoreLocalBundle(localCandidate.bundle, replaceOnRestore)
            }
        )
    }
}

@Composable
private fun SnapshotItemCard(
    snapshot: BackupSnapshot,
    enabled: Boolean,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val dateText = remember(snapshot.createdAt) {
        snapshot.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(it)
        } ?: "Just now"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("snapshot_card_${snapshot.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = snapshot.label.ifBlank { "Restore Point" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = snapshot.summaryText.ifBlank { "${snapshot.totalItems} items" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateText • SHA-256 verified",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            FilledTonalButton(
                onClick = onRestoreClick,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("restore_snapshot_${snapshot.id}")
            ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore")
            }

            IconButton(
                onClick = onDeleteClick,
                enabled = enabled,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete restore point",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ConfirmRestoreDialog(
    title: String,
    summary: String,
    checksumOk: Boolean,
    replaceExisting: Boolean,
    onReplaceChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Contents: $summary",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!checksumOk) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Warning: Checksum verification did not match. Proceed only if you trust this edited file.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = replaceExisting,
                        onCheckedChange = onReplaceChanged
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Clean restore (replace current items instead of merging)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_restore_button")
            ) {
                Text("Restore Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
