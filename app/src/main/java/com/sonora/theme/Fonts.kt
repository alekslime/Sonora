package com.sonora.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.sonora.R

/**
 * Two faces: Barlow (an open DIN-style grotesque, OFL, see
 * assets/licenses) for titles, labels and numbers, like the print on a
 * record label; the platform sans for body text and long lists.
 */
object SonoraFonts {
    val ui: FontFamily = FontFamily.SansSerif
    val display: FontFamily = FontFamily(
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
        Font(R.font.barlow_bold, FontWeight.Bold),
    )
}
