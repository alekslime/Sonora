package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueEditTest {

    private class RecordingEngine : EngineHandle {
        val edits = mutableListOf<Pair<List<String?>, Int>>()
        override fun enginePlay(index: Int, uri: String) {}
        override fun engineResume() {}
        override fun enginePause() {}
        override fun engineSeekTo(positionMs: Long) {}
        override fun engineQueueChanged(album: Album, index: Int) {
            edits += album.tracks.map { it.uri } to index
        }
    }

    private fun album(id: String, vararg uris: String) = Album(
        id = id,
        title = id,
        artist = "Artist $id",
        year = 2000,
        label = "Local files",
        tracks = uris.mapIndexed { i, uri -> Track(i + 1, "T$uri", 200_000L, uri) },
        artSeed = 1L,
    )

    private fun titles(state: NowPlayingState) = state.album.tracks.map { it.uri }

    @Test
    fun playNextGoesRightAfterCurrentAndAheadOfEarlierQueued() {
        val state = NowPlayingState(album("a", "1", "2", "3"), 0)
        val other = album("b", "x", "y")
        state.addToQueue(queueTrack(other, 0))
        state.playNext(queueTrack(other, 1))
        assertEquals(listOf("1", "y", "x", "2", "3"), titles(state))
        assertEquals(2, state.upNext)
    }

    @Test
    fun addToQueueGoesAfterEarlierQueued() {
        val state = NowPlayingState(album("a", "1", "2", "3"), 0)
        val other = album("b", "x", "y")
        state.addToQueue(queueTrack(other, 0))
        state.addToQueue(queueTrack(other, 1))
        assertEquals(listOf("1", "x", "y", "2", "3"), titles(state))
    }

    @Test
    fun queuedSongsPlayInOrderEvenWhenShuffling() {
        val state = NowPlayingState(album("a", "1", "2", "3", "4", "5"), 2)
        state.toggleShuffle()
        val other = album("b", "x", "y")
        state.addToQueue(queueTrack(other, 0))
        state.addToQueue(queueTrack(other, 1))
        state.next()
        assertEquals("x", state.track.uri)
        state.next()
        assertEquals("y", state.track.uri)
        assertEquals(0, state.upNext)
    }

    @Test
    fun insertedTracksKeepTheirOriginKeyAndArtist() {
        val state = NowPlayingState(album("a", "1", "2"), 0)
        val other = album("b", "x")
        state.playNext(queueTrack(other, 0))
        val inserted = state.album.tracks[1]
        assertEquals("x", inserted.originKey)
        assertEquals("Artist b", inserted.artist)
        // The queue keeps its id so the player screen keeps its session.
        assertEquals("a", state.album.id)
        assertEquals("Artist a", state.album.tracks[0].artist)
    }

    @Test
    fun moveKeepsThePlayingTrackPlaying() {
        val state = NowPlayingState(album("a", "1", "2", "3", "4"), 1)
        state.moveTrack(0, 3)
        assertEquals(listOf("2", "3", "4", "1"), titles(state))
        assertEquals("2", state.track.uri)
        assertEquals(0, state.trackIndex)
        state.moveTrack(0, 2)
        assertEquals("2", state.track.uri)
        assertEquals(2, state.trackIndex)
    }

    @Test
    fun removeSkipsTheCurrentTrackAndShiftsIndex() {
        val state = NowPlayingState(album("a", "1", "2", "3"), 2)
        state.removeTrack(2)
        assertEquals(3, state.album.tracks.size)
        state.removeTrack(0)
        assertEquals(listOf("2", "3"), titles(state))
        assertEquals(1, state.trackIndex)
        assertEquals("3", state.track.uri)
    }

    @Test
    fun removingAQueuedSongShrinksTheBlock() {
        val state = NowPlayingState(album("a", "1", "2"), 0)
        val other = album("b", "x", "y")
        state.addToQueue(queueTrack(other, 0))
        state.addToQueue(queueTrack(other, 1))
        state.removeTrack(1)
        assertEquals(1, state.upNext)
        assertEquals(listOf("1", "y", "2"), titles(state))
    }

    @Test
    fun draggingIntoAndOutOfTheQueuedBlock() {
        val state = NowPlayingState(album("a", "1", "2", "3", "4"), 0)
        state.addToQueue(queueTrack(album("b", "x"), 0))
        // 1, x, 2, 3, 4 — drag 4 next to x: it joins the block.
        state.moveTrack(4, 2)
        assertEquals(listOf("1", "x", "4", "2", "3"), titles(state))
        assertEquals(2, state.upNext)
        // Drag x to the end: it leaves the block.
        state.moveTrack(1, 4)
        assertEquals(listOf("1", "4", "2", "3", "x"), titles(state))
        assertEquals(1, state.upNext)
    }

    @Test
    fun entryIdsStayUniqueAndFollowTheirSongs() {
        val state = NowPlayingState(album("a", "1", "2"), 0)
        state.addToQueue(queueTrack(album("a", "1", "2"), 0)) // same song twice
        val ids = state.entryIds
        assertEquals(ids.size, ids.toSet().size)
        val idOfLast = ids.last()
        state.moveTrack(2, 1)
        assertEquals(idOfLast, state.entryIds[1])
    }

    @Test
    fun everyEditReachesTheEngineWithThePlayingIndex() {
        val engine = RecordingEngine()
        val state = NowPlayingState(album("a", "1", "2", "3"), 1).apply { this.engine = engine }
        state.playNext(queueTrack(album("b", "x"), 0))
        state.moveTrack(0, 3)
        state.removeTrack(2)
        assertEquals(3, engine.edits.size)
        engine.edits.forEach { (uris, index) -> assertEquals("2", uris[index]) }
    }

    @Test
    fun jumpingDissolvesTheQueuedBlock() {
        val state = NowPlayingState(album("a", "1", "2", "3"), 0)
        state.addToQueue(queueTrack(album("b", "x"), 0))
        state.playTrack(3)
        assertEquals(0, state.upNext)
        assertTrue(state.isPlaying)
    }
}
