package com.example.util

import com.example.model.CustomNotification
import com.example.model.LinkedApp
import com.example.model.NotificationPriority
import com.example.model.RichNote
import com.example.model.SketchDiagram
import com.example.model.StrokeRecord
import com.example.model.StyledSpanRecord
import com.example.model.TodoCategory
import com.example.model.TodoTask
import com.example.model.WorkspaceBackupBundle
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class ParsedBackupFile(
    val bundle: WorkspaceBackupBundle,
    val checksumValid: Boolean,
    val checksumSha256: String
)

object BackupSerializer {

    private const val BACKUP_FORMAT_VERSION = 1

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Serializes the workspace payload JSON (used inside Cloud Backup Snapshots).
     */
    fun serializePayloadJson(bundle: WorkspaceBackupBundle): String {
        val root = JSONObject()
        root.put("formatVersion", BACKUP_FORMAT_VERSION)
        root.put("exportedAtMillis", bundle.exportedAtMillis)

        root.put("notes", JSONArray().apply {
            bundle.notes.forEach { note ->
                put(JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("plainText", note.plainText)
                    put("accentColorHex", note.accentColorHex)
                    put("spans", JSONArray().apply {
                        note.parsedSpans().forEach { span ->
                            put(JSONObject().apply {
                                put("start", span.start)
                                put("end", span.end)
                                put("colorHex", span.colorHex)
                                if (span.highlightColorHex != 0L) {
                                    put("highlightColorHex", span.highlightColorHex)
                                }
                                put("fontSizeSp", span.fontSizeSp)
                                put("bold", span.bold)
                                put("italic", span.italic)
                            })
                        }
                    })
                })
            }
        })

        root.put("diagrams", JSONArray().apply {
            bundle.diagrams.forEach { diagram ->
                put(JSONObject().apply {
                    put("id", diagram.id)
                    put("title", diagram.title)
                    put("paperColorHex", diagram.paperColorHex)
                    put("showGrid", diagram.showGrid)
                    put("strokes", JSONArray().apply {
                        diagram.parsedStrokes().forEach { stroke ->
                            put(JSONObject().apply {
                                put("colorHex", stroke.colorHex)
                                put("strokeWidth", stroke.strokeWidth.toDouble())
                                put("alpha", stroke.alpha.toDouble())
                                if (stroke.isEraser) {
                                    put("isEraser", true)
                                }
                                put("xs", JSONArray().apply { stroke.xs.forEach { put(it.toDouble()) } })
                                put("ys", JSONArray().apply { stroke.ys.forEach { put(it.toDouble()) } })
                            })
                        }
                    })
                })
            }
        })

        root.put("todos", JSONArray().apply {
            bundle.todos.forEach { todo ->
                put(JSONObject().apply {
                    put("id", todo.id)
                    put("title", todo.title)
                    if (!todo.note.isNullOrBlank()) {
                        put("note", todo.note)
                    }
                    put("category", todo.category)
                    put("completed", todo.completed)
                })
            }
        })

