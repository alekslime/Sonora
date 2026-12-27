package com.sonora.nowplaying

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import com.sonora.data.SonoraPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Where lyrics come from, in order:
 *  1. the lyrics folder the user picked (Settings): an .lrc file named
 *     like the audio file, "Artist - Title" or the title;
 *  2. lyrics embedded in the file's tags ([EmbeddedLyrics]);
 *  3. LRCLIB, saved on the phone ([LyricsOnline]);
 *  4. the demo album's sample.
 * Local results are cached per track for the session.
 */
object LyricsStore {
    /** Persisted document-tree URI of the lyrics folder, or null. */
    var folderUri by mutableStateOf<String?>(null)
        private set

    /** Display name of the chosen folder, for Settings. */
    var folderName by mutableStateOf<String?>(null)
        private set

    private val cache = object : LinkedHashMap<String, Lyrics?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Lyrics?>?) = size > 120
    }
    private var folderIndex: Map<String, Uri>? = null
    private val indexLock = Mutex()

    suspend fun init(context: Context) {
        val saved = SonoraPrefs.loadLyricsDir(context) ?: return
        // A folder whose permission was revoked is forgotten quietly.
        val held = context.contentResolver.persistedUriPermissions.any { it.uri.toString() == saved && it.isReadPermission }
        if (held) {
            folderUri = saved
            folderName = withContext(Dispatchers.IO) { treeName(context, Uri.parse(saved)) }
        } else {
            SonoraPrefs.saveLyricsDir(context, null)
        }
    }

    suspend fun setFolder(context: Context, tree: Uri?) {
        val resolver = context.contentResolver
        folderUri?.let { old ->
            runCatching {
                resolver.releasePersistableUriPermission(Uri.parse(old), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (tree != null) {
            runCatching {
                resolver.takePersistableUriPermission(tree, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        folderUri = tree?.toString()
        folderName = tree?.let { withContext(Dispatchers.IO) { treeName(context, it) } }
        SonoraPrefs.saveLyricsDir(context, folderUri)
        indexLock.withLock { folderIndex = null }
        synchronized(cache) { cache.clear() }
    }

    /** Lyrics for one track and, when there are none, why. Runs file and network work off the main thread. */
    suspend fun load(context: Context, album: Album, trackIndex: Int): LyricsResult {
        val track = album.tracks.getOrNull(trackIndex) ?: return LyricsResult.NotFound
        if (album.id == "mock-00") return LyricsResult.Found(seedLyrics)
        local(context, album, trackIndex)?.let { return LyricsResult.Found(it) }
        if (track.uri == null) return LyricsResult.NotFound
        return withContext(Dispatchers.IO) {
            LyricsOnline.lookUp(context, track.artist ?: album.artist, track.title, album.title, track.durationMs)
        }
    }

    /** True when the folder or the file's tags have lyrics for this track. */
    suspend fun hasLocal(context: Context, album: Album, trackIndex: Int): Boolean =
        local(context, album, trackIndex) != null

    /** Lyrics from the folder or the tags, or null. */
    private suspend fun local(context: Context, album: Album, trackIndex: Int): Lyrics? {
        val track = album.tracks.getOrNull(trackIndex) ?: return null
        val uriString = track.uri ?: return null
        val key = "$uriString|${folderUri.orEmpty()}"
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val found = withContext(Dispatchers.IO) {
            val uri = Uri.parse(uriString)
            val artist = track.artist ?: album.artist
            fromFolder(context, uri, artist, track.title) ?: fromTags(context, uri)
        }
        synchronized(cache) { cache[key] = found }
        return found
    }

    private fun fromTags(context: Context, uri: Uri): Lyrics? = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            java.io.FileInputStream(pfd.fileDescriptor).channel.use { channel ->
                EmbeddedLyrics.read(ChannelSource(channel))
            }
        }
    }.getOrNull()

    private suspend fun fromFolder(context: Context, audio: Uri, artist: String, title: String): Lyrics? {
        val tree = folderUri?.let(Uri::parse) ?: return null
        val index = indexLock.withLock {
            folderIndex ?: buildIndex(context, tree).also { folderIndex = it }
        }
        if (index.isEmpty()) return null
        val names = buildList {
            displayName(context, audio)?.substringBeforeLast('.')?.let(::add)
            add("$artist - $title")
            add(title)
        }
        val hit = names.firstNotNullOfOrNull { index[normalize(it)] } ?: return null
        val text = runCatching {
            context.contentResolver.openInputStream(hit)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return null
        return LrcParser.parse(text, source = "folder")
    }

    /** All .lrc files under the tree (a few levels deep), by normalised name. */
    private fun buildIndex(context: Context, tree: Uri): Map<String, Uri> {
        val out = HashMap<String, Uri>()
        val resolver = context.contentResolver
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return out
        val queue = ArrayDeque<Pair<String, Int>>().apply { add(rootId to 0) }
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        var visited = 0
        while (queue.isNotEmpty() && visited < 20_000) {
            val (docId, depth) = queue.removeFirst()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            runCatching {
                resolver.query(children, projection, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        visited++
                        val id = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        val mime = c.getString(2)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < 4) queue.add(id to depth + 1)
                        } else if (name.endsWith(".lrc", ignoreCase = true)) {
                            out.putIfAbsent(normalize(name.dropLast(4)), DocumentsContract.buildDocumentUriUsingTree(tree, id))
                        }
                    }
                }
            }
        }
        return out
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun treeName(context: Context, tree: Uri): String? = runCatching {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        context.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /** Case, spacing and punctuation don't decide a match. */
    internal fun normalize(name: String): String =
        name.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private val seedLyrics: Lyrics by lazy {
        Lyrics(
            listOf(
                LyricLine(0, "Static breathes in the wires"),
                LyricLine(2000, "A slow machine starts to hum"),
                LyricLine(4000, "Remember the stillness"),
                LyricLine(6200, "Between the stations"),
                LyricLine(8000, "We were paper satellites"),
                LyricLine(10000, "Drifting through the static sky"),
                LyricLine(12000, "But always back where they should be"),
                LyricLine(14000, "In the signal, find the light"),
            ),
            synced = true,
            source = "demo",
        )
    }
}
