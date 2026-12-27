package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InkfolioRepository
import com.example.data.UsernameTakenException
import com.example.model.BackupSnapshot
import com.example.model.CustomNotification
import com.example.model.LinkedApp
import com.example.model.NotificationPriority
import com.example.model.RichNote
import com.example.model.SketchDiagram
import com.example.model.StrokeRecord
import com.example.model.StyledSpanRecord
import com.example.model.SyncStatusInfo
import com.example.model.TodoCategory
import com.example.model.TodoTask
import com.example.model.UserProfile
import com.example.model.WorkspaceBackupBundle
import com.example.util.BackupSerializer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ProfileSaveState {
    data object Idle : ProfileSaveState
    data object Saving : ProfileSaveState
    data object Success : ProfileSaveState
    data class NameTaken(
        val attemptedName: String,
        val normalizedHandle: String,
        val suggestions: List<String>
    ) : ProfileSaveState
    data class Error(val message: String) : ProfileSaveState
}

class InkfolioViewModel(
    private val repository: InkfolioRepository,
    private val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val notesState: StateFlow<UiState<List<RichNote>>> =
        repository.observeNotes(currentUserId).toUiStateFlow("notes")

    val diagramsState: StateFlow<UiState<List<SketchDiagram>>> =
        repository.observeDiagrams(currentUserId).toUiStateFlow("diagrams")

    val todosState: StateFlow<UiState<List<TodoTask>>> =
        repository.observeTodos(currentUserId).toUiStateFlow("tasks")

    val linkedAppsState: StateFlow<UiState<List<LinkedApp>>> =
        repository.observeLinkedApps(currentUserId).toUiStateFlow("linked apps")

    val notificationsState: StateFlow<UiState<List<CustomNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("notifications")

    val backupSnapshotsState: StateFlow<UiState<List<BackupSnapshot>>> =
        repository.observeBackupSnapshots(currentUserId).toUiStateFlow("backup snapshots")

    val todoCategoriesState: StateFlow<UiState<List<TodoCategory>>> =
        repository.observeTodoCategories(currentUserId).toUiStateFlow("task categories")

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _profileSaveState = MutableStateFlow<ProfileSaveState>(ProfileSaveState.Idle)
    val profileSaveState: StateFlow<ProfileSaveState> = _profileSaveState.asStateFlow()

    val syncStatusState: StateFlow<SyncStatusInfo> =
        repository.observeSyncMetadata(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = SyncStatusInfo()
            )

    private val _backupInProgress = MutableStateFlow(false)
    val backupInProgress: StateFlow<Boolean> = _backupInProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _prefilledNotificationText = MutableStateFlow<Pair<String, String>?>(null)
    val prefilledNotificationText: StateFlow<Pair<String, String>?> = _prefilledNotificationText.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postStatusMessage(message: String) {
        _statusMessage.value = message
    }

    fun prefillNotificationFromNote(title: String, body: String) {
        _prefilledNotificationText.value = title to body
    }

    fun consumePrefilledNotification() {
        _prefilledNotificationText.value = null
    }

    fun saveNote(
        noteId: String?,
        title: String,
        plainText: String,
        spans: List<StyledSpanRecord>,
        accentColorHex: Long,
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveNote(noteId, title, plainText, spans, accentColorHex)
            result.fold(
                onSuccess = { savedId ->
                    _statusMessage.value = "Note saved"
                    onSaved(savedId)
                },
                onFailure = { error ->
                    _statusMessage.value = error.localizedMessage ?: "Failed to save note"
                }
            )
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete note"
            }
        }
    }

    fun saveDiagram(
        diagramId: String?,
        title: String,
        paperColorHex: Long,
        showGrid: Boolean,
        strokes: List<StrokeRecord>,
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveDiagram(diagramId, title, paperColorHex, showGrid, strokes)
            result.fold(
                onSuccess = { savedId ->
                    _statusMessage.value = "Diagram saved"
                    onSaved(savedId)
                },
                onFailure = { error ->
                    _statusMessage.value = error.localizedMessage ?: "Failed to save diagram"
                }
            )
        }
    }

    fun deleteDiagram(diagramId: String) {
        viewModelScope.launch {
            repository.deleteDiagram(diagramId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete diagram"
            }
        }
    }

    fun addTodo(title: String, note: String?, category: String) {
        if (title.isBlank()) {
            _statusMessage.value = "Please enter a task title"
            return
        }
        viewModelScope.launch {
            repository.addTodo(title, note, category).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to add task"
            }
        }
    }

    fun toggleTodo(todo: TodoTask) {
        viewModelScope.launch {
            repository.toggleTodoCompleted(todo.id, !todo.completed).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to update task"
            }
        }
    }

    fun deleteTodo(todoId: String) {
        viewModelScope.launch {
            repository.deleteTodo(todoId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete task"
            }
        }
    }

    fun updateTodoCategory(todo: TodoTask, newCategory: String) {
        if (todo.category == newCategory) return
        viewModelScope.launch {
            repository.updateTodoCategory(todo.id, newCategory).fold(
                onSuccess = { _statusMessage.value = "Moved task to $newCategory" },
                onFailure = { _statusMessage.value = it.localizedMessage ?: "Failed to move task category" }
            )
        }
    }

    fun createTodoCategory(name: String, colorHex: Long, onCreated: (String) -> Unit = {}) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _statusMessage.value = "Please enter a category name"
            return
        }
        viewModelScope.launch {
            repository.createTodoCategory(cleanName, colorHex).fold(
                onSuccess = {
                    _statusMessage.value = "Category \"$cleanName\" added"
                    onCreated(cleanName)
                },
                onFailure = {
                    _statusMessage.value = it.localizedMessage ?: "Failed to create category"
                }
            )
        }
    }

    fun deleteTodoCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteTodoCategory(categoryId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete category"
            }
        }
    }

    fun resetProfileSaveState() {
        _profileSaveState.value = ProfileSaveState.Idle
    }

    fun saveUserProfile(
        displayName: String,
        updatePhoto: Boolean,
        photoBase64: String?
    ) {
        if (_profileSaveState.value == ProfileSaveState.Saving) return
        viewModelScope.launch {
            _profileSaveState.value = ProfileSaveState.Saving
            repository.saveUserProfile(displayName, updatePhoto, photoBase64).fold(
                onSuccess = { saved ->
                    _profileSaveState.value = ProfileSaveState.Success
                    _statusMessage.value = "Profile updated to ${saved.displayName}"
                },
                onFailure = { error ->
                    val taken = error as? UsernameTakenException
                    if (taken != null) {
                        _profileSaveState.value = ProfileSaveState.NameTaken(
                            attemptedName = taken.attemptedName,
                            normalizedHandle = taken.normalizedHandle,
                            suggestions = taken.suggestions
                        )
                    } else {
                        _profileSaveState.value = ProfileSaveState.Error(
                            error.localizedMessage ?: "Could not save profile"
                        )
                    }
                }
            )
        }
    }

    fun linkApp(
        appName: String,
        packageName: String,
        categoryLabel: String,
        customScheme: String? = null,
        onLinked: () -> Unit = {}
    ) {
        if (appName.isBlank() || packageName.isBlank()) {
            _statusMessage.value = "App name and package name are required"
            return
        }
        viewModelScope.launch {
            repository.linkApp(appName, packageName, categoryLabel, customScheme).fold(
                onSuccess = {
                    _statusMessage.value = "Linked $appName"
                    onLinked()
                },
                onFailure = {
                    _statusMessage.value = it.localizedMessage ?: "Failed to link app"
                }
            )
        }
    }

    fun unlinkApp(appId: String) {
        viewModelScope.launch {
            repository.unlinkApp(appId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to unlink app"
            }
        }
    }

    fun recordNotification(
        title: String,
        message: String,
        priority: NotificationPriority,
        targetAppName: String,
        targetPackageName: String,
        onRecorded: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordNotification(
                title = title,
                message = message,
                priority = priority,
                targetAppName = targetAppName,
                targetPackageName = targetPackageName
            ).fold(
                onSuccess = {
                    onRecorded()
                },
                onFailure = {
                    _statusMessage.value = it.localizedMessage ?: "Failed to log notification"
                }
            )
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notificationId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete notification"
            }
        }
    }

    fun currentWorkspaceBundle(): WorkspaceBackupBundle = WorkspaceBackupBundle(
        notes = (notesState.value as? UiState.Success)?.data.orEmpty(),
        diagrams = (diagramsState.value as? UiState.Success)?.data.orEmpty(),
        todos = (todosState.value as? UiState.Success)?.data.orEmpty(),
        todoCategories = (todoCategoriesState.value as? UiState.Success)?.data.orEmpty(),
        linkedApps = (linkedAppsState.value as? UiState.Success)?.data.orEmpty(),
        notifications = (notificationsState.value as? UiState.Success)?.data.orEmpty(),
        exportedAtMillis = System.currentTimeMillis()
    )

    fun syncNow() {
        viewModelScope.launch {
            repository.syncPendingWrites().fold(
                onSuccess = { _statusMessage.value = "Cloud sync verified" },
                onFailure = { _statusMessage.value = it.localizedMessage ?: "Sync check failed" }
            )
        }
    }

    fun createCloudSnapshot(label: String) {
        if (_backupInProgress.value) return
        viewModelScope.launch {
            _backupInProgress.value = true
            try {
                val bundle = currentWorkspaceBundle()
                repository.createBackupSnapshot(label, bundle).fold(
                    onSuccess = {
                        _statusMessage.value = "Restore point created (${bundle.totalItemCount} items)"
                    },
                    onFailure = { error ->
                        _statusMessage.value = error.localizedMessage ?: "Failed to create restore point"
                    }
                )
            } finally {
                _backupInProgress.value = false
            }
        }
    }

    fun restoreFromCloudSnapshot(snapshot: BackupSnapshot, replaceExisting: Boolean) {
        if (_backupInProgress.value) return
        viewModelScope.launch {
            _backupInProgress.value = true
            try {
                val parsed = BackupSerializer.deserializeBackupJson(
                    rawJson = snapshot.payloadJson,
                    expectedChecksum = snapshot.checksumSha256
                )
                parsed.fold(
                    onSuccess = { file ->
                        if (!file.checksumValid) {
                            _statusMessage.value = "Snapshot checksum mismatch; restore aborted for safety."
                        } else {
                            repository.restoreWorkspaceBackup(file.bundle, replaceExisting).fold(
                                onSuccess = { count ->
                                    _statusMessage.value = "Restored $count items from \"${snapshot.label}\""
                                },
                                onFailure = { error ->
                                    _statusMessage.value = error.localizedMessage ?: "Restore failed"
                                }
                            )
                        }
                    },
                    onFailure = { error ->
                        _statusMessage.value = error.localizedMessage ?: "Corrupted snapshot payload"
                    }
                )
            } finally {
                _backupInProgress.value = false
            }
        }
    }

    fun deleteCloudSnapshot(snapshotId: String) {
        viewModelScope.launch {
            repository.deleteBackupSnapshot(snapshotId).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to delete restore point"
            }
        }
    }

    fun restoreFromLocalBundle(bundle: WorkspaceBackupBundle, replaceExisting: Boolean) {
        if (_backupInProgress.value) return
        viewModelScope.launch {
            _backupInProgress.value = true
            try {
                repository.restoreWorkspaceBackup(bundle, replaceExisting).fold(
                    onSuccess = { count ->
                        _statusMessage.value = "Restored $count items from backup file"
                    },
                    onFailure = { error ->
                        _statusMessage.value = error.localizedMessage ?: "Failed to restore backup file"
                    }
                )
            } finally {
                _backupInProgress.value = false
            }
        }
    }

    private companion object {
        const val TAG = "InkfolioVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