        if (bundle.todoCategories.isNotEmpty()) {
            root.put("todoCategories", JSONArray().apply {
                bundle.todoCategories.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("colorHex", cat.colorHex)
                    })
                }
            })
        }

        root.put("linkedApps", JSONArray().apply {
            bundle.linkedApps.forEach { app ->
                put(JSONObject().apply {
                    put("id", app.id)
                    put("appName", app.appName)
                    put("packageName", app.packageName)
                    put("categoryLabel", app.categoryLabel)
                    if (!app.customScheme.isNullOrBlank()) {
                        put("customScheme", app.customScheme)
                    }
                })
            }
        })

        root.put("notifications", JSONArray().apply {
            bundle.notifications.forEach { notif ->
                put(JSONObject().apply {
                    put("id", notif.id)
                    put("title", notif.title)
                    put("message", notif.message)
                    put("priorityTag", notif.priorityTag)
                    put("targetAppName", notif.targetAppName)
                    put("targetPackageName", notif.targetPackageName)
                })
            }
        })

        return root.toString()
    }

    /**
     * Wraps payload JSON + SHA-256 integrity envelope for local SAF JSON file export.
     */
    fun serializeExportEnvelope(bundle: WorkspaceBackupBundle): String {
        val payloadObj = JSONObject(serializePayloadJson(bundle))
        val sha = sha256Hex(payloadObj.toString())
        val envelope = JSONObject()
        envelope.put("app", "Inkfolio")
        envelope.put("formatVersion", BACKUP_FORMAT_VERSION)
        envelope.put("checksumSha256", sha)
        envelope.put("summary", bundle.summaryLine())
        envelope.put("payload", payloadObj)
        return envelope.toString(2)
    }

    fun deserializeBackupJson(rawJson: String, expectedChecksum: String? = null): Result<ParsedBackupFile> =
        runCatching {
            val top = JSONObject(rawJson)
            val payloadObj: JSONObject
            val payloadStringForHash: String
            val embeddedChecksum: String?

            if (top.has("payload") && top.opt("payload") is JSONObject) {
                payloadObj = top.getJSONObject("payload")
                payloadStringForHash = payloadObj.toString()
                embeddedChecksum = top.optString("checksumSha256", "").takeIf { it.length == 64 }
            } else {
                payloadObj = top
                payloadStringForHash = rawJson
                embeddedChecksum = expectedChecksum
            }

            val actualSha = sha256Hex(payloadStringForHash)
            val checkTarget = expectedChecksum ?: embeddedChecksum
            val checksumValid = checkTarget == null || checkTarget.equals(actualSha, ignoreCase = true)

            val notes = mutableListOf<RichNote>()
            val notesArray = payloadObj.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notesArray.length()) {
                val obj = notesArray.optJSONObject(i) ?: continue
                val spansArr = obj.optJSONArray("spans") ?: JSONArray()
                val spansList = mutableListOf<Map<String, Any>>()
                for (s in 0 until spansArr.length()) {
                    val spObj = spansArr.optJSONObject(s) ?: continue
                    val record = StyledSpanRecord(
                        start = spObj.optInt("start", 0),
                        end = spObj.optInt("end", 0),
                        colorHex = spObj.optLong("colorHex", 0xFF1B2230L),
                        highlightColorHex = spObj.optLong("highlightColorHex", 0L),
                        fontSizeSp = spObj.optInt("fontSizeSp", 16).coerceIn(10, 56),
                        bold = spObj.optBoolean("bold", false),
                        italic = spObj.optBoolean("italic", false)
                    )
                    if (record.end > record.start) {
                        spansList.add(record.toMap())
                    }
                }
                notes.add(
                    RichNote(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "").take(120),
                        plainText = obj.optString("plainText", "").take(20000),
                        spans = spansList.take(300),
                        accentColorHex = obj.optLong("accentColorHex", 0xFF2454D8L)
                    )
                )
            }

            val diagrams = mutableListOf<SketchDiagram>()
            val diagramsArray = payloadObj.optJSONArray("diagrams") ?: JSONArray()
            for (i in 0 until diagramsArray.length()) {
                val obj = diagramsArray.optJSONObject(i) ?: continue
                val strokesArr = obj.optJSONArray("strokes") ?: JSONArray()
                val strokesList = mutableListOf<Map<String, Any>>()
                for (k in 0 until strokesArr.length()) {
                    val stObj = strokesArr.optJSONObject(k) ?: continue
                    val xsArr = stObj.optJSONArray("xs") ?: JSONArray()
                    val ysArr = stObj.optJSONArray("ys") ?: JSONArray()
                    val xs = (0 until xsArr.length()).map { xsArr.optDouble(it, 0.0).toFloat() }
                    val ys = (0 until ysArr.length()).map { ysArr.optDouble(it, 0.0).toFloat() }
                    val count = minOf(xs.size, ys.size)
                    if (count > 0) {
                        val record = StrokeRecord(
                            colorHex = stObj.optLong("colorHex", 0xFF1B2230L),
                            strokeWidth = stObj.optDouble("strokeWidth", 5.0).toFloat().coerceIn(1f, 48f),
                            alpha = stObj.optDouble("alpha", 1.0).toFloat().coerceIn(0.1f, 1f),
                            isEraser = stObj.optBoolean("isEraser", false),
                            xs = xs.take(count),
                            ys = ys.take(count)
                        )
                        strokesList.add(record.toMap())
                    }
                }
                diagrams.add(
                    SketchDiagram(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", "Untitled Diagram").ifBlank { "Untitled Diagram" }.take(120),
                        paperColorHex = obj.optLong("paperColorHex", 0xFFFAF7F2L),
                        showGrid = obj.optBoolean("showGrid", true),
                        strokes = strokesList.take(250)
                    )
                )
            }

            val todos = mutableListOf<TodoTask>()
            val todosArray = payloadObj.optJSONArray("todos") ?: JSONArray()
            for (i in 0 until todosArray.length()) {
                val obj = todosArray.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim().take(300)
                if (title.isNotEmpty()) {
                    todos.add(
                        TodoTask(
                            id = obj.optString("id", ""),
                            title = title,
                            note = obj.optString("note", "").takeIf { it.isNotBlank() }?.take(500),
                            category = obj.optString("category", "Personal").ifBlank { "Personal" }.take(40),
                            completed = obj.optBoolean("completed", false)
                        )
                    )
                }
            }

            val linkedApps = mutableListOf<LinkedApp>()
            val appsArray = payloadObj.optJSONArray("linkedApps") ?: JSONArray()
            for (i in 0 until appsArray.length()) {
                val obj = appsArray.optJSONObject(i) ?: continue
                val appName = obj.optString("appName", "").trim().take(100)
                val pkg = obj.optString("packageName", "").trim().take(200)
                if (appName.isNotEmpty() && pkg.isNotEmpty()) {
                    linkedApps.add(
                        LinkedApp(
                            id = obj.optString("id", ""),
                            appName = appName,
                            packageName = pkg,
                            categoryLabel = obj.optString("categoryLabel", "Messaging").ifBlank { "Messaging" }.take(40),
                            customScheme = obj.optString("customScheme", "").takeIf { it.isNotBlank() }?.take(200)
                        )
                    )
                }
            }

            val notifications = mutableListOf<CustomNotification>()
            val notifsArray = payloadObj.optJSONArray("notifications") ?: JSONArray()
            for (i in 0 until notifsArray.length()) {
                val obj = notifsArray.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim().take(120)
                val msg = obj.optString("message", "").trim().take(2000)
                if (title.isNotEmpty() && msg.isNotEmpty()) {
                    notifications.add(
                        CustomNotification(
                            id = obj.optString("id", ""),
                            title = title,
                            message = msg,
                            priorityTag = NotificationPriority.fromWire(obj.optString("priorityTag", "Reminder")).label,
                            targetAppName = obj.optString("targetAppName", "Share Sheet").ifBlank { "Share Sheet" }.take(100),
                            targetPackageName = obj.optString("targetPackageName", "").take(200)
                        )
                    )
                }
            }

            val todoCategories = mutableListOf<TodoCategory>()
            val catsArray = payloadObj.optJSONArray("todoCategories") ?: JSONArray()
            for (i in 0 until catsArray.length()) {
                val obj = catsArray.optJSONObject(i) ?: continue
                val catName = obj.optString("name", "").trim().take(40)
                if (catName.isNotEmpty()) {
                    todoCategories.add(
                        TodoCategory(
                            id = obj.optString("id", ""),
                            name = catName,
                            colorHex = obj.optLong("colorHex", 0xFF1E56D9L)
                        )
                    )
                }
            }

            val bundle = WorkspaceBackupBundle(
                notes = notes,
                diagrams = diagrams,
                todos = todos,
                todoCategories = todoCategories,
                linkedApps = linkedApps,
                notifications = notifications,
                exportedAtMillis = payloadObj.optLong("exportedAtMillis", System.currentTimeMillis())
            )
            ParsedBackupFile(
                bundle = bundle,
                checksumValid = checksumValid,
                checksumSha256 = actualSha
            )
        }
}
