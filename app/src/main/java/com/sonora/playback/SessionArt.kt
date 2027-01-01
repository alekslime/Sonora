package com.sonora.playback

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import com.sonora.data.Album

/**
 * Covers and album details for the lock screen, notification and car.
 * Covers are read in the background and asked for on the main thread,
 * so the cache is locked.
 */
internal class SessionArt(private val context: Context) {

    private val cache = LinkedHashMap<String, ByteArray>(CACHE_CAP, 0.75f, true)

    /** The cover if it has been read already. */
    fun cached(uri: String): ByteArray? = synchronized(cache) { cache[uri] }

    /** Reads files: call off the main thread. */
    fun artFor(uri: String): ByteArray? {
        cached(uri)?.let { return it }
        // Embedded art first; else the cover Spindle shows for the album
        // (a folder image or its own drawn cover), so the lock screen is
        // never blank.
        val bytes = embeddedArt(uri) ?: albumArt(uri) ?: return null
        synchronized(cache) {
            cache[uri] = bytes
            while (cache.size > CACHE_CAP) cache.remove(cache.keys.first())
        }
        return bytes
    }

    private fun albumArt(uri: String): ByteArray? = runCatching {
        val album = albumFor(uri) ?: return null
        val bitmap = com.sonora.data.ArtworkCache.getOrLoad(context, album, LOCK_ART_PX)
            .asAndroidBitmap()
        java.io.ByteArrayOutputStream().use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
    }.getOrNull()

    /** The library album a queued file belongs to, also inside mixed queues (liked, playlists). */
    fun albumFor(uri: String): Album? {
        val library = com.sonora.data.LibraryHolder.albums
        val queue = PlaybackOrchestrator.state?.album
        val track = queue?.tracks?.firstOrNull { it.uri == uri }
        track?.albumId?.let { id -> library?.firstOrNull { it.id == id }?.let { return it } }
        if (queue != null && track != null && !com.sonora.nowplaying.QueueIds.isQueue(queue.id)) return queue
        return library?.firstOrNull { a -> a.tracks.any { it.uri == uri } }
    }

    private fun embeddedArt(uri: String): ByteArray? {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, android.net.Uri.parse(uri))
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Best effort.
            }
        }
    }

    private companion object {
        const val CACHE_CAP = 8
        const val LOCK_ART_PX = 512
    }
}
