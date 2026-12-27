package com.sonora.nowplaying

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/** What a rule looks at. [kind] decides which operators and values make sense. */
enum class SmartField(val kind: Kind) {
    ARTIST(Kind.TEXT), ALBUM(Kind.TEXT), TITLE(Kind.TEXT), FOLDER(Kind.TEXT),
    YEAR(Kind.NUMBER), PLAYS(Kind.NUMBER), MINUTES_HEARD(Kind.NUMBER), LENGTH_MINUTES(Kind.NUMBER),
    ADDED_DAYS(Kind.NUMBER), LAST_PLAYED_DAYS(Kind.NUMBER),
    LIKED(Kind.FLAG);

    enum class Kind { TEXT, NUMBER, FLAG }
}

enum class SmartOp(val kind: SmartField.Kind) {
    CONTAINS(SmartField.Kind.TEXT), IS(SmartField.Kind.TEXT), NOT_CONTAINS(SmartField.Kind.TEXT),
    AT_LEAST(SmartField.Kind.NUMBER), AT_MOST(SmartField.Kind.NUMBER),
    YES(SmartField.Kind.FLAG), NO(SmartField.Kind.FLAG);

    companion object {
        fun forField(field: SmartField) = entries.filter { it.kind == field.kind }
    }
}

data class SmartRule(val field: SmartField, val op: SmartOp, val value: String = "")

enum class SmartSort { RANDOM, MOST_PLAYED, LEAST_PLAYED, MOST_HEARD, NEWEST_ADDED, LONGEST_UNPLAYED, TITLE, ARTIST, YEAR }

/** A playlist that fills itself: songs matching [rules] (all or any), sorted, up to [limit] (0 = all). */
data class SmartPlaylist(
    val id: String,
    val name: String,
    val rules: List<SmartRule>,
    val matchAll: Boolean = true,
    val sort: SmartSort = SmartSort.RANDOM,
    val limit: Int = 0,
)

/** What the rules can read about the listener, beyond the songs themselves. */
data class SmartFacts(
    val plays: Map<String, Int>,
    val heardMs: Map<String, Long>,
    val lastDay: Map<String, String>,
    val liked: Set<String>,
    val today: LocalDate,
    /** Seconds since epoch, for "added in the last N days". */
    val nowSeconds: Long,
) {
    companion object {
        fun current() = SmartFacts(
            plays = ListeningStats.trackPlays,
            heardMs = ListeningStats.trackMs,
            lastDay = ListeningStats.trackLastDay,
            liked = LikedStore.liked,
            today = LocalDate.now(),
            nowSeconds = System.currentTimeMillis() / 1000L,
        )
    }
}

/** Rule evaluation; pure. */
object SmartRules {
    const val NEVER = Int.MAX_VALUE

    fun songs(playlist: SmartPlaylist, library: List<LikedEntry>, facts: SmartFacts, seed: Long = 0L): List<LikedEntry> {
        val rules = playlist.rules.filter { valid(it) }
        val matched = library.filter { entry ->
            val key = LikedStore.keyFor(entry.album, entry.trackIndex)
            when {
                rules.isEmpty() -> true
                playlist.matchAll -> rules.all { matches(it, entry, key, facts) }
                else -> rules.any { matches(it, entry, key, facts) }
            }
        }
        val key = { e: LikedEntry -> LikedStore.keyFor(e.album, e.trackIndex) }
        val sorted = when (playlist.sort) {
            SmartSort.RANDOM -> matched.shuffled(kotlin.random.Random(seed))
            SmartSort.MOST_PLAYED -> matched.sortedByDescending { facts.plays[key(it)] ?: 0 }
            SmartSort.LEAST_PLAYED -> matched.sortedBy { facts.plays[key(it)] ?: 0 }
            SmartSort.MOST_HEARD -> matched.sortedByDescending { facts.heardMs[key(it)] ?: 0L }
            SmartSort.NEWEST_ADDED -> matched.sortedByDescending { it.album.addedAt }
            SmartSort.LONGEST_UNPLAYED -> matched.sortedByDescending { daysSincePlayed(key(it), facts) }
            SmartSort.TITLE -> matched.sortedBy { title(it).lowercase() }
            SmartSort.ARTIST -> matched.sortedWith(compareBy({ artist(it).lowercase() }, { it.album.title.lowercase() }, { it.trackIndex }))
            SmartSort.YEAR -> matched.sortedByDescending { it.album.year }
        }
        return if (playlist.limit > 0) sorted.take(playlist.limit) else sorted
    }

    fun valid(rule: SmartRule): Boolean = rule.op.kind == rule.field.kind && when (rule.field.kind) {
        SmartField.Kind.TEXT -> rule.value.isNotBlank()
        SmartField.Kind.NUMBER -> rule.value.trim().toIntOrNull() != null
        SmartField.Kind.FLAG -> true
    }

    private fun title(e: LikedEntry) = e.album.tracks[e.trackIndex].title
    private fun artist(e: LikedEntry) = e.album.tracks[e.trackIndex].artist ?: e.album.artist

