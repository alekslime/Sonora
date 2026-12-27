package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShuffleStateTest {
    private fun queue(): Album {
        val tracks = buildList {
            listOf("TOOL" to "lat", "Gojira" to "mars", "Mastodon" to "lev").forEach { (artist, album) ->
                repeat(4) { add(Track(size + 1, "$artist $it", 200_000L, artist = artist, albumId = album, originKey = "$album#$it")) }
            }
        }
        return Album("queue/all", "All Songs", "12 songs", 0, "", tracks, artSeed = 1L)
    }

    private fun shuffled(byAlbum: Boolean = false) = NowPlayingState(queue(), 0).apply { setShuffleMode(true, byAlbum) }

    @Test fun everySongPlaysOnceBeforeAnyRepeats() {
        val state = shuffled()
        val heard = mutableListOf(state.trackIndex)
        repeat(11) { state.next(); heard += state.trackIndex }
        assertEquals(12, heard.toSet().size)
    }

    @Test fun previousGoesBackToTheSongHeardBefore() {
        val state = shuffled()
        state.next()
        val first = state.trackIndex
        state.next()
        val second = state.trackIndex
        assertTrue(state.prevChangesTrack())
        state.prev()
        assertEquals(first, state.trackIndex)
        // And forward again brings back the same song.
        state.next()
        assertEquals(second, state.trackIndex)
    }

    @Test fun previewMatchesWhatNextPlays() {
        val state = shuffled()
        repeat(8) {
            val preview = state.previewNext()
            state.next()
            assertEquals(preview, state.trackIndex)
        }
    }

    @Test fun crossfadeLandingConsumesThePlannedSong() {
        val state = shuffled()
        val planned = state.previewNext()!!
        state.engine = NoopEngine
        state.syncTrack(planned)
        assertNotEquals(planned, state.previewNext())
    }

    @Test fun albumShufflePlaysAlbumsWhole() {
        val state = shuffled(byAlbum = true)
        val albums = mutableListOf<String>()
        repeat(11) { state.next(); albums += state.track.albumId!! }
        // The other two albums come whole and in order, before "lat" again.
        assertEquals(2, albums.take(8).zipWithNext().count { (a, b) -> a != b } + 1)
        assertTrue(albums.take(8).none { it == "lat" })
    }

    @Test fun removedSongsAreSkipped() {
        val state = shuffled()
        val planned = state.previewNext()!!
        state.removeTrack(planned)
        val heard = mutableListOf(state.trackIndex)
        repeat(10) { state.next(); heard += state.trackIndex }
        assertEquals(11, heard.toSet().size)
    }

    private object NoopEngine : EngineHandle {
        override fun enginePlay(index: Int, uri: String) = Unit
        override fun engineResume() = Unit
        override fun enginePause() = Unit
        override fun engineSeekTo(positionMs: Long) = Unit
    }
}
