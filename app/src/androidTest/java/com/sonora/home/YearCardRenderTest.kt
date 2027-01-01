package com.sonora.home

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sonora.data.MediaLibrary
import com.sonora.nowplaying.ArtistCount
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.RecapSong
import com.sonora.nowplaying.YearRecap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** Renders the share card with real covers and saves it for a look. */
@RunWith(AndroidJUnit4::class)
class YearCardRenderTest {
    @Test
    fun renders() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val albums = runBlocking { MediaLibrary.scanLibrary(ctx.contentResolver)!! }
        val album = albums.firstOrNull { it.title.contains("Lateralus", true) } ?: albums.first()
        val songs = album.tracks.indices.take(3).map { RecapSong(LikedEntry(album, it), 20 - it) }
        val recap = YearRecap(
            year = 2026, plays = 2417, ms = 128L * 3_600_000L, daysListened = 214,
            topArtists = listOf(ArtistCount(album.artist, 312)), topSongs = songs,
            topAlbum = album to 140, busiestDay = LocalDate.of(2026, 8, 14) to 61, longestStreak = 23, soFar = true,
        )
        val bitmap = YearCard.draw(ctx, recap)
        assertEquals(1080, bitmap.width)
        val dir = File(ctx.getExternalFilesDir(null), "year").apply { mkdirs() }
        File(dir, "card.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