    /** Days since the last real play; [NEVER] when never played. */
    fun daysSincePlayed(key: String, facts: SmartFacts): Int {
        val day = facts.lastDay[key] ?: return NEVER
        return runCatching { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(day), facts.today).toInt() }
            .getOrDefault(NEVER)
    }

    fun matches(rule: SmartRule, entry: LikedEntry, key: String, facts: SmartFacts): Boolean {
        val track = entry.album.tracks[entry.trackIndex]
        return when (rule.field.kind) {
            SmartField.Kind.TEXT -> {
                val have = when (rule.field) {
                    SmartField.ARTIST -> artist(entry)
                    SmartField.ALBUM -> entry.album.title
                    SmartField.TITLE -> track.title
                    else -> track.folder.orEmpty()
                }.lowercase()
                val want = rule.value.trim().lowercase()
                when (rule.op) {
                    SmartOp.IS -> have == want
                    SmartOp.NOT_CONTAINS -> want !in have
                    else -> want in have
                }
            }
            SmartField.Kind.NUMBER -> {
                val n = rule.value.trim().toIntOrNull() ?: return false
                val have: Long = when (rule.field) {
                    SmartField.YEAR -> entry.album.year.toLong().takeIf { it > 0 } ?: return false
                    SmartField.PLAYS -> (facts.plays[key] ?: 0).toLong()
                    SmartField.MINUTES_HEARD -> (facts.heardMs[key] ?: 0L) / 60_000L
                    SmartField.LENGTH_MINUTES -> track.durationMs / 60_000L
                    SmartField.ADDED_DAYS -> {
                        if (entry.album.addedAt <= 0L) return false
                        (facts.nowSeconds - entry.album.addedAt) / 86_400L
                    }
                    else -> daysSincePlayed(key, facts).toLong()
                }
                if (rule.op == SmartOp.AT_MOST) have <= n else have >= n
            }
            SmartField.Kind.FLAG -> {
                val liked = key in facts.liked
                if (rule.op == SmartOp.NO) !liked else liked
            }
        }
    }
}

/** Smart playlists, saved on the phone (a settings value, so backups carry them). */
object SmartPlaylistsStore {
    var lists by mutableStateOf<List<SmartPlaylist>>(emptyList())
        private set

    fun replace(all: List<SmartPlaylist>) {
        lists = all.distinctBy { it.id }
    }

    fun save(playlist: SmartPlaylist) {
        lists = if (lists.any { it.id == playlist.id }) lists.map { if (it.id == playlist.id) playlist else it } else lists + playlist
    }

    fun delete(id: String) {
        lists = lists.filterNot { it.id == id }
    }

    fun newId(): String = UUID.randomUUID().toString()

    fun encode(all: List<SmartPlaylist> = lists): String = JSONArray().apply {
        all.forEach { p ->
            put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("all", p.matchAll)
                    .put("sort", p.sort.name)
                    .put("limit", p.limit)
                    .put("rules", JSONArray().apply {
                        p.rules.forEach { r -> put(JSONObject().put("f", r.field.name).put("o", r.op.name).put("v", r.value)) }
                    }),
            )
        }
    }.toString()

    /** Unknown fields or operators drop that rule, not the playlist; broken text gives none. */
    fun decode(raw: String?): List<SmartPlaylist> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                val rules = o.optJSONArray("rules")?.let { rs ->
                    (0 until rs.length()).mapNotNull { j ->
                        val r = rs.optJSONObject(j) ?: return@mapNotNull null
                        val field = runCatching { SmartField.valueOf(r.optString("f")) }.getOrNull() ?: return@mapNotNull null
                        val op = runCatching { SmartOp.valueOf(r.optString("o")) }.getOrNull() ?: return@mapNotNull null
                        SmartRule(field, op, r.optString("v"))
                    }
                }.orEmpty()
                SmartPlaylist(
                    id = id,
                    name = o.optString("name"),
                    rules = rules,
                    matchAll = o.optBoolean("all", true),
                    sort = runCatching { SmartSort.valueOf(o.optString("sort")) }.getOrDefault(SmartSort.RANDOM),
                    limit = o.optInt("limit", 0).coerceAtLeast(0),
                )
            }
        }.getOrDefault(emptyList())
    }

    /** Starters offered when there are none yet; names come from the caller (translated). */
    fun starters(names: Starters): List<SmartPlaylist> = listOf(
        SmartPlaylist(newId(), names.mostPlayed, listOf(SmartRule(SmartField.PLAYS, SmartOp.AT_LEAST, "3")), sort = SmartSort.MOST_PLAYED, limit = 50),
        SmartPlaylist(newId(), names.neverPlayed, listOf(SmartRule(SmartField.PLAYS, SmartOp.AT_MOST, "0")), sort = SmartSort.RANDOM, limit = 100),
        SmartPlaylist(newId(), names.recentlyAdded, listOf(SmartRule(SmartField.ADDED_DAYS, SmartOp.AT_MOST, "30")), sort = SmartSort.NEWEST_ADDED),
        SmartPlaylist(
            newId(), names.forgotten,
            listOf(SmartRule(SmartField.LIKED, SmartOp.YES), SmartRule(SmartField.LAST_PLAYED_DAYS, SmartOp.AT_LEAST, "60")),
            sort = SmartSort.LONGEST_UNPLAYED,
        ),
    )

    data class Starters(val mostPlayed: String, val neverPlayed: String, val recentlyAdded: String, val forgotten: String)
}

/** Queue ids for smart playlists, rebuilt from the rules after process death. */
object SmartQueues {
    fun id(playlistId: String) = "queue/smart/$playlistId"

    fun rebuild(id: String, library: List<LikedEntry>): List<LikedEntry>? {
        val pid = id.removePrefix("queue/smart/")
        val playlist = SmartPlaylistsStore.lists.firstOrNull { it.id == pid } ?: return null
        return SmartRules.songs(playlist, library, SmartFacts.current(), seed = pid.hashCode().toLong())
            .takeIf { it.isNotEmpty() }
    }
}
