package com.sonora.data

import com.sonora.nowplaying.Playlist
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a song looked like when it was backed up. Library keys are
 * MediaStore URIs, which change on a new phone (and can even point at a
 * different song there), so every key in a backup carries this print and
 * restore finds the song again by its tags.
 */
data class TrackPrint(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
)

/** Everything a backup file holds. */
data class BackupData(
    val createdAt: String,
    val app: String,
    val prints: Map<String, TrackPrint>,
    val liked: Set<String>,
    val history: List<String>,
    val playlists: List<Playlist>,
    /** [com.sonora.nowplaying.ListeningStats] in its own store encoding. */
    val stats: String?,
    /** Per-year counters ([com.sonora.nowplaying.ListeningStats.encodeYears]); null in older backups. */
    val years: String? = null,
    /** Real time heard per song ([com.sonora.nowplaying.ListeningStats.encodeTrackMs]); null in older backups. */
    val trackTime: String? = null,
    /** Bookmarks and favorite parts ([com.sonora.nowplaying.BookmarkStore.encode]); null in older backups. */
    val bookmarks: String? = null,
    /** Song detail edits by song key ([TagEdits.encode]); null in older backups. */
    val edits: String? = null,
    /** Plain settings (theme, Studio, gestures...): Boolean, Int, Long, Float or String. */
    val settings: Map<String, Any>,
)

/**
 * Reads and writes SONORA backup files: one readable JSON document, so a
 * backup can be checked (or fixed) by hand. Pure apart from org.json.
 */
object BackupCodec {

    const val FORMAT = "spindle-backup"
    /** Backups written before the app was renamed. */
    private const val OLD_FORMAT = "sonora-backup"
    const val VERSION = 1

    fun fileName(date: String): String = "spindle-backup-$date.json"

    fun encode(data: BackupData): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("created", data.createdAt)
        root.put("app", data.app)
        root.put("liked", JSONArray(data.liked.sorted()))
        root.put("history", JSONArray(data.history))
        root.put(
            "playlists",
            JSONArray(
                data.playlists.map { list ->
                    JSONObject()
                        .put("id", list.id)
                        .put("name", list.name)
                        .put("description", list.description)
                        .put("keys", JSONArray(list.keys))
                },
            ),
        )
        data.stats?.let { root.put("stats", it) }
        data.years?.takeIf { it.isNotEmpty() }?.let { root.put("years", it) }
        data.trackTime?.takeIf { it.isNotEmpty() }?.let { root.put("trackTime", it) }
        data.bookmarks?.takeIf { it.isNotEmpty() }?.let { root.put("bookmarks", it) }
        data.edits?.takeIf { it.isNotEmpty() }?.let { root.put("edits", it) }
        val settings = JSONObject()
        data.settings.toSortedMap().forEach { (key, value) ->
            val type = when (value) {
                is Boolean -> "boolean"
                is Int -> "int"
                is Long -> "long"
                is Float -> "float"
                is String -> "string"
                else -> return@forEach
            }
            val v: Any = if (value is Float) value.toDouble() else value
            settings.put(key, JSONObject().put("type", type).put("value", v))
        }
        root.put("settings", settings)
        val tracks = JSONObject()
        data.prints.toSortedMap().forEach { (key, p) ->
            tracks.put(
                key,
                JSONObject()
                    .put("title", p.title)
                    .put("artist", p.artist)
                    .put("album", p.album)
                    .put("durationMs", p.durationMs),
            )
        }
        root.put("tracks", tracks)
        return root.toString(2)
    }

    /** Null when the text is not a SONORA backup this version can read. */
    fun decode(raw: String): BackupData? = try {
        val root = JSONObject(raw)
        if (root.optString("format") !in setOf(FORMAT, OLD_FORMAT) || root.optInt("version", 0) !in 1..VERSION) {
            null
        } else {
            val prints = mutableMapOf<String, TrackPrint>()
            root.optJSONObject("tracks")?.let { tracks ->
                tracks.keys().forEach { key ->
                    val t = tracks.getJSONObject(key)
                    prints[key] = TrackPrint(
                        title = t.optString("title"),
                        artist = t.optString("artist"),
                        album = t.optString("album"),
                        durationMs = t.optLong("durationMs", 0L),
                    )
                }
            }
            val playlists = root.optJSONArray("playlists")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val p = arr.getJSONObject(i)
                    val id = p.optString("id")
                    val name = p.optString("name")
                    if (id.isBlank() || name.isBlank()) return@mapNotNull null
                    Playlist(id, name, strings(p.optJSONArray("keys")), p.optString("description"))
                }
            } ?: emptyList()
            val settings = mutableMapOf<String, Any>()
            root.optJSONObject("settings")?.let { s ->
                s.keys().forEach { key ->
                    val entry = s.optJSONObject(key) ?: return@forEach
                    val value: Any = when (entry.optString("type")) {
                        "boolean" -> entry.getBoolean("value")
                        "int" -> entry.getInt("value")
                        "long" -> entry.getLong("value")
                        "float" -> entry.getDouble("value").toFloat()
                        "string" -> entry.getString("value")
                        else -> return@forEach
                    }
                    settings[key] = value
                }
            }
            BackupData(
                createdAt = root.optString("created"),
                app = root.optString("app"),
                prints = prints,
                liked = strings(root.optJSONArray("liked")).toSet(),
                history = strings(root.optJSONArray("history")),
                playlists = playlists,
                stats = if (root.has("stats")) root.getString("stats") else null,
                years = if (root.has("years")) root.getString("years") else null,
                trackTime = if (root.has("trackTime")) root.getString("trackTime") else null,
                bookmarks = if (root.has("bookmarks")) root.getString("bookmarks") else null,
                edits = if (root.has("edits")) root.getString("edits") else null,
                settings = settings,
            )
        }
    } catch (_: Exception) {
        null
    }

    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }
    }

    /**
     * Where each backed-up key lives in [library] now. A key that still
     * exists and still names the same song stays; otherwise the song is
     * found by title, artist and album, then by title and artist (closest
     * length wins). Keys that match nothing map to themselves, so they
     * come back to life if the song is added later.
     */
    fun remap(prints: Map<String, TrackPrint>, library: Map<String, TrackPrint>): Map<String, String> {
        val full = HashMap<String, MutableList<Pair<String, TrackPrint>>>()
        val loose = HashMap<String, MutableList<Pair<String, TrackPrint>>>()
        library.forEach { (key, p) ->
            full.getOrPut(fullKey(p)) { mutableListOf() } += key to p
            loose.getOrPut(looseKey(p)) { mutableListOf() } += key to p
        }
        return prints.mapValues { (key, p) ->
            val here = library[key]
            when {
                here != null && norm(here.title) == norm(p.title) -> key
                else -> (full[fullKey(p)] ?: loose[looseKey(p)])
                    ?.minByOrNull { kotlin.math.abs(it.second.durationMs - p.durationMs) }
                    ?.first
                    ?: key
            }
        }
    }

    private fun fullKey(p: TrackPrint) = "${norm(p.title)}\u0000${norm(p.artist)}\u0000${norm(p.album)}"
    private fun looseKey(p: TrackPrint) = "${norm(p.title)}\u0000${norm(p.artist)}"
    private fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
}
