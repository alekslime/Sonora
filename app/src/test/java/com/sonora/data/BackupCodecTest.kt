package com.sonora.data

import com.sonora.nowplaying.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCodecTest {

    private val schism = TrackPrint("Schism", "TOOL", "Lateralus", 403_000)
    private val stinkfist = TrackPrint("Stinkfist", "TOOL", "Ænima", 311_000)

    private fun sample() = BackupData(
        createdAt = "2026-12-24T19:45:00",
        app = "0.5.0",
        prints = mapOf("content://media/external/audio/media/11" to schism),
        liked = setOf("content://media/external/audio/media/11", "demo#2"),
        history = listOf("demo#2", "content://media/external/audio/media/11"),
        playlists = listOf(Playlist("p1", "Drive", listOf("content://media/external/audio/media/11"), "Night roads")),
        stats = "12,3600000\na\u001FTOOL\u001F12",
        settings = mapOf("theme_mode" to "DARK", "gapless" to true, "xfade_secs" to 6, "preamp_db" to -1.5f, "gest_hold_ms" to 600L),
    )

    @Test fun roundTripKeepsEverything() {
        assertEquals(sample(), BackupCodec.decode(BackupCodec.encode(sample())))
    }

    @Test fun rejectsOtherFiles() {
        assertNull(BackupCodec.decode("not json"))
        assertNull(BackupCodec.decode("""{"format":"something-else","version":1}"""))
        assertNull(BackupCodec.decode("""{"format":"sonora-backup","version":99}"""))
    }

    @Test fun missingSectionsDecodeEmpty() {
        val data = BackupCodec.decode("""{"format":"sonora-backup","version":1}""")!!
        assertEquals(emptySet<String>(), data.liked)
        assertEquals(emptyList<Playlist>(), data.playlists)
        assertNull(data.stats)
    }

    @Test fun keyThatStillNamesTheSameSongStays() {
        val map = BackupCodec.remap(mapOf("k11" to schism), mapOf("k11" to schism))
        assertEquals("k11", map["k11"])
    }

    @Test fun newPhoneFindsSongByTags() {
        // On the new phone id 11 is a different song and Schism is id 52.
        val library = mapOf("k11" to stinkfist, "k52" to schism.copy(title = " schism ", artist = "Tool"))
        assertEquals("k52", BackupCodec.remap(mapOf("k11" to schism), library)["k11"])
    }

    @Test fun fallsBackToTitleAndArtistWithClosestLength() {
        val library = mapOf(
            "live" to TrackPrint("Schism", "TOOL", "Live 2002", 520_000),
            "single" to TrackPrint("Schism", "TOOL", "Schism (Single)", 405_000),
        )
        assertEquals("single", BackupCodec.remap(mapOf("old" to schism), library)["old"])
    }

    @Test fun unknownSongKeepsItsKey() {
        assertEquals("old", BackupCodec.remap(mapOf("old" to schism), mapOf("k1" to stinkfist))["old"])
    }

    @Test
    fun readsBackupsFromBeforeTheRename() {
        assertEquals(1, BackupCodec.decode("""{"format":"sonora-backup","version":1}""")?.let { 1 })
        assertEquals(1, BackupCodec.decode("""{"format":"spindle-backup","version":1}""")?.let { 1 })
    }
}
