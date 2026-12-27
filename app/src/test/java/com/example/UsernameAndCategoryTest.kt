package com.example

import com.example.model.TodoCategory
import com.example.model.WorkspaceBackupBundle
import com.example.util.UsernameSuggestionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsernameAndCategoryTest {

    @Test
    fun normalizeProfileHandle_formatsArbitraryNamesSafely() {
        assertEquals("umar_khan", UsernameSuggestionHelper.normalizeProfileHandle("  Umar   Khan  "))
        assertEquals("aisha_studio_99", UsernameSuggestionHelper.normalizeProfileHandle("Aisha.Studio-99!"))
        assertEquals("ab", UsernameSuggestionHelper.normalizeProfileHandle("ab"))
        assertTrue(UsernameSuggestionHelper.normalizeProfileHandle("a".repeat(45)).length <= 30)
    }

    @Test
    fun isValidDisplayName_enforcesLengthAndAlphanumericRules() {
        assertTrue(UsernameSuggestionHelper.isValidDisplayName("Umar Studio"))
        assertTrue(UsernameSuggestionHelper.isValidDisplayName("Ali_01"))
        assertFalse(UsernameSuggestionHelper.isValidDisplayName("ab"))
        assertFalse(UsernameSuggestionHelper.isValidDisplayName("!!!___"))
        assertFalse(UsernameSuggestionHelper.isValidDisplayName("a".repeat(31)))
    }

    @Test
    fun generateRelatedCandidates_producesUniqueValidAlternativesExcludingBase() {
        val candidates = UsernameSuggestionHelper.generateRelatedCandidates("Umar Khan")
        assertTrue(candidates.size >= 6)
        assertFalse(candidates.contains("umar_khan"))
        assertEquals(candidates.size, candidates.distinct().size)
        val regex = Regex("^[a-z0-9_]{3,30}$")
        assertTrue(candidates.all { regex.matches(it) && it.contains("umar_khan") })
    }

    @Test
    fun workspaceBackupBundle_includesTodoCategoriesInCountsAndSummary() {
        val bundle = WorkspaceBackupBundle(
            todoCategories = listOf(
                TodoCategory(id = "c1", name = "Design Sprint", colorHex = 0xFF00796BL),
                TodoCategory(id = "c2", name = "Fitness", colorHex = 0xFF1C7C54L)
            )
        )
        assertEquals(2, bundle.totalItemCount)
        assertTrue(bundle.summaryLine().contains("2 categories"))
        assertEquals("Design Sprint", bundle.todoCategories[0].name)
        assertEquals(0xFF00796BL, bundle.todoCategories[0].colorHex)
        assertNotEquals(0L, bundle.todoCategories[1].colorHex)
    }
}
