package com.sonora

import com.sonora.data.Album
import com.sonora.data.LibraryHolder
import com.sonora.data.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LibraryControllerTest {
    private var failures = 0
    private var permitted = true
    private var answer: suspend () -> List<Album>? = { emptyList() }
    private val library = LibraryController(
        scope = CoroutineScope(Dispatchers.Unconfined),
        permitted = { permitted },
        onRescanFailed = { failures++ },
        scan = { answer() },
    )

    private fun albums(title: String) =
        listOf(Album("a", title, "TOOL", 2001, "", listOf(Track(1, "Schism", 1000L, uri = "content://1")), 1L))

    @Before fun clean() = LibraryHolder.publish(emptyList())

    @Test fun noMusicAndAFailedScanAreDifferent() = runBlocking {
        library.load()
        assertEquals(LibraryState.Empty, library.state)
        answer = { null }
        library.load()
        assertEquals(LibraryState.Failed, library.state)
    }

    @Test fun aFailedRescanKeepsTheLibraryAndSaysSo() = runBlocking {
        answer = { albums("Lateralus") }
        library.load()
        answer = { null }
        library.rescan()
        assertEquals(LibraryState.Ready(albums("Lateralus")), library.state)
        assertEquals(albums("Lateralus"), LibraryHolder.albums)
        assertEquals(1, failures)
        assertFalse(library.refreshing)
        library.load()
        assertEquals(LibraryState.Ready(albums("Lateralus")), library.state)
    }

    @Test fun aQuietRescanFailsQuietly() = runBlocking {
        answer = { null }
        library.rescan(quiet = true)
        assertEquals(0, failures)
    }

    @Test fun anEditDuringAScanIsScannedAfterwards() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var title = "Before"
        var scans = 0
        answer = {
            scans++
            val read = albums(title)
            gate.await()
            read
        }
        library.rescan(quiet = true)
        title = "After"
        library.rescan()
        assertTrue(library.refreshing)
        gate.complete(Unit)
        assertEquals(2, scans)
        assertEquals(LibraryState.Ready(albums("After")), library.state)
        assertFalse(library.refreshing)
    }

    @Test fun anUnchangedLibraryKeepsItsList() = runBlocking {
        answer = { albums("Lateralus") }
        library.load()
        val first = (library.state as LibraryState.Ready).albums
        library.rescan(quiet = true)
        assertSame(first, (library.state as LibraryState.Ready).albums)
    }

    @Test fun newMusicShowsUpButNeverEndsTheDemo() = runBlocking {
        library.load()
        answer = { albums("Lateralus") }
        library.mediaChanged()
        assertEquals(LibraryState.Ready(albums("Lateralus")), library.state)
        library.showDemo()
        library.mediaChanged()
        assertTrue(library.state is LibraryState.Demo)
    }

    @Test fun withoutPermissionNothingIsScanned() = runBlocking {
        permitted = false
        answer = { error("scanned") }
        library.rescan()
        library.load()
        assertEquals(LibraryState.NeedsPermission, library.state)
    }
}
