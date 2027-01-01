package com.sonora

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import com.sonora.data.LibraryHolder
import com.sonora.data.MockLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** M5 library source: real scan, permission gate, empty state, or demo. */
internal sealed interface LibraryState {
    data object Loading : LibraryState
    data object NeedsPermission : LibraryState
    data object Empty : LibraryState

    /** The phone's media index could not be read: not the same as having no music. */
    data object Failed : LibraryState
    data class Ready(val albums: List<Album>) : LibraryState
    data class Demo(val albums: List<Album>) : LibraryState
}

/**
 * Loads the library and keeps it fresh. A scan that fails never replaces
 * a library that was read before. Used from the main thread only.
 */
internal class LibraryController(
    private val scope: CoroutineScope,
    private val permitted: () -> Boolean,
    private val onRescanFailed: () -> Unit,
    /** Null when the scan failed. */
    private val scan: suspend () -> List<Album>?,
) {
    var state by mutableStateOf<LibraryState>(LibraryState.Loading)
        private set

    /** A rescan the user should see is running (pull to refresh, an edit). */
    var refreshing by mutableStateOf(false)
        private set

    private var scanning = false
    private var scanAgain = false

    fun showDemo() {
        state = LibraryState.Demo(MockLibrary.albums)
    }

    /** First load, or a retry from a full-screen state: shows the loading screen. */
    suspend fun load() {
        if (!permitted()) {
            state = LibraryState.NeedsPermission
            return
        }
        state = LibraryState.Loading
        val albums = scan()
        when {
            albums != null -> accept(albums)
            else -> {
                val known = LibraryHolder.albums.orEmpty()
                state = if (known.isEmpty()) LibraryState.Failed else LibraryState.Ready(known)
            }
        }
    }

    /**
     * Scans again behind the current screen. Asked while a scan is
     * running, it scans once more afterwards, so an edit made meanwhile
     * is never missed. [quiet]: nobody asked for it, so show nothing.
     */
    fun rescan(quiet: Boolean = false) {
        if (!permitted()) return
        if (!quiet) refreshing = true
        if (scanning) {
            scanAgain = true
            return
        }
        scanning = true
        scope.launch {
            try {
                var albums: List<Album>?
                do {
                    scanAgain = false
                    albums = scan()
                } while (scanAgain)
                if (albums != null) accept(albums) else if (refreshing) onRescanFailed()
            } finally {
                scanning = false
                refreshing = false
            }
        }
    }

    /** The phone's music changed: pick it up, unless another screen has to be dealt with first. */
    fun mediaChanged() {
        when (state) {
            is LibraryState.Ready, LibraryState.Empty, LibraryState.Failed -> rescan(quiet = true)
            else -> Unit
        }
    }

    private fun accept(albums: List<Album>) {
        // Nothing new: keep the same list, and everything derived from it.
        if ((state as? LibraryState.Ready)?.albums == albums) return
        LibraryHolder.publish(albums)
        state = if (albums.isEmpty()) LibraryState.Empty else LibraryState.Ready(albums)
    }
}
