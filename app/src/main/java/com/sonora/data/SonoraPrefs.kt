package com.sonora.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sonora.gesture.GestureConfig
import com.sonora.studio.AudioStudioConfig
import com.sonora.studio.ReplayGainMode
import kotlinx.coroutines.flow.first

val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore("sonora")

/**
 * M5 persistence for Studio and gesture settings. Reads degrade to
 * defaults entry-by-entry, so a corrupt or half-written store can never
 * break launch; encoding helpers are pure and tested.
 */
object SonoraPrefs {

    private val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
    private val EQ_BANDS = stringPreferencesKey("eq_bands")
    private val EQ_PRESET = stringPreferencesKey("eq_preset")
    private val PREAMP = floatPreferencesKey("preamp_db")
    private val EXTRA_BOOST = booleanPreferencesKey("preamp_extra_boost")
    private val REPLAY_GAIN = stringPreferencesKey("replay_gain")
    private val GAPLESS = booleanPreferencesKey("gapless")
    private val XFADE_ENABLED = booleanPreferencesKey("xfade_enabled")
    private val XFADE_SECS = intPreferencesKey("xfade_secs")
    private val CRACKLE = booleanPreferencesKey("vinyl_crackle")
    private val VINYL = booleanPreferencesKey("vinyl_stops")
    private val SPEED = floatPreferencesKey("speed")
    private val PITCH = intPreferencesKey("pitch_semitones")

    private val GEST_ENABLED = booleanPreferencesKey("gest_enabled")
    private val GEST_HOLD_MS = longPreferencesKey("gest_hold_ms")
    private val GEST_HAPTICS = booleanPreferencesKey("gest_haptics")
    private val GEST_REDUCED_MOTION = booleanPreferencesKey("gest_reduced_motion")
    private val SNAPSHOT = stringPreferencesKey("playback_snapshot")
    private val LIKED = stringPreferencesKey("liked_tracks")
    private val HISTORY = stringPreferencesKey("play_history")
    private val PLAYLISTS = stringPreferencesKey("playlists")
    private val YEARS = stringPreferencesKey("stats_years")
    private val TRACK_MS = stringPreferencesKey("stats_track_ms")
    private val BOOKMARKS = stringPreferencesKey("bookmarks")
    private val ALBUM_RESUME = stringPreferencesKey("album_resume")
    private val DEVICE_EQ = stringPreferencesKey("device_eq")
    private val SMART = stringPreferencesKey("smart_playlists")
    private val TAG_EDITS = stringPreferencesKey("tag_edits")
    private val STATS = stringPreferencesKey("listening_stats")
    private val THEME = stringPreferencesKey("theme_mode")
    private val LYRICS_DIR = stringPreferencesKey("lyrics_dir")
    private val SLEEP_FADE = booleanPreferencesKey("sleep_fade")
    private val LYRICS_ONLINE = booleanPreferencesKey("lyrics_online")

    suspend fun loadStudio(context: Context): AudioStudioConfig {
        val prefs = context.sonoraDataStore.data.first()
        val defaults = AudioStudioConfig()
        val extraBoost = prefs[EXTRA_BOOST] ?: defaults.extraBoost
        return AudioStudioConfig(
            eqEnabled = prefs[EQ_ENABLED] ?: defaults.eqEnabled,
            bands = decodeBands(prefs[EQ_BANDS]) ?: defaults.bands,
            presetName = prefs[EQ_PRESET] ?: defaults.presetName,
            preampDb = AudioStudioConfig.clampPreamp(prefs[PREAMP] ?: defaults.preampDb, extraBoost),
            extraBoost = extraBoost,
            replayGain = decodeReplayGain(prefs[REPLAY_GAIN]),
            gapless = prefs[GAPLESS] ?: defaults.gapless,
            crossfadeEnabled = prefs[XFADE_ENABLED] ?: defaults.crossfadeEnabled,
            crossfadeSecs = (prefs[XFADE_SECS] ?: defaults.crossfadeSecs)
                .coerceIn(AudioStudioConfig.MIN_CROSSFADE_SECS, AudioStudioConfig.MAX_CROSSFADE_SECS),
            // Someone who chose crossfade before this existed keeps it.
            vinylStops = prefs[VINYL] ?: (prefs[XFADE_ENABLED] != true),
            vinylCrackle = prefs[CRACKLE] ?: defaults.vinylCrackle,
            speed = AudioStudioConfig.clampSpeed(prefs[SPEED] ?: defaults.speed),
            pitchSemitones = AudioStudioConfig.clampPitch(prefs[PITCH] ?: defaults.pitchSemitones),
        )
    }

