package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BackupSnapshot
import com.example.model.CustomNotification
import com.example.model.LinkedApp
import com.example.model.NotificationPriority
import com.example.model.RichNote
import com.example.model.SketchDiagram
import com.example.model.StrokeRecord
import com.example.model.StyledSpanRecord
import com.example.model.SyncHealth
import com.example.model.SyncStatusInfo
import com.example.model.TodoCategory
import com.example.model.TodoTask
import com.example.model.UserProfile
import com.example.model.WorkspaceBackupBundle
import com.example.util.BackupSerializer
import com.example.util.UsernameSuggestionHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UsernameTakenException(
    val attemptedName: String,
    val normalizedHandle: String,
    val suggestions: List<String> = emptyList()
) : IllegalStateException("The name \"$attemptedName\" is already taken.")

class InkfolioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> observeUserSubcollection(
        userId: String,
        subcollection: String,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch; refusing cross-user listener." }
        val path = "users/$uid/$subcollection"
        emitAll(
            db.collection("users").document(uid).collection(subcollection)
                .snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotes(userId: String): Flow<List<RichNote>> =
        observeUserSubcollection(userId, "notes") { docs ->
            docs.mapNotNull {
                it.toObject(RichNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeDiagrams(userId: String): Flow<List<SketchDiagram>> =
        observeUserSubcollection(userId, "diagrams") { docs ->
            docs.mapNotNull {
                it.toObject(SketchDiagram::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeTodos(userId: String): Flow<List<TodoTask>> =
        observeUserSubcollection(userId, "todos") { docs ->
            docs.mapNotNull {
                it.toObject(TodoTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedWith(
                compareBy<TodoTask> { it.completed }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
        }

    fun observeLinkedApps(userId: String): Flow<List<LinkedApp>> =
        observeUserSubcollection(userId, "linked_apps") { docs ->
            docs.mapNotNull {
                it.toObject(LinkedApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeNotifications(userId: String): Flow<List<CustomNotification>> =
        observeUserSubcollection(userId, "notifications") { docs ->
            docs.mapNotNull {
                it.toObject(CustomNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeBackupSnapshots(userId: String): Flow<List<BackupSnapshot>> =
        observeUserSubcollection(userId, "backup_snapshots") { docs ->
            docs.mapNotNull {
                it.toObject(BackupSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeTodoCategories(userId: String): Flow<List<TodoCategory>> =
        observeUserSubcollection(userId, "todo_categories") { docs ->
            docs.mapNotNull {
                it.toObject(TodoCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch; refusing cross-user profile listener." }
        val path = "user_profiles/$uid"
        emitAll(
            db.collection("user_profiles").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSyncMetadata(userId: String): Flow<SyncStatusInfo> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch; refusing sync observer." }

        val userDoc = db.collection("users").document(uid)
        val notesMeta = userDoc.collection("notes").snapshots(MetadataChanges.INCLUDE).map { it.metadata }
        val diagramsMeta = userDoc.collection("diagrams").snapshots(MetadataChanges.INCLUDE).map { it.metadata }
        val todosMeta = userDoc.collection("todos").snapshots(MetadataChanges.INCLUDE).map { it.metadata }

        var lastServerSyncMillis: Long? = null

        emitAll(
            combine(notesMeta, diagramsMeta, todosMeta) { m1, m2, m3 ->
                val anyPending = m1.hasPendingWrites() || m2.hasPendingWrites() || m3.hasPendingWrites()
                val allFromCache = m1.isFromCache && m2.isFromCache && m3.isFromCache
                if (!anyPending && !allFromCache) {
                    lastServerSyncMillis = System.currentTimeMillis()
                }
                when {
                    anyPending -> SyncStatusInfo(
                        health = SyncHealth.SYNCING,
                        hasPendingWrites = true,
                        isFromCache = allFromCache,
                        lastSyncedMillis = lastServerSyncMillis,
                        detailText = "Syncing changes to Cloud Firestore…"
                    )
                    allFromCache -> SyncStatusInfo(
                        health = SyncHealth.OFFLINE_CACHED,
                        hasPendingWrites = false,
                        isFromCache = true,
                        lastSyncedMillis = lastServerSyncMillis,
                        detailText = "Offline cache active • Will auto-sync when online"
                    )
                    else -> SyncStatusInfo(
                        health = SyncHealth.SYNCED,
                        hasPendingWrites = false,
                        isFromCache = false,
                        lastSyncedMillis = lastServerSyncMillis ?: System.currentTimeMillis(),
                        detailText = "All notes, sketches, tasks & alerts live-synced"
                    )
                }
            }.catch { error ->
                if (error is CancellationException) throw error
                emit(
                    SyncStatusInfo(
                        health = SyncHealth.ERROR,
                        hasPendingWrites = false,
                        isFromCache = true,
                        lastSyncedMillis = lastServerSyncMillis,
                        detailText = error.localizedMessage ?: "Sync connection interrupted"
                    )
                )
            }
        )
    }

    suspend fun syncPendingWrites(): Result<Unit> = try {
        requireUserId()
        db.waitForPendingWrites().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveNote(
        noteId: String?,
        title: String,
        plainText: String,
        spans: List<StyledSpanRecord>,
        accentColorHex: Long
    ): Result<String> {
        val cleanTitle = title.trim().take(120)
        val cleanText = plainText.take(20000)
        val serializedSpans = spans
            .filter { it.end > it.start && it.start >= 0 && it.end <= cleanText.length }
            .take(300)
            .map { it.toMap() }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val collectionRef = db.collection("users").document(uid).collection("notes")
            if (noteId.isNullOrBlank()) {
                val docRef = collectionRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "plainText" to cleanText,
                    "spans" to serializedSpans,
                    "accentColorHex" to accentColorHex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = collectionRef.document(noteId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "plainText" to cleanText,
                        "spans" to serializedSpans,
                        "accentColorHex" to accentColorHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(noteId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (noteId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> =
        deleteFromUserSubcollection("notes", noteId)

    suspend fun saveDiagram(
        diagramId: String?,
        title: String,
        paperColorHex: Long,
        showGrid: Boolean,
        strokes: List<StrokeRecord>
    ): Result<String> {
        val cleanTitle = title.trim().ifBlank { "Untitled Diagram" }.take(120)
        val serializedStrokes = strokes
            .filter { it.xs.isNotEmpty() && it.ys.isNotEmpty() }
            .take(250)
            .map { it.toMap() }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagrams"
        return try {
            val uid = requireUserId()
            val collectionRef = db.collection("users").document(uid).collection("diagrams")
            if (diagramId.isNullOrBlank()) {
                val docRef = collectionRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "paperColorHex" to paperColorHex,
                    "showGrid" to showGrid,
                    "strokes" to serializedStrokes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = collectionRef.document(diagramId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "paperColorHex" to paperColorHex,
                        "showGrid" to showGrid,
                        "strokes" to serializedStrokes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(diagramId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (diagramId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteDiagram(diagramId: String): Result<Unit> =
        deleteFromUserSubcollection("diagrams", diagramId)

    suspend fun addTodo(
        title: String,
        note: String?,
        category: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(300)
        require(cleanTitle.isNotEmpty()) { "Task title cannot be empty" }
        val cleanCategory = category.trim().ifBlank { "Personal" }.take(40)
        val cleanNote = note?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todos"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("todos").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "note" to cleanNote,
                "category" to cleanCategory,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTodoCompleted(todoId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todos/$todoId"
        return try {
            val uid = requireUserId()
            require(todoId.isNotBlank()) { "Todo ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("todos").document(todoId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTodo(todoId: String): Result<Unit> =
        deleteFromUserSubcollection("todos", todoId)

    suspend fun updateTodoCategory(todoId: String, category: String): Result<Unit> {
        val cleanCategory = category.trim().ifBlank { "Personal" }.take(40)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todos/$todoId"
        return try {
            val uid = requireUserId()
            require(todoId.isNotBlank()) { "Todo ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("todos").document(todoId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "category" to cleanCategory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createTodoCategory(name: String, colorHex: Long): Result<String> {
        val cleanName = name.trim().take(40)
        require(cleanName.isNotEmpty()) { "Category name cannot be empty" }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/todo_categories"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("todo_categories").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "colorHex" to colorHex,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTodoCategory(categoryId: String): Result<Unit> =
        deleteFromUserSubcollection("todo_categories", categoryId)

    suspend fun findAvailableRelatedNames(
        baseName: String,
        excludeNormalized: String,
        currentUid: String
    ): List<String> = coroutineScope {
        val candidates = UsernameSuggestionHelper.generateRelatedCandidates(baseName)
            .filter { it != excludeNormalized }
        val checks = candidates.map { candidate ->
            async {
                val snap = runCatching {
                    db.collection("username_claims").document(candidate).get().await()
                }.getOrNull()
                if (snap != null && (!snap.exists() || snap.getString("ownerUid") == currentUid)) {
                    candidate
                } else {
                    null
                }
            }
        }
        checks.awaitAll().filterNotNull().take(6)
    }

    suspend fun saveUserProfile(
        displayName: String,
        updatePhoto: Boolean,
        photoBase64: String?
    ): Result<UserProfile> {
        val cleanDisplay = displayName.trim()
        if (!UsernameSuggestionHelper.isValidDisplayName(cleanDisplay)) {
            return Result.failure(
                IllegalArgumentException("Profile name must be 3–30 characters with letters or numbers.")
            )
        }
        if (updatePhoto && photoBase64 != null && photoBase64.length > 160_000) {
            return Result.failure(
                IllegalArgumentException("Profile photo is too large. Please choose a smaller photo.")
            )
        }
        val newNormalized = UsernameSuggestionHelper.normalizeProfileHandle(cleanDisplay)
        var docPath = "user_profiles/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("user_profiles").document(uid)
            docPath = profileRef.path
            val newClaimRef = db.collection("username_claims").document(newNormalized)

            val savedProfile = db.runTransaction { transaction ->
                val profileSnap = transaction.get(profileRef)
                val newClaimSnap = transaction.get(newClaimRef)
                val oldNormalized = profileSnap.getString("normalizedName")
                val oldClaimSnap = if (!oldNormalized.isNullOrBlank() && oldNormalized != newNormalized) {
                    transaction.get(db.collection("username_claims").document(oldNormalized))
                } else {
                    null
                }

                if (newClaimSnap.exists() && newClaimSnap.getString("ownerUid") != uid) {
                    throw UsernameTakenException(cleanDisplay, newNormalized)
                }

                // Release old claim if user is switching names and owns the old claim
                if (oldClaimSnap != null && oldClaimSnap.exists() && oldClaimSnap.getString("ownerUid") == uid) {
                    transaction.delete(oldClaimSnap.reference)
                }

                if (!newClaimSnap.exists()) {
                    transaction.set(
                        newClaimRef,
                        mapOf(
                            "ownerUid" to uid,
                            "displayName" to cleanDisplay,
                            "normalizedName" to newNormalized,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.update(
                        newClaimRef,
                        mapOf(
                            "displayName" to cleanDisplay,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val existingPhoto = profileSnap.getString("photoBase64")
                val resolvedPhoto = if (updatePhoto) photoBase64 else existingPhoto

                if (!profileSnap.exists()) {
                    val createPayload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "displayName" to cleanDisplay,
                        "normalizedName" to newNormalized,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!resolvedPhoto.isNullOrBlank()) {
                        createPayload["photoBase64"] = resolvedPhoto
                    }
                    transaction.set(profileRef, createPayload)
                } else {
                    val updatePayload = mutableMapOf<String, Any>(
                        "displayName" to cleanDisplay,
                        "normalizedName" to newNormalized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (updatePhoto) {
                        if (photoBase64.isNullOrBlank()) {
                            updatePayload["photoBase64"] = FieldValue.delete()
                        } else {
                            updatePayload["photoBase64"] = photoBase64
                        }
                    }
                    transaction.update(profileRef, updatePayload)
                }

                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = cleanDisplay,
                    normalizedName = newNormalized,
                    photoBase64 = resolvedPhoto
                )
            }.await()

            runCatching {
                auth.currentUser?.updateProfile(
                    userProfileChangeRequest { this.displayName = cleanDisplay }
                )?.await()
            }

            Result.success(savedProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val taken = generateSequence<Throwable>(e) { it.cause }
                .filterIsInstance<UsernameTakenException>()
                .firstOrNull()
            val uid = auth.currentUser?.uid
            if (taken != null && uid != null) {
                val suggestions = findAvailableRelatedNames(cleanDisplay, newNormalized, uid)
                return Result.failure(UsernameTakenException(cleanDisplay, newNormalized, suggestions))
            }
            val firestoreError = generateSequence<Throwable>(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && uid != null) {
                val claimSnap = runCatching {
                    db.collection("username_claims").document(newNormalized).get().await()
                }.getOrNull()
                if (claimSnap != null && claimSnap.exists() && claimSnap.getString("ownerUid") != uid) {
                    val suggestions = findAvailableRelatedNames(cleanDisplay, newNormalized, uid)
                    return Result.failure(UsernameTakenException(cleanDisplay, newNormalized, suggestions))
                }
            }
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun linkApp(
        appName: String,
        packageName: String,
        categoryLabel: String,
        customScheme: String? = null
    ): Result<Unit> {
        val cleanName = appName.trim().take(100)
        val cleanPackage = packageName.trim().take(200)
        require(cleanName.isNotEmpty() && cleanPackage.isNotEmpty()) {
            "App name and package name are required"
        }
        val cleanCategory = categoryLabel.trim().ifBlank { "Messaging" }.take(40)
        val cleanScheme = customScheme?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/linked_apps"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("linked_apps").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "appName" to cleanName,
                "packageName" to cleanPackage,
                "categoryLabel" to cleanCategory,
                "customScheme" to cleanScheme,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlinkApp(appId: String): Result<Unit> =
        deleteFromUserSubcollection("linked_apps", appId)

    suspend fun recordNotification(
        title: String,
        message: String,
        priority: NotificationPriority,
        targetAppName: String,
        targetPackageName: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        val cleanMessage = message.trim().take(2000)
        require(cleanTitle.isNotEmpty() && cleanMessage.isNotEmpty()) {
            "Notification title and message cannot be empty"
        }
        val cleanTargetName = targetAppName.trim().ifBlank { "Share Sheet" }.take(100)
        val cleanTargetPackage = targetPackageName.trim().take(200)

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "message" to cleanMessage,
                "priorityTag" to priority.label,
                "targetAppName" to cleanTargetName,
                "targetPackageName" to cleanTargetPackage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> =
        deleteFromUserSubcollection("notifications", notificationId)

    suspend fun createBackupSnapshot(
        label: String,
        bundle: WorkspaceBackupBundle
    ): Result<String> {
        val cleanLabel = label.trim().ifBlank { "Studio Restore Point" }.take(80)
        val payloadJson = BackupSerializer.serializePayloadJson(bundle)
        if (payloadJson.length > 780_000) {
            return Result.failure(
                IllegalStateException("Workspace is too large for a single cloud snapshot. Export a local JSON backup file instead.")
            )
        }
        val sha = BackupSerializer.sha256Hex(payloadJson)
        val summary = bundle.summaryLine().take(200)
        val total = bundle.totalItemCount.coerceIn(0, 10000)

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/backup_snapshots"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("backup_snapshots").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "label" to cleanLabel,
                "summaryText" to summary,
                "payloadJson" to payloadJson,
                "checksumSha256" to sha,
                "totalItems" to total,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBackupSnapshot(snapshotId: String): Result<Unit> =
        deleteFromUserSubcollection("backup_snapshots", snapshotId)

    suspend fun restoreWorkspaceBackup(
        bundle: WorkspaceBackupBundle,
        replaceExisting: Boolean
    ): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path

            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            if (replaceExisting) {
                val subcollections = listOf(
                    "notes",
                    "diagrams",
                    "todos",
                    "todo_categories",
                    "linked_apps",
                    "notifications"
                )
                for (sub in subcollections) {
                    val existingDocs = userRef.collection(sub).get().await()
                    for (doc in existingDocs.documents) {
                        operations.add { batch -> batch.delete(doc.reference) }
                    }
                }
            }

            bundle.notes.forEach { note ->
                val cleanTitle = note.title.trim().take(120)
                val cleanText = note.plainText.take(20000)
                val spans = note.parsedSpans()
                    .filter { it.end > it.start && it.start >= 0 && it.end <= cleanText.length }
                    .take(300)
                    .map { it.toMap() }
                val ref = userRef.collection("notes").document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "plainText" to cleanText,
                    "spans" to spans,
                    "accentColorHex" to note.accentColorHex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                operations.add { batch -> batch.set(ref, payload) }
            }

            bundle.diagrams.forEach { diagram ->
                val cleanTitle = diagram.title.trim().ifBlank { "Untitled Diagram" }.take(120)
                val strokes = diagram.parsedStrokes()
                    .filter { it.xs.isNotEmpty() && it.ys.isNotEmpty() }
                    .take(250)
                    .map { it.toMap() }
                val ref = userRef.collection("diagrams").document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "paperColorHex" to diagram.paperColorHex,
                    "showGrid" to diagram.showGrid,
                    "strokes" to strokes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                operations.add { batch -> batch.set(ref, payload) }
            }

            bundle.todos.forEach { todo ->
                val cleanTitle = todo.title.trim().take(300)
                if (cleanTitle.isNotEmpty()) {
                    val ref = userRef.collection("todos").document()
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "note" to todo.note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                        "category" to todo.category.trim().ifBlank { "Personal" }.take(40),
                        "completed" to todo.completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    operations.add { batch -> batch.set(ref, payload) }
                }
            }

            bundle.todoCategories.forEach { cat ->
                val cleanName = cat.name.trim().take(40)
                if (cleanName.isNotEmpty()) {
                    val ref = userRef.collection("todo_categories").document()
                    val payload = mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "colorHex" to cat.colorHex,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    operations.add { batch -> batch.set(ref, payload) }
                }
            }

            bundle.linkedApps.forEach { app ->
                val cleanName = app.appName.trim().take(100)
                val cleanPkg = app.packageName.trim().take(200)
                if (cleanName.isNotEmpty() && cleanPkg.isNotEmpty()) {
                    val ref = userRef.collection("linked_apps").document()
                    val payload = mapOf(
                        "userId" to uid,
                        "appName" to cleanName,
                        "packageName" to cleanPkg,
                        "categoryLabel" to app.categoryLabel.trim().ifBlank { "Messaging" }.take(40),
                        "customScheme" to app.customScheme?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    operations.add { batch -> batch.set(ref, payload) }
                }
            }

            bundle.notifications.forEach { notif ->
                val cleanTitle = notif.title.trim().take(120)
                val cleanMsg = notif.message.trim().take(2000)
                if (cleanTitle.isNotEmpty() && cleanMsg.isNotEmpty()) {
                    val ref = userRef.collection("notifications").document()
                    val payload = mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "message" to cleanMsg,
                        "priorityTag" to NotificationPriority.fromWire(notif.priorityTag).label,
                        "targetAppName" to notif.targetAppName.trim().ifBlank { "Share Sheet" }.take(100),
                        "targetPackageName" to notif.targetPackageName.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    operations.add { batch -> batch.set(ref, payload) }
                }
            }

            // Execute in batches <= 400 writes (well below Firestore's 500-op batch limit)
            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(bundle.totalItemCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun deleteFromUserSubcollection(
        subcollection: String,
        docId: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID must not be blank for deletion" }
            val docRef = db.collection("users").document(uid).collection(subcollection).document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
