package com.sonora.nowplaying

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** What a lyrics lookup ended with. */
sealed interface LyricsResult {
    data class Found(val lyrics: Lyrics) : LyricsResult
    /** Looked (or the song is known to have none). */
    data object NotFound : LyricsResult
    data object Instrumental : LyricsResult
    /** Online lookup is off and nothing local was found. */
    data object Off : LyricsResult
    /** Could not ask: no connection or the service failed. Tried again later. */
    data object Offline : LyricsResult
}

/**
 * Lyrics from LRCLIB, gathered in the background and kept on the phone.
 *
 * Every answer is saved under files/lyrics, one small file per song
 * (keyed by artist and title, so rescans and retags keep it): the lyrics,
 * "instrumental", or "none" with the day it was asked (asked again after
 * [RETRY_MISSING_MS]). Failed lookups are never saved.
 *
 * The playing song and the next ones are fetched on any connection; the
 * rest of the library is swept slowly on unmetered networks only.
 */
object LyricsOnline {
    const val RETRY_MISSING_MS = 14L * 24 * 60 * 60 * 1000
    private const val SWEEP_GAP_MS = 1_500L
    private const val NONE = "#spindle:none "
    private const val INSTRUMENTAL = "#spindle:instrumental"

    /** User setting: look lyrics up online. On unless turned off. */
    var enabled by mutableStateOf(true)
        private set

    /** Bumped whenever a lookup saved something, so open screens can refresh. */
    var revision by mutableIntStateOf(0)
        private set

    /** Songs with saved online lyrics, for Settings. */
    var savedCount by mutableIntStateOf(0)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchLock = Mutex()
    private var sweepJob: Job? = null
    private var library: List<Album> = emptyList()

    fun init(context: Context, on: Boolean) {
        enabled = on
        val app = context.applicationContext
        scope.launch { savedCount = countSaved(app) }
    }

    fun setEnabled(context: Context, on: Boolean) {
        enabled = on
        if (on) sweep(context, library) else sweepJob?.cancel()
    }

    // --- Disk cache ----------------------------------------------------------

    private fun dir(context: Context) = File(context.filesDir, "lyrics").apply { mkdirs() }

    internal fun keyFor(artist: String, title: String): String {
        val raw = LyricsStore.normalize(artist) + "|" + LyricsStore.normalize(LrcLib.plainTitle(title))
        return MessageDigest.getInstance("SHA-1").digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    private fun fileFor(context: Context, artist: String, title: String) =
        File(dir(context), keyFor(artist, title) + ".lrc")

    /** A saved answer, or null when never asked (or "none" is old enough to ask again). */
    fun cached(context: Context, artist: String, title: String, now: Long = System.currentTimeMillis()): LyricsResult? {
        val file = fileFor(context, artist, title)
        if (!file.exists()) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        return decode(text, now)
    }

    internal fun decode(text: String, now: Long): LyricsResult? = when {
        text.startsWith(INSTRUMENTAL) -> LyricsResult.Instrumental
        text.startsWith(NONE) -> {
            val askedAt = text.removePrefix(NONE).trim().toLongOrNull() ?: 0L
            if (now - askedAt < RETRY_MISSING_MS) LyricsResult.NotFound else null
        }
        else -> LrcParser.parse(text, source = "online")?.let { LyricsResult.Found(it) }
    }

    internal fun encode(answer: LrcLib.Answer, now: Long): String = when (answer) {
        is LrcLib.Answer.Found -> answer.text
        LrcLib.Answer.Instrumental -> INSTRUMENTAL
        LrcLib.Answer.Missing -> "$NONE$now"
    }

    private fun countSaved(context: Context): Int =
        dir(context).listFiles()?.count { f ->
            f.name.endsWith(".lrc") && runCatching {
                f.bufferedReader().use { r -> r.read().let { it != '#'.code } }
            }.getOrDefault(false)
        } ?: 0

    // --- Network -------------------------------------------------------------

    private fun network(context: Context): NetworkCapabilities? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        return cm.getNetworkCapabilities(cm.activeNetwork)
    }

    fun isOnline(context: Context): Boolean =
        network(context)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    private fun isUnmetered(context: Context): Boolean =
        network(context)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true

    // --- Lookups -------------------------------------------------------------

    /**
     * Saved answer, else ask LRCLIB now (when on and online) and save it.
     * Null only when there was nothing to ask about.
     */
    suspend fun lookUp(context: Context, artist: String, title: String, album: String?, durationMs: Long): LyricsResult {
        cached(context, artist, title)?.let { return it }
        if (!enabled) return LyricsResult.Off
        if (!isOnline(context)) return LyricsResult.Offline
        return fetchLock.withLock {
            // Another caller may have saved it while this one waited.
            cached(context, artist, title)?.let { return@withLock it }
            val answer = try {
                LrcLib.fetch(artist, title, album, durationMs)
            } catch (_: IOException) {
                return@withLock LyricsResult.Offline
            }
            val now = System.currentTimeMillis()
            runCatching { fileFor(context, artist, title).writeText(encode(answer, now)) }
            if (answer is LrcLib.Answer.Found) savedCount += 1
            revision += 1
            decode(encode(answer, now), now) ?: LyricsResult.NotFound
        }
    }

    /** The playing song and the [count] after it, on any connection: they are next. */
    fun ahead(context: Context, album: Album, fromIndex: Int, count: Int = 2) {
        if (!enabled || album.id == "mock-00") return
        val app = context.applicationContext
        scope.launch {
            for (i in fromIndex..fromIndex + count) {
                val track = album.tracks.getOrNull(i) ?: break
                if (needsLookup(app, album, i)) {
                    lookUp(app, track.artist ?: album.artist, track.title, album.title, track.durationMs)
                }
            }
        }
    }

    /** The whole library, slowly, on unmetered networks; restarts when the library changes. */
    fun sweep(context: Context, albums: List<Album>) {
        library = albums
        sweepJob?.cancel()
        if (!enabled || albums.isEmpty()) return
        val app = context.applicationContext
        sweepJob = scope.launch {
            delay(20_000L) // Let the app settle first.
            for (album in albums) {
                if (album.id == "mock-00") continue
                for ((i, track) in album.tracks.withIndex()) {
                    if (!isActive) return@launch
                    while (isActive && !(isOnline(app) && isUnmetered(app))) delay(60_000L)
                    if (!needsLookup(app, album, i)) continue
                    val result = lookUp(app, track.artist ?: album.artist, track.title, album.title, track.durationMs)
                    // A failed lookup waits longer before the next try.
                    delay(if (result == LyricsResult.Offline) 60_000L else SWEEP_GAP_MS)
                }
            }
        }
    }

    /** Not answered yet, and no local lyrics (folder or tags) to make asking pointless. */
    private suspend fun needsLookup(context: Context, album: Album, index: Int): Boolean {
        val track = album.tracks.getOrNull(index) ?: return false
        if (track.uri == null) return false
        if (cached(context, track.artist ?: album.artist, track.title) != null) return false
        return !LyricsStore.hasLocal(context, album, index)
    }
}
