package com.sonora.nowplaying

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/**
 * LRCLIB (lrclib.net): a free, open lyrics database with time-synced
 * lyrics and no account. Only artist, title, album and length are sent.
 * Parsing is pure; [fetch] does the network and throws [IOException]
 * when the lookup itself failed (no connection, server trouble), so a
 * failure is never mistaken for "this song has no lyrics".
 */
object LrcLib {
    private const val HOST = "https://lrclib.net"

    /** Seconds a search result's length may differ and still be this song. */
    private const val LENGTH_SLACK_S = 4

    sealed interface Answer {
        /** LRC text when [synced], else plain lines. */
        data class Found(val text: String, val synced: Boolean) : Answer
        data object Instrumental : Answer
        data object Missing : Answer
    }

    var userAgent = "Spindle (Android music player)"

    fun getUrl(artist: String, title: String, album: String, durationS: Int): String =
        "$HOST/api/get?artist_name=${enc(artist)}&track_name=${enc(title)}&album_name=${enc(album)}&duration=$durationS"

    fun searchUrl(artist: String, title: String): String =
        "$HOST/api/search?artist_name=${enc(artist)}&track_name=${enc(title)}"

    /** One record from /api/get (or a search hit). */
    fun parseRecord(json: JSONObject): Answer {
        if (json.optBoolean("instrumental", false)) return Answer.Instrumental
        val synced = json.optString("syncedLyrics").takeIf { !json.isNull("syncedLyrics") }?.trim().orEmpty()
        if (synced.isNotEmpty()) return Answer.Found(synced, synced = true)
        val plain = json.optString("plainLyrics").takeIf { !json.isNull("plainLyrics") }?.trim().orEmpty()
        if (plain.isNotEmpty()) return Answer.Found(plain, synced = false)
        return Answer.Missing
    }

    /**
     * Best search hit: lengths within [LENGTH_SLACK_S] only (when known),
     * synced before plain, the closest length first.
     */
    fun pickFromSearch(json: JSONArray, durationS: Int?): Answer {
        val hits = (0 until json.length()).mapNotNull { json.optJSONObject(it) }
            .filter { durationS == null || !it.has("duration") || abs(it.optDouble("duration") - durationS) <= LENGTH_SLACK_S }
            .map { it to parseRecord(it) }
            .filter { it.second != Answer.Missing }
        val best = hits.minWithOrNull(
            compareBy<Pair<JSONObject, Answer>> {
                when (val a = it.second) {
                    is Answer.Found -> if (a.synced) 0 else 1
                    else -> 2
                }
            }.thenBy { if (durationS == null) 0.0 else abs(it.first.optDouble("duration") - durationS) },
        )
        return best?.second ?: Answer.Missing
    }

    /** Title without "(Remastered 2011)", "[Live]", "- Single Version" and the like. */
    fun plainTitle(title: String): String = title
        // Only brackets after the title: "(-) Ions" keeps its own.
        .replace(Regex("(?<=\\S)\\s*[(\\[][^)\\]]*[)\\]]"), "")
        .replace(Regex("\\s+-\\s+(\\d{4}\\s+)?(remaster(ed)?|single|radio|album|mono|stereo|live|edit|version|mix)\\b.*$", RegexOption.IGNORE_CASE), "")
        .trim()
        .ifEmpty { title }

    /** Exact lookup first, then a search; both titles tried. Network work: call off the main thread. */
    @Throws(IOException::class)
    fun fetch(artist: String, title: String, album: String?, durationMs: Long): Answer = try {
        lookUp(artist, title, album, durationMs)
    } catch (e: org.json.JSONException) {
        throw IOException(e)
    }

    private fun lookUp(artist: String, title: String, album: String?, durationMs: Long): Answer {
        val seconds = if (durationMs > 0L) ((durationMs + 500L) / 1000L).toInt() else null
        if (seconds != null && !album.isNullOrBlank()) {
            get(getUrl(artist, title, album, seconds))?.let { body ->
                val answer = parseRecord(JSONObject(body))
                if (answer != Answer.Missing) return answer
            }
        }
        val titles = listOf(title, plainTitle(title)).distinct()
        for (t in titles) {
            val body = get(searchUrl(artist, t)) ?: continue
            val answer = pickFromSearch(JSONArray(body), seconds)
            if (answer != Answer.Missing) return answer
        }
        return Answer.Missing
    }

    /** Body on 200, null on 404; anything else is a failed lookup. */
    private fun get(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept", "application/json")
            return when (val code = connection.responseCode) {
                200 -> connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                404 -> null
                else -> throw IOException("LRCLIB answered $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
}
