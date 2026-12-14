package com.sonora.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Sonora Nova — twin of the Figma rebrand (file: Sonora — Rebrand).
 * Ink-violet canvas, Iris is the brand/selection voice, Coral is the
 * play/energy action. Token names from M0 are kept so screens re-skin
 * from here; `amber` now holds Iris, new tokens carry the rest of the
 * Figma palette (Sonora / Primitives + Sonora / Color, Dark).
 */
@Immutable
data class SonoraColors(
    val isLight: Boolean = false,
    /** Canvas — Figma color/canvas, ink/950. */
    val obsidian: Color = Color(0xFF07070C),
    /** Gradient end / deepest. */
    val abyss: Color = Color(0xFF050508),
    /** Card surface — color/card, ink/800. */
    val charcoal: Color = Color(0xFF161622),
    /** Raised surface — color/raised, ink/700. */
    val graphite: Color = Color(0xFF1E1E2E),
    /** Primary text — paper/0. */
    val ivory: Color = Color(0xFFF7F6FF),
    /** Secondary text — paper/40. */
    val ivoryDim: Color = Color(0xFFA7A3B8),
    /** Faint text, captions — paper/25. */
    val ivoryFaint: Color = Color(0xFF8A86A3),
    /** Hairlines and dividers — ink/600. */
    val hairline: Color = Color(0xFF2B2B3D),
    /** Selection / brand — Iris, color/accent. (M0 name kept.) */
    val amber: Color = Color(0xFF7C6CFF),
    /** Pressed Iris — color/accent-strong, iris/600. */
    val amberDeep: Color = Color(0xFF5B4BD6),
    /** Soft Iris glow. */
    val amberGlow: Color = Color(0x667C6CFF),
    /** Scrim over artwork for legibility. */
    val scrim: Color = Color(0x99000000),
    /** Play / energy action — Coral, color/energy. */
    val coral: Color = Color(0xFFFF5C39),
    val coralLight: Color = Color(0xFFFF7E64),
    val mint: Color = Color(0xFF2FE6A7),
    val sun: Color = Color(0xFFFFC24B),
    val sky: Color = Color(0xFF4CC9F0),
) {
    /** Semantic alias: Iris selection colour. */
    val accent: Color get() = amber
    /** Semantic alias: Coral energy colour. */
    val energy: Color get() = coral

    companion object {
        /** Cool lavender-paper light scheme: same ink-violet voice, daylight. */
        fun light() = SonoraColors(
            isLight = true,
            obsidian = Color(0xFFF4F3FB),
            abyss = Color(0xFFE6E4F4),
            charcoal = Color(0xFFFFFFFF),
            graphite = Color(0xFFECEAF7),
            ivory = Color(0xFF16152A),
            ivoryDim = Color(0xFF55526E),
            ivoryFaint = Color(0xFF706D8C),
            hairline = Color(0xFFD9D6EA),
            // Iris darkened so it holds 4.5:1 on the light canvas.
            amber = Color(0xFF5B4BD6),
            amberDeep = Color(0xFF4636B8),
            amberGlow = Color(0x665B4BD6),
        )
    }
}

val LocalSonoraColors = staticCompositionLocalOf { SonoraColors() }

/** Primary on-glass content: white in dark, ink in light. */
val SonoraColors.content: Color
    get() = if (isLight) Color(0xFF16152A) else Color.White

/** Glyphs sitting on the primary disc: inverse of [content]. */
val SonoraColors.contentInverse: Color
    get() = if (isLight) Color.White else Color.Black

/** Frosted fill for floating controls: dark glass vs milk glass. */
val SonoraColors.frost: Color
    get() = if (isLight) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)

/** Card wash over the canvas gradient. */
val SonoraColors.wash: Color
    get() = if (isLight) Color(0xFF16152A).copy(alpha = 0.05f) else Color.White.copy(alpha = 0.07f)

/** Field fill for inputs. */
val SonoraColors.field: Color
    get() = if (isLight) Color(0xFF16152A).copy(alpha = 0.07f) else Color.White.copy(alpha = 0.08f)
