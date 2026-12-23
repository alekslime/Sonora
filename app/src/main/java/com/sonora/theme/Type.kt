package com.sonora.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Sonora Nova typography — twin of the Figma Sonora text styles.
 * Everything is the platform sans, large titles bold and tight like
 * the glass music layouts. Ramp: Display 34/40 Bold -0.8, Headline 26/31
 * Bold, Title 17 ExtraBold-ish, Body 15 Medium, caps labels + mono.
 */
@Immutable
data class SonoraTypography(
    val display: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
    ),
    val headline: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.5).sp,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    val body: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    val caption: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp,
    ),
    /** Small caps labels: apply .uppercase() at the call site. */
    val labelCaps: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.8.sp,
    ),
    /** Song title on the player, over the cover. */
    val playerTitle: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    /** Artist line under [playerTitle]. */
    val playerArtist: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 22.sp,
    ),
    /** Labels under the floating tab icons. */
    val tabLabel: TextStyle = TextStyle(
        fontFamily = SonoraFonts.ui,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 13.sp,
    ),
    val mono: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val LocalSonoraTypography = staticCompositionLocalOf { SonoraTypography() }
