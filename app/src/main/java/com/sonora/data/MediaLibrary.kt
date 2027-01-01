package com.sonora.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Runtime permission guarding the on-device music library. */
fun audioLibraryPermission(): String {
    return if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

/** One MediaStore audio row, decoupled from [Cursor] so grouping stays pure. */
data class AudioRow(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val year: Int,
    val trackTag: Int,
    val durationMs: Long,
    val uri: String,
    /** MediaStore DATE_ADDED, epoch seconds; 0 when missing. */
    val dateAdded: Long = 0L,
    /** Folder relative to the storage root, like "Music/Metal"; null when unknown. */
    val folder: String? = null,
    /** The album artist tag; null when missing or not reported (before Android 11). */
    val albumArtist: String? = null,
)

/**
 * M5 library scan. Queries MediaStore for music files and groups rows into
 * albums. IO stays in [scanLibrary]; [groupIntoAlbums] is pure and tested.
 */
object MediaLibrary {

    /**
     * Groups flat audio rows into albums sorted by artist then title, with
     * tracks ordered by disc, then track tag. Missing tags degrade gracefully:
     * unknown names, track numbers falling back to position, year 0.
     */
    fun groupIntoAlbums(rows: List<AudioRow>): List<Album> {
        return rows.groupBy { it.albumId }
            .map { (albumId, albumRows) ->
                val ordered = albumRows.sortedWith(
                    compareBy({ it.trackTag.disc().coerceAtLeast(1) }, { it.trackTag.normalizeTrackNumber() ?: 0 }, { it.title }),
                )
                val years = ordered.mapNotNull { it.year.takeIf { y -> y > 0 } }
                Album(
                    id = "media-$albumId",
                    title = ordered.first().album.ifBlank { "Unknown album" },
                    artist = Credits.albumArtist(ordered),
                    year = years.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 0,
                    label = "Local files",
                    tracks = ordered.mapIndexed { index, row ->
                        Track(
                            number = row.trackTag.normalizeTrackNumber() ?: (index + 1),
                            title = row.title.ifBlank { "Unknown title" },
                            durationMs = row.durationMs.coerceAtLeast(0L),
                            uri = row.uri,
                            artist = row.artist.ifBlank { "Unknown artist" },
                            folder = row.folder,
                            disc = row.trackTag.disc(),
                        )
                    },
                    artSeed = albumId,
                    artUri = ordered.first().uri,
                    addedAt = ordered.maxOf { it.dateAdded },
                )
            }
            .sortedWith(compareBy({ it.artist }, { it.title }))
    }

    /**
     * MediaStore TRACK packs disc and track (disc * 1000 + track). Returns
     * the in-disc track number, or null when the tag is missing/unusable so
     * the caller can fall back to positional numbering.
     */
    fun Int.normalizeTrackNumber(): Int? {
        val track = this % 1000
        return if (track > 0) track else null
    }

    /** The disc packed into a TRACK tag; 0 when the file doesn't say. */
    fun Int.disc(): Int = if (this >= 1000) this / 1000 else 0

    /**
     * Reads every music file on shared storage into albums. Never throws:
     * null means the scan failed, which is not the same as having no music.
     */
    suspend fun scanLibrary(contentResolver: ContentResolver): List<Album>? {
        return withContext(Dispatchers.IO) {
            try {
                readRows(contentResolver)?.let { groupIntoAlbums(TagEdits.apply(it, TagEditStore.edits)) }
            } catch (e: Exception) {
                Log.w("Spindle", "Library scan failed", e)
                null
            }
        }
    }

    private fun readRows(contentResolver: ContentResolver): List<AudioRow>? {
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = listOfNotNull(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            // Where the file sits, for the Folders tab: RELATIVE_PATH from
            // Android 10, the file path before.
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
            if (Build.VERSION.SDK_INT >= 30) MediaStore.Audio.Media.ALBUM_ARTIST else null,
        ).toTypedArray()
        val rows = mutableListOf<AudioRow>()
        val cursor: Cursor = contentResolver.query(
            uri,
            projection,
            MediaStore.Audio.Media.IS_MUSIC + " != 0",
            null,
            MediaStore.Audio.Media.ARTIST + ", " + MediaStore.Audio.Media.ALBUM,
        ) ?: return null
        cursor.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val yearCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val trackCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val addedCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val folderCol = it.getColumnIndex(
                if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
            )
            val albumArtistCol = if (Build.VERSION.SDK_INT >= 30) it.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST) else -1
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                rows += AudioRow(
                    id = id,
                    title = it.getString(titleCol).orEmpty(),
                    artist = it.getString(artistCol).orEmpty(),
                    album = it.getString(albumCol).orEmpty(),
                    albumId = it.getLong(albumIdCol),
                    year = it.getInt(yearCol),
                    trackTag = it.getInt(trackCol),
                    durationMs = it.getLong(durationCol),
                    uri = ContentUris.withAppendedId(uri, id).toString(),
                    dateAdded = it.getLong(addedCol),
                    folder = if (folderCol >= 0) FolderTree.normalize(it.getString(folderCol), fromFilePath = Build.VERSION.SDK_INT < 29) else null,
                    albumArtist = if (albumArtistCol >= 0) it.getString(albumArtistCol) else null,
                )
            }
        }
        return rows
    }
}
