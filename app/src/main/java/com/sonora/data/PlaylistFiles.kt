package com.sonora.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.sonora.R
import com.sonora.i18n.tr
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.Playlist
import com.sonora.nowplaying.PlaylistsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** What an import found. */
data class M3uImport(val playlist: Playlist, val matched: Int, val lines: Int)

/** Reads and writes .m3u files through the system file picker. */
object PlaylistFiles {

    /** Every library song with its file name and path, for matching. */
    private fun candidates(context: Context, albums: List<Album>): List<M3uCandidate> {
        val files = HashMap<Long, Pair<String?, String?>>()
        @Suppress("DEPRECATION")
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.DATA)
        context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) files[c.getLong(0)] = c.getString(1) to c.getString(2)
        }
        return LibraryIndex.of(albums).entries.mapNotNull { entry ->
            val track = entry.album.tracks[entry.trackIndex]
            val uri = track.uri ?: return@mapNotNull null
            val file = runCatching { files[ContentUris.parseId(Uri.parse(uri))] }.getOrNull()
            M3uCandidate(
                key = LikedStore.keyFor(entry.album, entry.trackIndex),
                fileName = file?.first,
                path = file?.second,
                title = track.title,
                artist = track.artist ?: entry.album.artist,
            )
        }
    }

    /** Creates a playlist from the file at [uri]; null when nothing in it is on the phone. */
    suspend fun import(context: Context, uri: Uri, albums: List<Album>): M3uImport? {
        val (name, entries, keys) = withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            val entries = M3u.parse(decode(bytes))
            Triple(displayName(context, uri), entries, M3u.match(entries, candidates(context, albums)))
        } ?: return null
        if (keys.isEmpty()) return null
        val playlist = PlaylistsStore.create(name) ?: return null
        keys.distinct().forEach { PlaylistsStore.addTrack(playlist.id, it) }
        return M3uImport(PlaylistsStore.lists.first { it.id == playlist.id }, keys.distinct().size, entries.size)
    }

    /** Writes [playlist] to [uri]; returns the songs written. */
    suspend fun export(context: Context, uri: Uri, playlist: Playlist, albums: List<Album>): Int = withContext(Dispatchers.IO) {
        val byKey = candidates(context, albums).associateBy { it.key }
        val songs = LibraryIndex.of(albums).resolveOrdered(playlist.keys)
        val entries = songs.map { entry ->
            val track = entry.album.tracks[entry.trackIndex]
            val file = byKey[LikedStore.keyFor(entry.album, entry.trackIndex)]
            M3uEntry(
                location = file?.path ?: file?.fileName ?: track.title,
                title = track.title,
                artist = track.artist ?: entry.album.artist,
                durationSec = (track.durationMs / 1000).toInt(),
            )
        }
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(M3u.write(entries).toByteArray(Charsets.UTF_8)) }
            ?: error("Could not open the file")
        entries.size
    }

    /** UTF-8 if it is valid UTF-8, else Latin-1 (old .m3u files from Windows). */
    private fun decode(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        String(bytes, Charsets.ISO_8859_1)
    }

    private fun displayName(context: Context, uri: Uri): String {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        // Plain file:// links (some file managers) carry no display name: use the path.
        return (name ?: uri.lastPathSegment?.substringAfterLast('/'))
            ?.substringBeforeLast('.')?.ifBlank { null } ?: tr(R.string.imported_playlist)
    }
}
