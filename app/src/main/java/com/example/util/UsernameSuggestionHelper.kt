package com.example.util

/**
 * Normalizes and validates user profile names for atomic Firestore uniqueness checks
 * (`/username_claims/{normalizedName}`) and generates related name alternatives when a
 * requested name is already claimed by another creator.
 */
object UsernameSuggestionHelper {

    const val MIN_NAME_LENGTH = 3
    const val MAX_NAME_LENGTH = 30
    private val VALID_CLAIM_REGEX = Regex("^[a-z0-9_]+$")

    /**
     * Converts an arbitrary display name (e.g. "Umar Khan!") into a Firestore-safe
     * normalized claim document ID matching `^[a-z0-9_]+$` (max 30 chars).
     */
    fun normalizeProfileHandle(raw: String): String {
        val collapsed = raw.trim()
            .lowercase()
            .replace(Regex("[\\s.\\-]+"), "_")
            .replace(Regex("[^a-z0-9_]"), "")
            .replace(Regex("_+"), "_")
            .trim('_')
        return collapsed.take(MAX_NAME_LENGTH)
    }

    /**
     * Validates both human-readable display name length (3..30) and normalized handle validity.
     */
    fun isValidDisplayName(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length !in MIN_NAME_LENGTH..MAX_NAME_LENGTH) return false
        val normalized = normalizeProfileHandle(trimmed)
        return normalized.length in MIN_NAME_LENGTH..MAX_NAME_LENGTH &&
            VALID_CLAIM_REGEX.matches(normalized)
    }

    /**
     * Generates up to 12 unique, valid normalized candidate handles related to [rawName]
     * that can be checked directly against `/username_claims/{candidate}` without list queries.
     */
    fun generateRelatedCandidates(rawName: String): List<String> {
        val normalized = normalizeProfileHandle(rawName)
        val base = normalized.ifBlank { "creator" }
        val shortBase = base.take(22).trimEnd('_').ifBlank { "creator" }

        val rawCandidates = listOf(
            "${shortBase}_studio",
            "${shortBase}_ink",
            "${shortBase}_notes",
            "${shortBase}_01",
            "${shortBase}_2026",
            "the_${shortBase}",
            "${shortBase}_art",
            "${shortBase}_pro",
            "real_${shortBase}",
            "${shortBase}_dev",
            "${shortBase}_creates",
            "${shortBase}_99"
        )

        val unique = LinkedHashSet<String>()
        for (candidate in rawCandidates) {
            val clean = normalizeProfileHandle(candidate)
            if (clean != normalized &&
                clean.length in MIN_NAME_LENGTH..MAX_NAME_LENGTH &&
                VALID_CLAIM_REGEX.matches(clean)
            ) {
                unique.add(clean)
            }
        }
        return unique.toList()
    }
}
