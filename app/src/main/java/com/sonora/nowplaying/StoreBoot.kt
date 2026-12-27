package com.sonora.nowplaying

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import com.sonora.data.SonoraPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Loads Audio Studio, likes, history, playlists and stats once per process and keeps
 * saving them, whoever starts first: the app's screen or the playback
 * service (Android Auto can play with no screen open).
 */
object StoreBoot {
    private val mutex = Mutex()
    @Volatile
    private var loaded = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    suspend fun ensure(context: Context) {
        if (loaded) return
        val app = context.applicationContext
        mutex.withLock {
            if (loaded) return
            // Playback started with no screen open (the car) sends these
            // to the service: defaults here would wipe the user's EQ.
            com.sonora.studio.AudioStudioStore.replace(SonoraPrefs.loadStudio(app))
            if (com.sonora.data.TagEditStore.edits.isEmpty()) {
                com.sonora.data.TagEditStore.replace(SonoraPrefs.loadTagEdits(app))
            }
            LikedStore.replace(SonoraPrefs.loadLiked(app))
            PlayHistory.replace(SonoraPrefs.loadHistory(app))
            PlaylistsStore.replace(SonoraPrefs.loadPlaylists(app))
            SonoraPrefs.loadStats(app)?.let {
                ListeningStats.replace(it.plays, it.ms, it.artists, it.tracks, it.dayPlays)
            }
            ListeningStats.replaceYears(SonoraPrefs.loadYears(app))
            SonoraPrefs.loadTrackMs(app).let { (times, days) -> ListeningStats.replaceTrackMs(times, days) }
            BookmarkStore.replace(SonoraPrefs.loadBookmarks(app))
            AlbumResume.replace(SonoraPrefs.loadAlbumResume(app))
            SmartPlaylistsStore.replace(SonoraPrefs.loadSmartPlaylists(app))
            loaded = true
            // Save on change; the first emission is what was just loaded.
            scope.launch { snapshotFlow { LikedStore.liked }.drop(1).collect { SonoraPrefs.saveLiked(app, it) } }
            scope.launch { snapshotFlow { PlayHistory.entries }.drop(1).collect { SonoraPrefs.saveHistory(app, it) } }
            scope.launch { snapshotFlow { PlaylistsStore.lists }.drop(1).collect { SonoraPrefs.savePlaylists(app, it) } }
            scope.launch { snapshotFlow { BookmarkStore.items }.drop(1).collect { SonoraPrefs.saveBookmarks(app, it) } }
            scope.launch { snapshotFlow { AlbumResume.points }.drop(1).collect { SonoraPrefs.saveAlbumResume(app, it) } }
            scope.launch { snapshotFlow { SmartPlaylistsStore.lists }.drop(1).collect { SonoraPrefs.saveSmartPlaylists(app, it) } }
            // Time arrives in slices of up to 15 s ([ListenTracker]), so this saves at most that often.
            scope.launch {
                snapshotFlow { ListeningStats.totalPlays to ListeningStats.totalMs }.drop(1).collect { SonoraPrefs.saveStats(app) }
            }
            scope.launch { snapshotFlow { com.sonora.data.TagEditStore.edits }.drop(1).collect { SonoraPrefs.saveTagEdits(app, it) } }
        }
    }
}
