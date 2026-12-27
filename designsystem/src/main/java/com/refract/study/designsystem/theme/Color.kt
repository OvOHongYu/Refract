package com.refract.study.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Kept enum names preserve stored preferences; every pack belongs to the same Analysis OS visual system.
 */
enum class ThemePack(val label: String, val english: String) {
    MIST("分析白", "ANALYSIS OS"),
    PAPER("档案纸", "ARCHIVE PAPER"),
    OBSIDIAN("黑场监测", "DARK MONITOR"),
}

@Immutable
data class RefractColors(
    val pack: ThemePack,
    val isDark: Boolean,
    val bgBase: Color,
    val bgDepth: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassStroke: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val inkGhost: Color,
    val acid: Color,
    val acidSoft: Color,
    val olive: Color,
    val clay: Color,
    val slate: Color,
    val danger: Color,
    val warning: Color,
    val success: Color,
    val onAcid: Color = Color(0xFF0B0C0A),
    val pureWhite: Color = Color(0xFFFFFFFF),
    val amber: Color = Color(0xFFE47E19),
    val paper: Color = Color(0xFFF5F4F0),
)

const val HEX_ACID = 0xFFC0E332
const val HEX_ACID_BRIGHT = 0xFFD2EE54
const val HEX_INK = 0xFF0B0C0A
const val HEX_AMBER = 0xFFE47E19

val LocalRefractColors = staticCompositionLocalOf { mistColors() }
val LocalThemePack = staticCompositionLocalOf { ThemePack.MIST }

fun colorsFor(pack: ThemePack): RefractColors = when (pack) {
    ThemePack.MIST -> mistColors()
    ThemePack.PAPER -> paperColors()
    ThemePack.OBSIDIAN -> obsidianColors()
}

fun mistColors() = RefractColors(
    pack = ThemePack.MIST,
    isDark = false,
    bgBase = Color(0xFFE5E3DF),
    bgDepth = Color(0xFFD5D2CC),
    glassFill = Color(0xE8F2F0EC),
    glassFillStrong = Color(0xF5F5F3EF),
    glassStroke = Color(0x380B0C0A),
    inkPrimary = Color(0xFF0B0C0A),
    inkSecondary = Color(0xFF595B55),
    inkTertiary = Color(0xFF646660),
    inkGhost = Color(0x140B0C0A),
    acid = Color(0xFFC0E332),
    acidSoft = Color(0xFFE3F1B5),
    olive = Color(0xFF9A4B08),
    clay = Color(0xFFB35D36),
    slate = Color(0xFF646E6C),
    danger = Color(0xFFA8321B),
    warning = Color(0xFF9A4B08),
    success = Color(0xFF486B0C),
    onAcid = Color(0xFF0B0C0A),
    paper = Color(0xFFF5F4F0),
    amber = Color(0xFFE47E19),
)

fun paperColors() = RefractColors(
    pack = ThemePack.PAPER,
    isDark = false,
    bgBase = Color(0xFFECEAE5),
    bgDepth = Color(0xFFD8D3C9),
    glassFill = Color(0xECF7F5F0),
    glassFillStrong = Color(0xF7F9F7F2),
    glassStroke = Color(0x420B0C0A),
    inkPrimary = Color(0xFF0B0C0A),
    inkSecondary = Color(0xFF5E5C55),
    inkTertiary = Color(0xFF625F58),
    inkGhost = Color(0x140B0C0A),
    acid = Color(0xFFC4E03A),
    acidSoft = Color(0xFFE8F0C4),
    olive = Color(0xFF9A4B08),
    clay = Color(0xFFAA5B34),
    slate = Color(0xFF66706D),
    danger = Color(0xFFA8321B),
    warning = Color(0xFF944708),
    success = Color(0xFF45670B),
    onAcid = Color(0xFF0B0C0A),
    paper = Color(0xFFF9F7F2),
    amber = Color(0xFFD9771B),
)

fun obsidianColors() = RefractColors(
    pack = ThemePack.OBSIDIAN,
    isDark = true,
    bgBase = Color(0xFF111210),
    bgDepth = Color(0xFF1B1C19),
    glassFill = Color(0xEB1D1E1B),
    glassFillStrong = Color(0xF5272824),
    glassStroke = Color(0x40ECEAE4),
    inkPrimary = Color(0xFFECEAE4),
    inkSecondary = Color(0xFFB3B4AC),
    inkTertiary = Color(0xFF7C7E76),
    inkGhost = Color(0x18ECEAE4),
    acid = Color(0xFFC7E83B),
    acidSoft = Color(0xFF364017),
    olive = Color(0xFFF08B2D),
    clay = Color(0xFFD3845F),
    slate = Color(0xFF9DA5A2),
    danger = Color(0xFFFF7359),
    warning = Color(0xFFECA53E),
    success = Color(0xFFC7E83B),
    onAcid = Color(0xFF0B0C0A),
    paper = Color(0xFFECEAE4),
    amber = Color(0xFFF08B2D),
)
