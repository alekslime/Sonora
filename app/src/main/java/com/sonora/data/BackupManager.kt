package com.sonora.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sonora.gesture.GestureConfigStore
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.ListeningStats
import com.sonora.nowplaying.PlayHistory
import com.sonora.nowplaying.PlaylistsStore
import com.sonora.nowplaying.SleepTimer
import com.sonora.studio.AudioStudioStore
import com.sonora.theme.ThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** What a backup or restore moved, for the message afterwards. */
data class BackupSummary(val liked: Int, val playlists: Int, val history: Int)

/**
 * Backs up likes, playlists, play history, listening stats and settings
 * to one file the user picks, and merges such a file back in. Restore
 * adds to what is already here (likes join, playlists merge by id) rather
 * than wiping it, so restoring an old backup never loses anything.
 */
object BackupManager {

    /**
     * Store entries that are not plain settings: written by their own
     * stores, or device-specific (the lyrics folder is a permission grant
     * that cannot move to another install).
     */
    private val NOT_SETTINGS = setOf(
        "playback_snapshot", "liked_tracks", "play_history", "playlists", "listening_stats", "lyrics_dir", "stats_years", "stats_track_ms", "bookmarks", "tag_edits",
    )

    fun suggestedName(): String =
        BackupCodec.fileName(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE))

    suspend fun export(context: Context, target: Uri, albums: List<Album>): BackupSummary {
        val library = prints(albums)
        val liked = LikedStore.liked
        val history = PlayHistory.entries
        val playlists = PlaylistsStore.lists
        val stats = ListeningStats.encode()
        val referenced = liked + history + playlists.flatMap { it.keys } + ListeningStats.trackPlays.keys +
            ListeningStats.years.values.flatMap { it.tracks.keys } + ListeningStats.trackMs.keys + com.sonora.nowplaying.BookmarkStore.items.map { it.key } + TagEditStore.edits.keys
        val prefs = context.sonoraDataStore.data.first()
        val settings = prefs.asMap()
            .filterKeys { it.name !in NOT_SETTINGS }
            .mapKeys { it.key.name }
            .filterValues { it is Boolean || it is Int || it is Long || it is Float || it is String }
        val data = BackupData(
            createdAt = LocalDateTime.now().withNano(0).toString(),
            app = appVersion(context),
            prints = referenced.mapNotNull { key -> library[key]?.let { key to it } }.toMap(),
            liked = liked,
            history = history,
            playlists = playlists,
            stats = stats,
            years = ListeningStats.encodeYears(),
            trackTime = ListeningStats.encodeTrackMs(),
            bookmarks = com.sonora.nowplaying.BookmarkStore.encode(),
            edits = TagEdits.encode(TagEditStore.edits),
            settings = settings,
        )
        val text = BackupCodec.encode(data)
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(target, "wt")?.use { it.write(text.toByteArray()) }
                ?: error("Could not open the file")
        }
        return BackupSummary(liked.size, playlists.size, history.size)
    }

    /** Null when the file is not a SONORA backup. */
    suspend fun restore(context: Context, source: Uri, albums: List<Album>): BackupSummary? {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(source)?.use { it.readBytes().decodeToString() }
        } ?: return null
        val data = BackupCodec.decode(text) ?: return null
        val moved = BackupCodec.remap(data.prints, prints(albums))
        fun map(key: String) = moved[key] ?: key

        val liked = data.liked.map(::map).toSet()
        LikedStore.replace(LikedStore.liked + liked)

        val incoming = data.playlists.map { it.copy(keys = it.keys.map(::map).distinct()) }
        val current = PlaylistsStore.lists
        val merged = current.map { list ->
            val other = incoming.firstOrNull { it.id == list.id } ?: return@map list
            list.copy(keys = (list.keys + other.keys).distinct())
        } + incoming.filter { inc -> current.none { it.id == inc.id } }
        PlaylistsStore.replace(merged)

        PlayHistory.replace((PlayHistory.entries + data.history.map(::map)).distinct())

        com.sonora.nowplaying.ListeningStats.decode(data.stats)?.let { s ->
            if (s.plays > ListeningStats.totalPlays) {
                val tracks = HashMap<String, Int>()
                s.tracks.forEach { (k, n) -> tracks[map(k)] = (tracks[map(k)] ?: 0) + n }
                ListeningStats.replace(s.plays, s.ms, s.artists, tracks, s.dayPlays)
            }
        }
        ListeningStats.decodeYears(data.years)?.let { incoming ->
            // Per year, keep whichever side has listened more.
            val merged = ListeningStats.years.toMutableMap()
            incoming.forEach { (year, y) ->
                if (y.plays > (merged[year]?.plays ?: 0)) {
                    val tracks = HashMap<String, Int>()
                    y.tracks.forEach { (k, n) -> tracks[map(k)] = (tracks[map(k)] ?: 0) + n }
                    merged[year] = y.copy(tracks = tracks)
                }
            }
            ListeningStats.replaceYears(merged)
        }
        ListeningStats.decodeTrack(data.trackTime)?.let { (incoming, days) ->
            // Per song, keep whichever side has heard it longer, and the later last play.
            val merged = ListeningStats.trackMs.toMutableMap()
            incoming.forEach { (k, ms) ->
                val key = map(k)
                if (ms > (merged[key] ?: 0L)) merged[key] = ms
            }
            val lastDays = ListeningStats.trackLastDay.toMutableMap()
            days.forEach { (k, day) ->
                val key = map(k)
                if (day > (lastDays[key] ?: "")) lastDays[key] = day
            }
            ListeningStats.replaceTrackMs(merged, lastDays)
        }
        com.sonora.nowplaying.BookmarkStore.decode(data.bookmarks).takeIf { it.isNotEmpty() }?.let { incoming ->
            // Same bookmark on both sides: this phone's copy wins.
            val have = com.sonora.nowplaying.BookmarkStore.items
            val ids = have.map { it.id }.toSet()
            com.sonora.nowplaying.BookmarkStore.replace(have + incoming.filter { it.id !in ids }.map { it.copy(key = map(it.key)) })
        }
        TagEdits.decode(data.edits).takeIf { it.isNotEmpty() }?.let { incoming ->
            // Edits made on this phone win over the backup's.
            val mapped = incoming.mapKeys { (k, _) -> map(k) }
            TagEditStore.restore(mapped + TagEditStore.edits)
        }

        if (data.settings.isNotEmpty()) {
            context.sonoraDataStore.edit { prefs ->
                data.settings.forEach { (name, value) -> prefs.putTyped(name, value) }
            }
            ThemeStore.replace(SonoraPrefs.loadTheme(context))
            AudioStudioStore.replace(SonoraPrefs.loadStudio(context))
            GestureConfigStore.replace(SonoraPrefs.loadGestures(context))
            SleepTimer.fadeOut = SonoraPrefs.loadSleepFade(context)
        }
        return BackupSummary(liked.size, incoming.size, data.history.size)
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.putTyped(name: String, value: Any) {
        when (value) {
            is Boolean -> this[booleanPreferencesKey(name)] = value
            is Int -> this[intPreferencesKey(name)] = value
            is Long -> this[longPreferencesKey(name)] = value
            is Float -> this[floatPreferencesKey(name)] = value
            is String -> this[stringPreferencesKey(name)] = value
        }
    }

    /** Print of every song in the library, by its liked/history key. */
    private fun prints(albums: List<Album>): Map<String, TrackPrint> {
        val out = HashMap<String, TrackPrint>()
        albums.forEach { album ->
            album.tracks.forEachIndexed { i, track ->
                out[LikedStore.keyFor(album, i)] = TrackPrint(
                    title = track.title,
                    artist = track.artist ?: album.artist,
                    album = album.title,
                    durationMs = track.durationMs,
                )
            }
        }
        return out
    }

    private fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: ""
}
