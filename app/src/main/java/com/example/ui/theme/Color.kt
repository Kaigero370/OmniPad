package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Editorial Ink & Paper Brand Palette
val PaperCream = Color(0xFFFAF7F2)
val PaperCard = Color(0xFFFFFFFF)
val PaperSand = Color(0xFFEFEAE1)
val PaperOutline = Color(0xFFD8D0C5)

val InkNavy = Color(0xFF1B2230)
val InkSlate = Color(0xFF4B5565)

val CobaltInk = Color(0xFF2454D8)
val CobaltContainer = Color(0xFFDDE6FF)
val OnCobaltContainer = Color(0xFF0A246A)

val CoralVermilion = Color(0xFFD94E34)
val CoralContainer = Color(0xFFFFDAD2)
val OnCoralContainer = Color(0xFF5D1709)

val EmeraldInk = Color(0xFF1C7C54)
val EmeraldContainer = Color(0xFFC9F2DE)
val OnEmeraldContainer = Color(0xFF063A23)

val StudioGold = Color(0xFFD99B26)
val GlassSurfaceLight = Color(0xCCFFFDF9)
val GlassBorderLight = Color(0x99FFFFFF)

// Dark Studio Palette
val DarkCanvas = Color(0xFF11151E)
val DarkCard = Color(0xFF1A2130)
val DarkSurfaceVariant = Color(0xFF252E40)
val DarkOutline = Color(0xFF39445A)
val ChalkText = Color(0xFFF4EFE6)
val ChalkMuted = Color(0xFFB3BCCB)
val SkyInk = Color(0xFF8AAEFF)
val SkyContainer = Color(0xFF19357E)
val WarmCoralDark = Color(0xFFFF8F78)
val WarmCoralContainerDark = Color(0xFF6B2012)
val MintInkDark = Color(0xFF68D6A5)
val MintContainerDark = Color(0xFF0E4B31)
val GlassSurfaceDark = Color(0xCC1E2636)
val GlassBorderDark = Color(0x44FFFFFF)

data class InkSwatch(
    val name: String,
    val colorHex: Long
) {
    val color: Color get() = Color(colorHex)
}

val InkColorSwatches = listOf(
    InkSwatch("Obsidian", 0xFF1B2230L),
    InkSwatch("Charcoal", 0xFF475569L),
    InkSwatch("Crimson", 0xFFD32F2FL),
    InkSwatch("Coral", 0xFFD94E34L),
    InkSwatch("Terracotta", 0xFFB45309L),
    InkSwatch("Cobalt", 0xFF1E56D9L),
    InkSwatch("Indigo", 0xFF4338CAL),
    InkSwatch("Sky", 0xFF0284C7L),
    InkSwatch("Emerald", 0xFF1C7C54L),
    InkSwatch("Sage", 0xFF4D7C0FL),
    InkSwatch("Amber", 0xFFD97706L),
    InkSwatch("Gold", 0xFFCA8A04L),
    InkSwatch("Plum", 0xFF7B2CBFL),
    InkSwatch("Magenta", 0xFFA21CAFL),
    InkSwatch("Teal", 0xFF00796BL),
    InkSwatch("Rose", 0xFFC2185BL)
)

val HighlightColorSwatches = listOf(
    InkSwatch("Sunbeam", 0xB3FFF176L),
    InkSwatch("Mint", 0xB3A7F3D0L),
    InkSwatch("Sky Mist", 0xB3BAE6FDL),
    InkSwatch("Blush", 0xB3FECDD3L),
    InkSwatch("Lavender", 0xB3DDD6FEL),
    InkSwatch("Peach", 0xB3FED7AAL),
    InkSwatch("Seafoam", 0xB399F6E4L),
    InkSwatch("Warm Sand", 0xB3E7E5E4L)
)

val DiagramPaperColors = listOf(
    InkSwatch("Ivory", 0xFFFAF7F2L),
    InkSwatch("Pure White", 0xFFFFFFFFL),
    InkSwatch("Mint Tint", 0xFFF1F8F5L),
    InkSwatch("Slate Night", 0xFF1B2230L)
)