    suspend fun saveStudio(context: Context, config: AudioStudioConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[EQ_ENABLED] = config.eqEnabled
            prefs[EQ_BANDS] = encodeBands(config.bands)
            prefs[EQ_PRESET] = config.presetName
            prefs[PREAMP] = config.preampDb
            prefs[EXTRA_BOOST] = config.extraBoost
            prefs[REPLAY_GAIN] = config.replayGain.name
            prefs[GAPLESS] = config.gapless
            prefs[XFADE_ENABLED] = config.crossfadeEnabled
            prefs[XFADE_SECS] = config.crossfadeSecs
            prefs[CRACKLE] = config.vinylCrackle
            prefs[VINYL] = config.vinylStops
            prefs[SPEED] = config.speed
            prefs[PITCH] = config.pitchSemitones
        }
    }

    suspend fun loadGestures(context: Context): GestureConfig {
        val prefs = context.sonoraDataStore.data.first()
        val defaults = GestureConfig()
        return GestureConfig(
            enabled = prefs[GEST_ENABLED] ?: defaults.enabled,
            holdDurationMs = (prefs[GEST_HOLD_MS] ?: defaults.holdDurationMs)
                .coerceIn(GestureConfig.MIN_HOLD_MS, GestureConfig.MAX_HOLD_MS),
            haptics = prefs[GEST_HAPTICS] ?: defaults.haptics,
            reducedMotion = prefs[GEST_REDUCED_MOTION] ?: defaults.reducedMotion,
        )
    }

    suspend fun saveGestures(context: Context, config: GestureConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[GEST_ENABLED] = config.enabled
            prefs[GEST_HOLD_MS] = config.holdDurationMs
            prefs[GEST_HAPTICS] = config.haptics
            prefs[GEST_REDUCED_MOTION] = config.reducedMotion
        }
    }

    /** M7 resumable session. Reads degrade to null (nothing to resume). */
    suspend fun saveSnapshot(context: Context, snapshot: PlaybackSnapshot) {
        context.sonoraDataStore.edit { prefs ->
            prefs[SNAPSHOT] = PlaybackSnapshot.encode(snapshot)
        }
    }

    suspend fun loadSnapshot(context: Context): PlaybackSnapshot? {
        val prefs = context.sonoraDataStore.data.first()
        return PlaybackSnapshot.decode(prefs[SNAPSHOT])
    }

    /** M8 liked songs. Reads degrade to empty (nothing liked yet). */
    suspend fun loadLiked(context: Context): Set<String> {
        val prefs = context.sonoraDataStore.data.first()
        return com.sonora.nowplaying.LikedStore.decode(prefs[LIKED])
    }

    suspend fun saveLiked(context: Context, keys: Set<String>) {
        context.sonoraDataStore.edit { prefs ->
            prefs[LIKED] = com.sonora.nowplaying.LikedStore.encode(keys)
        }
    }

    /** M11 recently-played history. Reads degrade to empty. */
    suspend fun loadHistory(context: Context): List<String> {
        val prefs = context.sonoraDataStore.data.first()
        return com.sonora.nowplaying.PlayHistory.decode(prefs[HISTORY])
    }

    suspend fun saveHistory(context: Context, keys: List<String>) {
        context.sonoraDataStore.edit { prefs ->
            prefs[HISTORY] = com.sonora.nowplaying.PlayHistory.encode(keys)
        }
    }

    /** M12 playlists. Reads degrade to empty. */
    suspend fun loadPlaylists(context: Context): List<com.sonora.nowplaying.Playlist> {
        val prefs = context.sonoraDataStore.data.first()
        return com.sonora.nowplaying.PlaylistsStore.decode(prefs[PLAYLISTS])
    }

    suspend fun savePlaylists(context: Context, lists: List<com.sonora.nowplaying.Playlist>) {
        context.sonoraDataStore.edit { prefs ->
            prefs[PLAYLISTS] = com.sonora.nowplaying.PlaylistsStore.encode(lists)
        }
    }

    /** M12 lifetime stats. Reads degrade to zeros. */
    suspend fun loadStats(context: Context): com.sonora.nowplaying.StatsData? {
        val prefs = context.sonoraDataStore.data.first()
        return com.sonora.nowplaying.ListeningStats.decode(prefs[STATS])
    }

    suspend fun saveStats(context: Context) {
        context.sonoraDataStore.edit { prefs ->
            prefs[STATS] = com.sonora.nowplaying.ListeningStats.encode()
            prefs[YEARS] = com.sonora.nowplaying.ListeningStats.encodeYears()
            prefs[TRACK_MS] = com.sonora.nowplaying.ListeningStats.encodeTrackMs()
        }
    }

    /** Song detail edits ([TagEdits]); reads degrade to none. */
    suspend fun loadTagEdits(context: Context): Map<String, TagEdit> =
        TagEdits.decode(context.sonoraDataStore.data.first()[TAG_EDITS])

    suspend fun saveTagEdits(context: Context, edits: Map<String, TagEdit>) {
        context.sonoraDataStore.edit { prefs -> prefs[TAG_EDITS] = TagEdits.encode(edits) }
    }

    /** EQ per output device ([com.sonora.studio.DeviceEq]). Reads degrade to none. */
    suspend fun loadDeviceEq(context: Context): com.sonora.studio.DeviceEqState =
        com.sonora.studio.DeviceEqState.decode(context.sonoraDataStore.data.first()[DEVICE_EQ])

    suspend fun saveDeviceEq(context: Context, state: com.sonora.studio.DeviceEqState) {
        context.sonoraDataStore.edit { prefs -> prefs[DEVICE_EQ] = com.sonora.studio.DeviceEqState.encode(state) }
    }

    /** Smart playlists ([com.sonora.nowplaying.SmartPlaylistsStore]). Reads degrade to none. */
    suspend fun loadSmartPlaylists(context: Context): List<com.sonora.nowplaying.SmartPlaylist> =
        com.sonora.nowplaying.SmartPlaylistsStore.decode(context.sonoraDataStore.data.first()[SMART])

    suspend fun saveSmartPlaylists(context: Context, lists: List<com.sonora.nowplaying.SmartPlaylist>) {
        context.sonoraDataStore.edit { prefs -> prefs[SMART] = com.sonora.nowplaying.SmartPlaylistsStore.encode(lists) }
    }

    /** Bookmarks and favorite parts. Reads degrade to none. */
    /** Where each album was left ([com.sonora.nowplaying.AlbumResume]). */
    suspend fun loadAlbumResume(context: Context): Map<String, com.sonora.nowplaying.ResumePoint> =
        com.sonora.nowplaying.AlbumResume.decode(context.sonoraDataStore.data.first()[ALBUM_RESUME])

    suspend fun saveAlbumResume(context: Context, points: Map<String, com.sonora.nowplaying.ResumePoint>) {
        context.sonoraDataStore.edit { prefs -> prefs[ALBUM_RESUME] = com.sonora.nowplaying.AlbumResume.encode(points) }
    }

    suspend fun loadBookmarks(context: Context): List<com.sonora.nowplaying.Bookmark> =
        com.sonora.nowplaying.BookmarkStore.decode(context.sonoraDataStore.data.first()[BOOKMARKS])

    suspend fun saveBookmarks(context: Context, list: List<com.sonora.nowplaying.Bookmark>) {
        context.sonoraDataStore.edit { prefs -> prefs[BOOKMARKS] = com.sonora.nowplaying.BookmarkStore.encode(list) }
    }

    /** Real time heard and last-played day per song. Reads degrade to none. */
    suspend fun loadTrackMs(context: Context): Pair<Map<String, Long>, Map<String, String>> =
        com.sonora.nowplaying.ListeningStats.decodeTrack(context.sonoraDataStore.data.first()[TRACK_MS])
            ?: (emptyMap<String, Long>() to emptyMap())

    /** Per-year counters for the year in music. Reads degrade to none. */
    suspend fun loadYears(context: Context): Map<Int, com.sonora.nowplaying.YearCounts> =
        com.sonora.nowplaying.ListeningStats.decodeYears(context.sonoraDataStore.data.first()[YEARS]).orEmpty()

    /** M27 folder of .lrc files (a persisted document-tree URI), or null. */
    suspend fun loadLyricsDir(context: Context): String? =
        context.sonoraDataStore.data.first()[LYRICS_DIR]

    suspend fun saveLyricsDir(context: Context, uri: String?) {
        context.sonoraDataStore.edit { prefs ->
            if (uri == null) prefs.remove(LYRICS_DIR) else prefs[LYRICS_DIR] = uri
        }
    }

    /** M27 sleep timer: fade the music out over its last minute. */
    /** Look lyrics up online ([com.sonora.nowplaying.LyricsOnline]). On unless turned off. */
    suspend fun loadLyricsOnline(context: Context): Boolean =
        context.sonoraDataStore.data.first()[LYRICS_ONLINE] ?: true

    suspend fun saveLyricsOnline(context: Context, on: Boolean) {
        context.sonoraDataStore.edit { prefs -> prefs[LYRICS_ONLINE] = on }
    }

    suspend fun loadSleepFade(context: Context): Boolean =
        context.sonoraDataStore.data.first()[SLEEP_FADE] ?: true

    suspend fun saveSleepFade(context: Context, fade: Boolean) {
        context.sonoraDataStore.edit { prefs -> prefs[SLEEP_FADE] = fade }
    }

    /** M15 appearance mode. Reads degrade to system. */
    suspend fun loadTheme(context: Context): com.sonora.theme.ThemeMode {
        val prefs = context.sonoraDataStore.data.first()
        return try {
            val raw = prefs[THEME]
            if (raw == null) com.sonora.theme.ThemeMode.SYSTEM
            else com.sonora.theme.ThemeMode.valueOf(raw)
        } catch (_: IllegalArgumentException) {
            com.sonora.theme.ThemeMode.SYSTEM
        }
    }

    suspend fun saveTheme(context: Context, mode: com.sonora.theme.ThemeMode) {
        context.sonoraDataStore.edit { prefs ->
            prefs[THEME] = mode.name
        }
    }

    /** Comma-joined dB values, clamped to the Studio range. */
    fun encodeBands(bands: List<Float>): String {
        require(bands.size == AudioStudioConfig.BAND_COUNT) {
            "Need ${AudioStudioConfig.BAND_COUNT} bands"
        }
        return bands.joinToString(",") { AudioStudioConfig.clampDb(it).toString() }
    }

    /** Null when missing or malformed, so callers fall back to defaults. */
    fun decodeBands(raw: String?): List<Float>? {
        if (raw.isNullOrBlank()) return null
        val values = raw.split(",").map { part ->
            part.toFloatOrNull()?.let { AudioStudioConfig.clampDb(it) } ?: return null
        }
        return values.takeIf { it.size == AudioStudioConfig.BAND_COUNT }
    }

    fun decodeReplayGain(raw: String?): ReplayGainMode {
        return try {
            if (raw == null) ReplayGainMode.OFF else ReplayGainMode.valueOf(raw)
        } catch (_: IllegalArgumentException) {
            ReplayGainMode.OFF
        }
    }
}
