package com.example

import com.example.model.CustomNotification
import com.example.model.LinkedApp
import com.example.model.RichNote
import com.example.model.SketchDiagram
import com.example.model.StrokeRecord
import com.example.model.StyledSpanRecord
import com.example.model.TodoTask
import com.example.model.WorkspaceBackupBundle
import com.example.util.BackupSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun strokeRecord_preservesBrushEraserFlagAndWidthClamping() {
        val eraserStroke = StrokeRecord(
            colorHex = 0xFFFAF7F2L,
            strokeWidth = 28f,
            alpha = 1f,
            isEraser = true,
            xs = listOf(0.1f, 0.25f, 0.4f),
            ys = listOf(0.2f, 0.35f, 0.5f)
        )
        val wireMap = eraserStroke.toMap()
        assertEquals(true, wireMap["isEraser"])

        val restored = StrokeRecord.fromMap(wireMap)
        assertEquals(true, restored.isEraser)
        assertEquals(28f, restored.strokeWidth, 0.01f)
        assertEquals(3, restored.xs.size)

        val oversized = StrokeRecord.fromMap(
            mapOf(
                "colorHex" to 0xFF000000L,
                "strokeWidth" to 99.0,
                "alpha" to 1.0,
                "isEraser" to false,
                "xs" to listOf(0.5),
                "ys" to listOf(0.5)
            )
        )
        assertFalse(oversized.isEraser)
        assertEquals(48f, oversized.strokeWidth, 0.01f)
    }

    @Test
    fun workspaceBackupBundle_computesTotalCountsAndSummary() {
        val bundle = WorkspaceBackupBundle(
            notes = listOf(
                RichNote(
                    id = "n1",
                    title = "Launch",
                    plainText = "Important highlighted sentence",
                    spans = listOf(
                        StyledSpanRecord(
                            start = 10,
                            end = 21,
                            colorHex = 0xFF1E56D9L,
                            highlightColorHex = 0xB3FFF176L,
                            fontSizeSp = 22,
                            bold = true
                        ).toMap()
                    )
                )
            ),
            diagrams = listOf(
                SketchDiagram(
                    id = "d1",
                    title = "Flow",
                    strokes = listOf(
                        StrokeRecord(isEraser = true, strokeWidth = 20f, xs = listOf(0.2f), ys = listOf(0.3f)).toMap()
                    )
                )
            ),
            todos = listOf(
                TodoTask(id = "t1", title = "Ship release", completed = true)
            ),
            linkedApps = listOf(
                LinkedApp(id = "a1", appName = "Messages", packageName = "com.google.android.apps.messaging")
            ),
            notifications = listOf(
                CustomNotification(id = "c1", title = "Heads up", message = "Build green")
            )
        )

        assertEquals(5, bundle.totalItemCount)
        assertTrue(bundle.summaryLine().contains("1 notes"))
        assertTrue(bundle.summaryLine().contains("1 sketches"))
        assertTrue(bundle.summaryLine().contains("1 tasks"))
    }

    @Test
    fun sha256Hex_isDeterministicAndDetectsTampering() {
        val original = "{\"notes\":[{\"title\":\"Studio\"}],\"strokes\":[{\"isEraser\":true}]}"
        val modified = "{\"notes\":[{\"title\":\"Tampered\"}],\"strokes\":[{\"isEraser\":true}]}"

        val hash1 = BackupSerializer.sha256Hex(original)
        val hash2 = BackupSerializer.sha256Hex(original)
        val tamperedHash = BackupSerializer.sha256Hex(modified)

        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
        assertNotEquals(hash1, tamperedHash)
    }
}
