package com.sonora.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sonora.data.ArtSize
import com.sonora.data.ArtworkCache
import com.sonora.data.LibraryHolder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Renders the widget offscreen at a 4x2 size and saves it for a look. */
@RunWith(AndroidJUnit4::class)
class WidgetRenderTest {
    @Test
    fun rendersWithARealAlbum() {
        val instr = InstrumentationRegistry.getInstrumentation()
        val ctx = instr.targetContext
        val albums = runBlocking { LibraryHolder.get(ctx) }
        val album = albums.firstOrNull { it.title.contains("Lateralus", true) } ?: albums.first { it.artUri != null }
        val cover = ArtworkCache.getOrLoad(ctx, album, ArtSize.CARD)
        val density = ctx.resources.displayMetrics.density
        val w = (340 * density).toInt()
        val h = (150 * density).toInt()
        val dir = File(ctx.getExternalFilesDir(null), "widget").apply { mkdirs() }
        for ((name, playing) in listOf("playing" to true, "paused" to false)) {
            lateinit var bitmap: Bitmap
            instr.runOnMainSync {
                val views = WidgetUpdater.views(ctx, album.tracks[2.coerceAtMost(album.tracks.lastIndex)].title, album.artist, SleeveArt.draw(cover, playing), playing)
                val host = FrameLayout(ctx)
                val view = views.apply(ctx, host)
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
            }
            File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // Biggest font setting: the buttons must still fit inside the widget.
        val bigFont = ctx.createConfigurationContext(
            android.content.res.Configuration(ctx.resources.configuration).apply { fontScale = 2f },
        )
        lateinit var big: Bitmap
        var playBottom = 0
        var nextRight = 0
        instr.runOnMainSync {
            val views = WidgetUpdater.views(ctx, "Forty Six & 2", album.artist, SleeveArt.draw(cover, true), true)
            val view = views.apply(bigFont, FrameLayout(bigFont))
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            fun bottomOf(id: Int): Int {
                var v: View = view.findViewById(id)
                var y = v.bottom
                while (v.parent !== view && v.parent is View) { v = v.parent as View; y += v.top }
                return y
            }
            fun rightOf(id: Int): Int {
                var v: View = view.findViewById(id)
                var x = v.right
                while (v.parent !== view && v.parent is View) { v = v.parent as View; x += v.left }
                return x
            }
            playBottom = bottomOf(com.sonora.R.id.widget_play)
            nextRight = rightOf(com.sonora.R.id.widget_next)
            big = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(big))
        }
        File(dir, "big-font.png").outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("play button cut off at 2x font: bottom $playBottom of $h", playBottom <= h)
        assertTrue("next button cut off at 2x font: right $nextRight of $w", nextRight <= w)

        val idle = WidgetUpdater.views(ctx, null, null, null, false)
        assertTrue(idle.layoutId != 0)
    }
}
