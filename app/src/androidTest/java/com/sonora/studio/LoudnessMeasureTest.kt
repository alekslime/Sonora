package com.sonora.studio

import android.content.ContentUris
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A real song on the phone decodes and gets a believable loudness. */
@RunWith(AndroidJUnit4::class)
class LoudnessMeasureTest {
    @Test
    fun measuresARealSong() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val uris = ctx.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.MIME_TYPE),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} BETWEEN 60000 AND 600000",
            null,
            null,
        )?.use { c ->
            buildList { while (c.moveToNext() && size < 3) { android.util.Log.i("LOUDNESS", "song ${c.getLong(1) / 1000}s ${c.getString(2)}"); add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0)).toString()) } }
        }.orEmpty()
        assumeTrue("no music readable on this phone", uris.isNotEmpty())
        for (uri in uris) {
            val start = System.nanoTime()
            val m = LoudnessScan.measure(ctx, uri)
            val ms = (System.nanoTime() - start) / 1_000_000
            android.util.Log.i("LOUDNESS", "lufs=${m?.lufs} peak=${m?.peak} in ${ms}ms")
            assertNotNull(m)
            assertTrue("lufs ${m!!.lufs}", m.lufs in -40.0..0.0)
            assertTrue("peak ${m.peak}", m.peak in 0.01f..1.5f)
        }
    }
}
