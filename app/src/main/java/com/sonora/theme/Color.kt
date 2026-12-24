package com.sonora.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Pressing 02: the palette of the record icon. Warm ink canvas, bone
 * text and glass, and one orange taken from the record label for what
 * is playing and selected ([accent], also [coral] for play actions).
 */
@Immutable
data class SonoraColors(
    val isLight: Boolean = false,
    /** Canvas — Figma color/canvas, ink/950. */
    val obsidian: Color = Color(0xFF121110),
    /** Gradient end / deepest. */
    val abyss: Color = Color(0xFF0B0A09),
    /** Card surface — color/card, ink/800. */
    val charcoal: Color = Color(0xFF1C1A18),
    /** Raised surface — color/raised, ink/700. */
    val graphite: Color = Color(0xFF262321),
    /** Primary text — paper/0. */
    val ivory: Color = Color(0xFFF2ECE2),
    /** Secondary text — paper/40. */
    val ivoryDim: Color = Color(0xFFADA598),
    /** Faint text, captions — paper/25. */
    val ivoryFaint: Color = Color(0xFF8C8479),
    /** Hairlines and dividers — ink/600. */
    val hairline: Color = Color(0xFF302C28),
    /** Selection / brand — Iris, color/accent. */
    val accent: Color = Color(0xFFE4572E),
    /** Pressed Iris — color/accent-strong, iris/600. */
    val accentDeep: Color = Color(0xFFC2441F),
    /** Soft Iris glow. */
    val accentGlow: Color = Color(0x66E4572E),
    /** Scrim over artwork for legibility. */
    val scrim: Color = Color(0x99000000),
    /** Play / energy action — Coral, color/energy. */
    val coral: Color = Color(0xFFE4572E),
    val coralLight: Color = Color(0xFFEE7A55),
    val mint: Color = Color(0xFF2FE6A7),
    val sun: Color = Color(0xFFFFC24B),
    val sky: Color = Color(0xFF4CC9F0),
) {
    /** Semantic alias: Coral energy colour. */
    val energy: Color get() = coral

    companion object {
        /** Bone paper and ink: the icon's tile, in daylight. */
        fun light() = SonoraColors(
            isLight = true,
            obsidian = Color(0xFFF1EBE1),
            abyss = Color(0xFFE4DCCF),
            charcoal = Color(0xFFFBF8F3),
            graphite = Color(0xFFE8E1D5),
            ivory = Color(0xFF141414),
            ivoryDim = Color(0xFF5C564E),
            ivoryFaint = Color(0xFF756E64),
            hairline = Color(0xFFD9D1C3),
            // Label orange darkened so it holds 4.5:1 on bone.
            accent = Color(0xFFB83E1B),
            accentDeep = Color(0xFF9A3315),
            accentGlow = Color(0x66B83E1B),
            coral = Color(0xFFD24E27),
            coralLight = Color(0xFFE4572E),
        )
    }
}

val LocalSonoraColors = staticCompositionLocalOf { SonoraColors() }

/** Primary on-glass content: white in dark, ink in light. */
val SonoraColors.content: Color
    get() = if (isLight) Color(0xFF141414) else Color(0xFFF2ECE2)

/** Glyphs sitting on the primary disc: inverse of [content]. */
val SonoraColors.contentInverse: Color
    get() = if (isLight) Color(0xFFFBF8F3) else Color(0xFF141414)

/** Frosted fill for floating controls: dark glass vs milk glass. */
val SonoraColors.frost: Color
    get() = if (isLight) Color(0xFFFFFDF8).copy(alpha = 0.58f) else Color(0xFFEDE6DA).copy(alpha = 0.13f)

/** Card wash over the canvas gradient. */
val SonoraColors.wash: Color
    get() = if (isLight) Color(0xFF141414).copy(alpha = 0.05f) else Color(0xFFEDE6DA).copy(alpha = 0.07f)

/** Field fill for inputs. */
val SonoraColors.field: Color
    get() = if (isLight) Color(0xFF141414).copy(alpha = 0.07f) else Color(0xFFEDE6DA).copy(alpha = 0.08f)
