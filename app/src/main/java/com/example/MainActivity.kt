package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiChatViewModel
import com.example.ai.AiStudioViewModel
import com.example.ai.configureAppCheck
import com.example.auth.signOut
import com.example.data.InkfolioRepository
import com.example.ui.components.FloatingAiOverlay
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.components.ProfileEditorSheet
import com.example.ui.components.SyncAndBackupSheet
import com.example.ui.components.SyncStatusBadgePill
import com.example.ui.components.rememberDecodedAvatar
import com.example.ui.screens.AppsAndNotifyScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.SketchScreen
import com.example.ui.screens.TodosScreen
import com.example.ui.theme.InkfolioTheme
import com.example.viewmodel.InkfolioViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class StudioTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(R.string.nav_home, Icons.Default.Home, Icons.Outlined.Home, "tab_home"),
    NOTES(R.string.nav_notes, Icons.AutoMirrored.Filled.Notes, Icons.AutoMirrored.Outlined.Notes, "tab_notes"),
    SKETCH(R.string.nav_sketch, Icons.Default.Brush, Icons.Outlined.Brush, "tab_sketch"),
    TASKS(R.string.nav_tasks, Icons.Default.CheckBox, Icons.Outlined.CheckBox, "tab_tasks"),
    NOTIFY(R.string.nav_notify, Icons.Default.NotificationsActive, Icons.Outlined.Notifications, "tab_notify")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        setContent {
            InkfolioTheme {
                InkfolioAppContent()
            }
        }
    }
}

