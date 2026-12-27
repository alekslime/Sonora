package com.sonora.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextUtils
import android.text.TextPaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.sonora.R
import com.sonora.components.drawRecord
import com.sonora.data.ArtSize
import com.sonora.data.ArtworkCache
import com.sonora.nowplaying.YearRecap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.sonora.i18n.tr
import com.sonora.i18n.trCount

/**
 * The year as one picture to share (1080 x 1350, the 4:5 most apps like):
 * the hours in big type, the top artist and songs, the album of the year
 * with the record sliding out of it.
 */
object YearCard {
    private const val W = 1080
    private const val H = 1350
    private const val PAD = 84f
    private const val NIGHT = 0xFF141414.toInt()
    private const val INK = 0xFFF2ECE2.toInt()
    private const val DIM = 0xFFADA598.toInt()
    private const val ORANGE = 0xFFE4572E.toInt()

    fun draw(context: Context, recap: YearRecap): Bitmap {
        val bold = ResourcesCompat.getFont(context, R.font.barlow_bold) ?: Typeface.DEFAULT_BOLD
        val semi = ResourcesCompat.getFont(context, R.font.barlow_semibold) ?: Typeface.DEFAULT_BOLD
        val medium = ResourcesCompat.getFont(context, R.font.barlow_medium) ?: Typeface.DEFAULT
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(NIGHT)
        fun paint(face: Typeface, size: Float, color: Int, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face; textSize = size; this.color = color; letterSpacing = spacing
        }
        fun text(s: String, x: Float, y: Float, p: TextPaint, maxWidth: Float = W - 2 * PAD) =
            c.drawText(TextUtils.ellipsize(s, p, maxWidth, TextUtils.TruncateAt.END).toString(), x, y, p)

        // Album of the year, top right, with its record sliding out to the left.
        recap.topAlbum?.let { (album, _) ->
            val side = 330f
            val left = W - PAD - side
            val top = PAD
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(c), Size(W.toFloat(), H.toFloat())) {
                drawRecord(Offset(left + side * 0.05f, top + side / 2f), side * 0.44f)
            }
            val cover = runCatching { ArtworkCache.getOrLoad(context, album, ArtSize.CARD).asAndroidBitmap() }.getOrNull()
            if (cover != null) {
                val clip = android.graphics.Path().apply { addRoundRect(RectF(left, top, left + side, top + side), 22f, 22f, android.graphics.Path.Direction.CW) }
                c.save(); c.clipPath(clip)
                c.drawBitmap(cover, null, RectF(left, top, left + side, top + side), Paint(Paint.FILTER_BITMAP_FLAG))
                c.restore()
            }
        }

        var y = PAD + 40f
        text((if (recap.soFar) tr(R.string.year_so_far, recap.year) else tr(R.string.year_title, recap.year)).uppercase(), PAD, y, paint(semi, 34f, ORANGE, 0.12f), 520f)
        val hours = recap.ms / 3_600_000L
        y += 250f
        text(if (hours >= 1) "$hours" else "${recap.ms / 60_000L}", PAD, y, paint(bold, 260f, INK), 560f)
        y += 72f
        text(if (hours >= 1) trCount(R.plurals.hours_of_music, hours.toInt()) else trCount(R.plurals.minutes_of_music, (recap.ms / 60_000L).toInt()), PAD, y, paint(bold, 58f, INK))
        y += 54f
        text(tr(R.string.plays_on_days, trCount(R.plurals.plays, recap.plays), trCount(R.plurals.days, recap.daysListened)), PAD, y, paint(medium, 36f, DIM))

        recap.topArtists.firstOrNull()?.let { a ->
            y += 120f
            text(tr(R.string.most_played_artist).uppercase(), PAD, y, paint(semi, 28f, ORANGE, 0.12f))
            y += 92f
            text(a.name, PAD, y, paint(bold, 88f, INK))
            y += 48f
            text(trCount(R.plurals.plays, a.plays), PAD, y, paint(medium, 34f, DIM))
        }
        if (recap.topSongs.isNotEmpty()) {
            y += 100f
            text(tr(R.string.top_songs).uppercase(), PAD, y, paint(semi, 28f, ORANGE, 0.12f))
            recap.topSongs.take(3).forEachIndexed { i, s ->
                y += 72f
                val t = s.entry.album.tracks[s.entry.trackIndex]
                text("${i + 1}", PAD, y, paint(bold, 44f, ORANGE))
                text(t.title, PAD + 64f, y, paint(semi, 44f, INK), W - 2 * PAD - 64f)
                y += 40f
                text(t.artist ?: s.entry.album.artist, PAD + 64f, y, paint(medium, 30f, DIM), W - 2 * PAD - 64f)
            }
        }
        // Footer: the wordmark, quietly.
        val foot = paint(semi, 30f, DIM, 0.2f)
        text("SPINDLE", PAD, H - PAD + 10f, foot)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ORANGE; strokeWidth = 4f }
        c.drawLine(PAD + foot.measureText("SPINDLE") + 24f, H - PAD, W - PAD, H - PAD, line)
        return out
    }

    /** Draws the card and opens the share sheet. */
    suspend fun share(context: Context, recap: YearRecap) {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "spindle-${recap.year}.png")
            file.outputStream().use { draw(context, recap).compress(Bitmap.CompressFormat.PNG, 100, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, tr(R.string.share_your_year)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
