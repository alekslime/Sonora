package com.sonora.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Pressing 02 typography: titles, caps labels and numbers in Barlow
 * (record-label print), body and captions in the platform sans.
 * Ramp: Display 34/40 Bold, Headline 26/31 Bold, Title 17 SemiBold,
 * Body 15 Medium, caps labels, figures for times.
 */
@Immutable
data class SonoraTypography(
    val display: TextStyle = TextStyle(
        fontFamily = SonoraFonts.display,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.2).sp,
    ),
    val headline: TextStyle = TextStyle(
        fontFamily = SonoraFonts.display,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = SonoraFonts.display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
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
        fontFamily = SonoraFonts.display,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 2.2.sp,
    ),
    /** Song title on the player, over the cover. */
    val playerTitle: TextStyle = TextStyle(
        fontFamily = SonoraFonts.display,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.sp,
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
    /** Times and track numbers: tabular Barlow, so columns line up. */
    val figures: TextStyle = TextStyle(
        fontFamily = SonoraFonts.display,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
    val mono: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val LocalSonoraTypography = staticCompositionLocalOf { SonoraTypography() }