@Composable
fun InkfolioAppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val aiViewModel: AiChatViewModel = viewModel()
    var isAiSheetOpen by remember { mutableStateOf(false) }
    var workspaceContextSummary by remember { mutableStateOf<String?>(null) }
    var activeUserDisplayName by remember { mutableStateOf("You") }
    var activeUserAvatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                workspaceContextSummary = null
                activeUserDisplayName = "You"
                activeUserAvatarBitmap = null
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            key(user.uid) {
                InkfolioWorkspace(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: user.email ?: "Studio",
                    onWorkspaceSummaryChanged = { workspaceContextSummary = it },
                    onUserIdentityChanged = { name, avatar ->
                        activeUserDisplayName = name
                        activeUserAvatarBitmap = avatar
                    },
                    onOpenAiAssistant = { isAiSheetOpen = true }
                )
            }
        }

        // Floats everywhere across Login, Home, Notes, Sketch, Tasks, Notify, and Editors
        FloatingAiOverlay(
            aiViewModel = aiViewModel,
            isSheetOpen = isAiSheetOpen,
            onOpenSheet = { isAiSheetOpen = true },
            onDismissSheet = { isAiSheetOpen = false },
            workspaceContextSummary = workspaceContextSummary,
            userDisplayName = activeUserDisplayName,
            userAvatarBitmap = activeUserAvatarBitmap
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InkfolioWorkspace(
    currentUserId: String,
    userDisplayName: String,
    onWorkspaceSummaryChanged: (String?) -> Unit,
    onUserIdentityChanged: (String, ImageBitmap?) -> Unit,
    onOpenAiAssistant: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: InkfolioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                InkfolioViewModel(
                    repository = InkfolioRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val diagramsState by viewModel.diagramsState.collectAsStateWithLifecycle()
    val todosState by viewModel.todosState.collectAsStateWithLifecycle()
    val todoCategoriesState by viewModel.todoCategoriesState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val profileSaveState by viewModel.profileSaveState.collectAsStateWithLifecycle()
    val linkedAppsState by viewModel.linkedAppsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatusState.collectAsStateWithLifecycle()
    val backupInProgress by viewModel.backupInProgress.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val prefilledNotification by viewModel.prefilledNotificationText.collectAsStateWithLifecycle()

    val savedProfile = (userProfileState as? UiState.Success)?.data
    val effectiveDisplayName = savedProfile?.displayName?.takeIf { it.isNotBlank() } ?: userDisplayName
    val topBarAvatarBitmap = rememberDecodedAvatar(savedProfile?.photoBase64)

    LaunchedEffect(effectiveDisplayName, topBarAvatarBitmap) {
        onUserIdentityChanged(effectiveDisplayName, topBarAvatarBitmap)
    }

    val aiStudioViewModel: AiStudioViewModel = viewModel(key = "studio_$currentUserId")
    var selectedTab by remember { mutableStateOf(StudioTab.HOME) }
    var notesCreateTrigger by remember { mutableIntStateOf(0) }
    var sketchCreateTrigger by remember { mutableIntStateOf(0) }
    var showSyncBackupSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(notesState, diagramsState, todosState, linkedAppsState, effectiveDisplayName) {
        val notes = (notesState as? UiState.Success)?.data.orEmpty()
        val diagrams = (diagramsState as? UiState.Success)?.data.orEmpty()
        val todos = (todosState as? UiState.Success)?.data.orEmpty()
        val pending = todos.filter { !it.completed }
        val apps = (linkedAppsState as? UiState.Success)?.data.orEmpty()

        val summary = buildString {
            append("User=$effectiveDisplayName; ")
            append("Notes(${notes.size}): ")
            append(notes.take(4).joinToString(", ") { it.title.ifBlank { "Untitled" } }.ifBlank { "none" })
            append("; Diagrams(${diagrams.size}); ")
            append("PendingTasks(${pending.size}): ")
            append(pending.take(5).joinToString(", ") { it.title }.ifBlank { "none" })
            append("; LinkedApps(${apps.size})")
        }
        onWorkspaceSummaryChanged(summary)
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val density = LocalDensity.current
    var useNavigationRail by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                val isWide = with(density) { size.width.toDp() >= 600.dp }
                if (useNavigationRail != isWide) {
                    useNavigationRail = isWide
                }
            }
    ) {

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    navigationIcon = {
                        SyncStatusBadgePill(
                            syncStatus = syncStatus,
                            onClick = { showSyncBackupSheet = true },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    actions = {
                        ProfileAvatarBadge(
                            displayName = effectiveDisplayName,
                            photoBitmap = topBarAvatarBitmap,
                            sizeDp = 34.dp,
                            onClick = { showProfileSheet = true },
                            modifier = Modifier.testTag("open_profile_button")
                        )
                        IconButton(
                            onClick = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out of $effectiveDisplayName"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        StudioTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        StudioTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        StudioTab.HOME -> {
                            HomeScreen(
                                userDisplayName = effectiveDisplayName,
                                avatarBitmap = topBarAvatarBitmap,
                                notesState = notesState,
                                diagramsState = diagramsState,
                                todosState = todosState,
                                linkedAppsState = linkedAppsState,
                                notificationsState = notificationsState,
                                syncStatus = syncStatus,
                                onNewNote = {
                                    notesCreateTrigger++
                                    selectedTab = StudioTab.NOTES
                                },
                                onNewSketch = {
                                    sketchCreateTrigger++
                                    selectedTab = StudioTab.SKETCH
                                },
                                onOpenNotesTab = { selectedTab = StudioTab.NOTES },
                                onOpenSketchTab = { selectedTab = StudioTab.SKETCH },
                                onOpenTasksTab = { selectedTab = StudioTab.TASKS },
                                onOpenNotifyTab = { selectedTab = StudioTab.NOTIFY },
                                onToggleTodo = { viewModel.toggleTodo(it) },
                                onOpenAiAssistant = onOpenAiAssistant,
                                onOpenSyncAndBackup = { showSyncBackupSheet = true },
                                onOpenProfile = { showProfileSheet = true }
                            )
                        }
                        StudioTab.NOTES -> {
                            NotesScreen(
                                notesState = notesState,
                                createTrigger = notesCreateTrigger,
                                onSaveNote = { id, title, text, spans, accent, onDone ->
                                    viewModel.saveNote(id, title, text, spans, accent, onDone)
                                },
                                onDeleteNote = { viewModel.deleteNote(it) },
                                onShareNoteAsNotification = { title, body ->
                                    viewModel.prefillNotificationFromNote(title, body)
                                    selectedTab = StudioTab.NOTIFY
                                },
                                onAddTodoTask = { title, note, category ->
                                    viewModel.addTodo(title, note, category)
                                },
                                onShowMessage = { msg -> viewModel.postStatusMessage(msg) },
                                aiStudioViewModel = aiStudioViewModel
                            )
                        }
                        StudioTab.SKETCH -> {
                            SketchScreen(
                                diagramsState = diagramsState,
                                createTrigger = sketchCreateTrigger,
                                onSaveDiagram = { id, title, paperHex, grid, strokes, onDone ->
                                    viewModel.saveDiagram(id, title, paperHex, grid, strokes, onDone)
                                },
                                onDeleteDiagram = { viewModel.deleteDiagram(it) },
                                onShowMessage = { msg -> viewModel.postStatusMessage(msg) },
                                aiStudioViewModel = aiStudioViewModel
                            )
                        }
                        StudioTab.TASKS -> {
                            TodosScreen(
                                todosState = todosState,
                                onAddTodo = { title, note, category ->
                                    viewModel.addTodo(title, note, category)
                                },
                                onToggleTodo = { viewModel.toggleTodo(it) },
                                onDeleteTodo = { viewModel.deleteTodo(it) },
                                todoCategoriesState = todoCategoriesState,
                                onCreateCategory = { name, colorHex ->
                                    viewModel.createTodoCategory(name, colorHex)
                                },
                                onDeleteCategory = { viewModel.deleteTodoCategory(it) },
                                onChangeTodoCategory = { todo, newCat ->
                                    viewModel.updateTodoCategory(todo, newCat)
                                }
                            )
                        }
                        StudioTab.NOTIFY -> {
                            AppsAndNotifyScreen(
                                linkedAppsState = linkedAppsState,
                                notificationsState = notificationsState,
                                notesState = notesState,
                                prefilledNotification = prefilledNotification,
                                onConsumePrefill = { viewModel.consumePrefilledNotification() },
                                onLinkApp = { name, pkg, cat, scheme, onDone ->
                                    viewModel.linkApp(name, pkg, cat, scheme, onDone)
                                },
                                onUnlinkApp = { viewModel.unlinkApp(it) },
                                onRecordNotification = { title, msg, priority, appName, pkg ->
                                    viewModel.recordNotification(title, msg, priority, appName, pkg)
                                },
                                onDeleteNotification = { viewModel.deleteNotification(it) },
                                onShowMessage = { msg ->
                                    viewModel.postStatusMessage(msg)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showSyncBackupSheet) {
            val backupSnapshotsState by viewModel.backupSnapshotsState.collectAsStateWithLifecycle()
            SyncAndBackupSheet(
                userDisplayName = effectiveDisplayName,
                syncStatus = syncStatus,
                currentBundle = viewModel.currentWorkspaceBundle(),
                snapshotsState = backupSnapshotsState,
                isBusy = backupInProgress,
                onDismiss = { showSyncBackupSheet = false },
                onSyncNow = { viewModel.syncNow() },
                onCreateSnapshot = { label -> viewModel.createCloudSnapshot(label) },
                onRestoreSnapshot = { snap, replace ->
                    viewModel.restoreFromCloudSnapshot(snap, replace)
                    showSyncBackupSheet = false
                },
                onDeleteSnapshot = { id -> viewModel.deleteCloudSnapshot(id) },
                onRestoreLocalBundle = { bundle, replace ->
                    viewModel.restoreFromLocalBundle(bundle, replace)
                    showSyncBackupSheet = false
                },
                onShowMessage = { msg -> viewModel.postStatusMessage(msg) }
            )
        }

        if (showProfileSheet) {
            ProfileEditorSheet(
                currentDisplayName = effectiveDisplayName,
                currentProfile = savedProfile,
                saveState = profileSaveState,
                onDismiss = { showProfileSheet = false },
                onClearSaveState = { viewModel.resetProfileSaveState() },
                onSaveProfile = { displayName, updatePhoto, photoBase64 ->
                    viewModel.saveUserProfile(displayName, updatePhoto, photoBase64)
                },
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                onShowMessage = { msg -> viewModel.postStatusMessage(msg) }
            )
        }
    }
}
