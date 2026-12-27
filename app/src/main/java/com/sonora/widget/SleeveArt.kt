package com.sonora.widget

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.RoundRect
import com.sonora.components.drawRecord

/**
 * The widget's picture: the cover with the record slid halfway out to the
 * right, as on album pages. Drawn once per song into a bitmap, since a
 * home-screen widget cannot draw shapes of its own.
 */
object SleeveArt {
    /** Cover side; the record's centre slides out to [SLIDE] of it past the middle. */
    const val COVER_PX = 300
    const val SLIDE = 0.5f
    const val RADIUS = 0.42f

    val widthPx: Int get() = (COVER_PX * (0.5f + SLIDE + RADIUS)).toInt() + 2

    fun draw(cover: ImageBitmap?, playing: Boolean): Bitmap {
        val w = widthPx
        val h = COVER_PX
        val out = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(out), Size(w.toFloat(), h.toFloat())) {
            val radius = h * RADIUS
            // Out to the label while playing, tucked in when paused.
            val slide = if (playing) SLIDE else SLIDE * 0.6f
            val centre = Offset(h * (0.5f + slide), h / 2f)
            drawRecord(centre, radius)
            // A faint rim, so the black record reads on the dark card.
            drawCircle(Color(0xFF3A3531), radius, centre, style = Stroke(h * 0.008f))
            val corner = h * 0.05f
            val sleeve = Path().apply { addRoundRect(RoundRect(0f, 0f, h.toFloat(), h.toFloat(), CornerRadius(corner))) }
            clipPath(sleeve) {
                if (cover != null) {
                    drawImage(cover, srcSize = IntSize(cover.width, cover.height), dstOffset = IntOffset.Zero, dstSize = IntSize(h, h))
                } else {
                    drawRect(com.sonora.components.RecordColors.Bone, size = Size(h.toFloat(), h.toFloat()))
                }
            }
        }
        return out.asAndroidBitmap()
    }
}
