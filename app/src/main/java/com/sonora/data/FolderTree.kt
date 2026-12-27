package com.sonora.data

import com.sonora.nowplaying.LikedEntry

/** A folder of music: its songs and the folders inside it. */
data class FolderNode(
    /** Full path, like "Music/Metal/Tool"; "" for the top. */
    val path: String,
    /** The folder's own name, the last part of [path]. */
    val name: String,
    val songs: List<LikedEntry>,
    val children: List<FolderNode>,
    /**
     * Where a joined row sits, like "Android/media/com.whatsapp" for
     * WhatsApp Audio; blank when the row is just its parent's child.
     */
    val within: String = "",
) {
    /** Every song here and below, folders first in name order, then this folder's songs. */
    val allSongs: List<LikedEntry> by lazy { songs + children.flatMap { it.allSongs } }
    val totalSongs: Int get() = allSongs.size
}

/**
 * The library as folders on the phone. Folders that hold nothing but one
 * other folder are skipped: the row shows the folder with music ("Metal")
 * and says where it is ("Music"), so the top level is not a lonely
 * "Music" to tap through. Pure.
 */
object FolderTree {

    /** "Music/Metal/" or "/storage/emulated/0/Music/Metal/x.mp3" to "Music/Metal". */
    fun normalize(raw: String?, fromFilePath: Boolean): String? {
        if (raw.isNullOrBlank()) return null
        var path = raw.replace('\\', '/')
        if (fromFilePath) {
            path = path.substringBeforeLast('/', "")
            // Drop the storage root: /storage/emulated/0/ or /storage/XXXX-XXXX/.
            path = path.replace(Regex("^/storage/(emulated/\\d+|[^/]+)/?"), "").replace(Regex("^/sdcard/?"), "")
        }
        return path.trim('/').replace(Regex("/+"), "/").ifBlank { null }
    }

    fun build(albums: List<Album>): FolderNode {
        val byFolder = LinkedHashMap<String, MutableList<LikedEntry>>()
        for (entry in LibraryIndex.of(albums).entries) {
            val folder = entry.album.tracks[entry.trackIndex].folder ?: continue
            byFolder.getOrPut(folder) { mutableListOf() } += entry
        }
        // Every ancestor exists as a node, even without songs of its own.
        val paths = sortedSetOf(String.CASE_INSENSITIVE_ORDER)
        for (p in byFolder.keys) {
            var cur = p
            while (true) {
                paths += cur
                cur = cur.substringBeforeLast('/', "")
                if (cur.isEmpty()) break
            }
        }
        val childrenOf = HashMap<String, MutableList<String>>()
        for (p in paths) childrenOf.getOrPut(p.substringBeforeLast('/', "")) { mutableListOf() } += p
        fun node(path: String): FolderNode = FolderNode(
            path = path,
            name = path.substringAfterLast('/'),
            songs = byFolder[path].orEmpty(),
            children = childrenOf[path].orEmpty().map(::node).map(::join),
        )
        return FolderNode("", "", emptyList(), childrenOf[""].orEmpty().map(::node).map(::join))
    }

    /** Folds "Music" holding only "Metal" into one "Metal" row, within "Music". */
    private fun join(node: FolderNode): FolderNode {
        var cur = node
        while (cur.songs.isEmpty() && cur.children.size == 1) cur = cur.children.single()
        if (cur === node) return node
        val parentOfNode = node.path.substringBeforeLast('/', "")
        val within = cur.path.substringBeforeLast('/').removePrefix(parentOfNode).trimStart('/')
        return cur.copy(within = within)
    }

    /** The node at [path], wherever joining put it. */
    fun find(root: FolderNode, path: String): FolderNode? {
        if (path.isEmpty()) return root
        if (root.path == path) return root
        for (child in root.children) {
            if (path == child.path || path.startsWith(child.path + "/")) return find(child, path)
            // A joined child skips levels: its path is deeper than the one asked.
            if (child.path.startsWith("$path/")) return child
        }
        return null
    }
}
