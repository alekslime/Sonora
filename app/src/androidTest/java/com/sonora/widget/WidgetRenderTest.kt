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
        val idle = WidgetUpdater.views(ctx, null, null, null, false)
        assertTrue(idle.layoutId != 0)
    }
}
