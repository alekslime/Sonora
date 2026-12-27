package com.sonora.nowplaying

import com.sonora.nowplaying.SleepTimer.AlbumStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepAlbumTest {
    private fun stop(album: String = "A", wasLast: Boolean = false, changed: Boolean = false, last: Boolean = false, left: Long? = 60_000L) =
        SleepTimer.albumStop("A", album, wasLast, changed, last, left)

    @Test fun keepsPlayingThroughTheAlbum() {
        assertNull(stop())
        assertNull(stop(changed = true))
        assertNull(stop(last = true, left = 5_000L))
    }

    @Test fun stopsAsTheLastSongEnds() {
        assertEquals(AlbumStop.NOW, stop(last = true, left = 200L))
    }

    @Test fun rewindsWhenPlayingMovedOn() {
        assertEquals(AlbumStop.REWIND, stop(album = "B", changed = true))
        // Repeat wrapped from the last song back to the first.
        assertEquals(AlbumStop.REWIND, stop(wasLast = true, changed = true))
    }

    @Test fun unknownLengthNeverStopsEarly() {
        assertNull(stop(last = true, left = null))
    }

    @Test fun startingAnotherModeClearsAlbumMode() {
        SleepTimer.startEndOfAlbum()
        SleepTimer.startEndOfSong()
        assertEquals(false, SleepTimer.endOfAlbum)
        SleepTimer.cancel()
        assertEquals(false, SleepTimer.isActive)
    }
}
