package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

data class StyledSpanRecord(
    val start: Int = 0,
    val end: Int = 0,
    val colorHex: Long = 0xFF1B2230L,
    val highlightColorHex: Long = 0L,
    val fontSizeSp: Int = 16,
    val bold: Boolean = false,
    val italic: Boolean = false
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("start", start.toLong())
        put("end", end.toLong())
        put("colorHex", colorHex)
        if (highlightColorHex != 0L) {
            put("highlightColorHex", highlightColorHex)
        }
        put("fontSizeSp", fontSizeSp.toLong())
        put("bold", bold)
        put("italic", italic)
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): StyledSpanRecord = StyledSpanRecord(
            start = (map["start"] as? Number)?.toInt() ?: 0,
            end = (map["end"] as? Number)?.toInt() ?: 0,
            colorHex = (map["colorHex"] as? Number)?.toLong() ?: 0xFF1B2230L,
            highlightColorHex = (map["highlightColorHex"] as? Number)?.toLong() ?: 0L,
            fontSizeSp = ((map["fontSizeSp"] as? Number)?.toInt() ?: 16).coerceIn(10, 56),
            bold = map["bold"] as? Boolean ?: false,
            italic = map["italic"] as? Boolean ?: false
        )
    }
}

@Keep
@IgnoreExtraProperties
data class RichNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val plainText: String = "",
    @get:PropertyName("spans")
    @PropertyName("spans")
    val spans: List<Map<String, Any>> = emptyList(),
    val accentColorHex: Long = 0xFF2454D8L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedSpans(): List<StyledSpanRecord> =
        spans.map { StyledSpanRecord.fromMap(it) }
            .filter { it.end > it.start && it.start >= 0 }
}

data class StrokeRecord(
    val colorHex: Long = 0xFF1B2230L,
    val strokeWidth: Float = 5f,
    val alpha: Float = 1f,
    val isEraser: Boolean = false,
    val xs: List<Float> = emptyList(),
    val ys: List<Float> = emptyList()
) {
    fun toMap(): Map<String, Any> = buildMap {
        put("colorHex", colorHex)
        put("strokeWidth", strokeWidth.toDouble())
        put("alpha", alpha.toDouble())
        if (isEraser) {
            put("isEraser", true)
        }
        put("xs", xs.map { it.toDouble() })
        put("ys", ys.map { it.toDouble() })
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): StrokeRecord {
            val rawXs = (map["xs"] as? List<*>)?.mapNotNull { (it as? Number)?.toFloat() } ?: emptyList()
            val rawYs = (map["ys"] as? List<*>)?.mapNotNull { (it as? Number)?.toFloat() } ?: emptyList()
            val count = minOf(rawXs.size, rawYs.size)
            return StrokeRecord(
                colorHex = (map["colorHex"] as? Number)?.toLong() ?: 0xFF1B2230L,
                strokeWidth = ((map["strokeWidth"] as? Number)?.toFloat() ?: 5f).coerceIn(1f, 48f),
                alpha = ((map["alpha"] as? Number)?.toFloat() ?: 1f).coerceIn(0.1f, 1f),
                isEraser = map["isEraser"] as? Boolean ?: false,
                xs = rawXs.take(count),
                ys = rawYs.take(count)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SketchDiagram(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val paperColorHex: Long = 0xFFFAF7F2L,
    val showGrid: Boolean = true,
    val strokes: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStrokes(): List<StrokeRecord> =
        strokes.map { StrokeRecord.fromMap(it) }
            .filter { it.xs.isNotEmpty() && it.ys.isNotEmpty() }
}

@Keep
@IgnoreExtraProperties
data class TodoTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String? = null,
    val category: String = "Personal",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LinkedApp(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appName: String = "",
    val packageName: String = "",
    val categoryLabel: String = "Messaging",
    val customScheme: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class NotificationPriority(val label: String) {
    URGENT("Urgent"),
    REMINDER("Reminder"),
    UPDATE("Update"),
    INFO("Info");

    companion object {
        fun fromWire(raw: String): NotificationPriority =
            entries.firstOrNull { it.label == raw } ?: REMINDER
    }
}

@Keep
@IgnoreExtraProperties
data class CustomNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val priorityTag: String = NotificationPriority.REMINDER.label,
    val targetAppName: String = "",
    val targetPackageName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TodoCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: Long = 0xFF1E56D9L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val normalizedName: String = "",
    val photoBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val summaryText: String = "",
    val payloadJson: String = "",
    val checksumSha256: String = "",
    val totalItems: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SyncHealth {
    SYNCING,
    SYNCED,
    OFFLINE_CACHED,
    ERROR
}

data class SyncStatusInfo(
    val health: SyncHealth = SyncHealth.SYNCING,
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = true,
    val lastSyncedMillis: Long? = null,
    val detailText: String = "Connecting to cloud sync…"
)

data class WorkspaceBackupBundle(
    val notes: List<RichNote> = emptyList(),
    val diagrams: List<SketchDiagram> = emptyList(),
    val todos: List<TodoTask> = emptyList(),
    val todoCategories: List<TodoCategory> = emptyList(),
    val linkedApps: List<LinkedApp> = emptyList(),
    val notifications: List<CustomNotification> = emptyList(),
    val exportedAtMillis: Long = System.currentTimeMillis()
) {
    val totalItemCount: Int
        get() = notes.size + diagrams.size + todos.size + todoCategories.size + linkedApps.size + notifications.size

    fun summaryLine(): String =
        buildString {
            append("${notes.size} notes • ${diagrams.size} sketches • ${todos.size} tasks")
            if (todoCategories.isNotEmpty()) {
                append(" • ${todoCategories.size} categories")
            }
            append(" • ${linkedApps.size} apps • ${notifications.size} alerts")
        }
}
