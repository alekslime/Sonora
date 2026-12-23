package com.sonora.nowplaying

import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Random access to a file's bytes, so tags at the end (MP4) are cheap. */
interface ByteSource {
    val size: Long
    /** Up to [length] bytes from [position]; shorter at the end. */
    fun read(position: Long, length: Int): ByteArray
}

class ArraySource(private val bytes: ByteArray) : ByteSource {
    override val size: Long get() = bytes.size.toLong()
    override fun read(position: Long, length: Int): ByteArray {
        if (position >= bytes.size) return ByteArray(0)
        val end = minOf(bytes.size.toLong(), position + length).toInt()
        return bytes.copyOfRange(position.toInt(), end)
    }
}

class ChannelSource(private val channel: FileChannel) : ByteSource {
    override val size: Long get() = channel.size()
    override fun read(position: Long, length: Int): ByteArray {
        if (position >= size) return ByteArray(0)
        val n = minOf(length.toLong(), size - position).toInt()
        val buf = ByteBuffer.allocate(n)
        var at = position
        while (buf.hasRemaining()) {
            val got = channel.read(buf, at)
            if (got <= 0) break
            at += got
        }
        return buf.array().copyOf(buf.position())
    }
}

/**
 * Lyrics stored inside the audio file's own tags:
 *  - MP3 (ID3v2.2–2.4): SYLT (synced, millisecond stamps) or USLT
 *  - FLAC, Ogg Vorbis, Opus: SYNCEDLYRICS / LYRICS / UNSYNCEDLYRICS comments
 *  - MP4/M4A: the ©lyr atom
 * USLT and comment text often holds a whole LRC file, so it goes through
 * [LrcParser] and comes back synced when it has time stamps.
 */
object EmbeddedLyrics {
    /** Tags past this size are skipped rather than read into memory. */
    private const val MAX_TAG = 8 * 1024 * 1024

    fun read(src: ByteSource): Lyrics? = runCatching {
        val head = src.read(0, 12)
        when {
            head.startsWith("ID3") -> readId3(src)
            head.startsWith("fLaC") -> readFlac(src, 0)
            head.startsWith("OggS") -> readOgg(src)
            head.size >= 8 && String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> readMp4(src)
            else -> null
        }
    }.getOrNull()

    private fun ByteArray.startsWith(tag: String): Boolean =
        size >= tag.length && tag.indices.all { this[it] == tag[it].code.toByte() }

    // ---- ID3v2 -------------------------------------------------------

    private fun syncSafe(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0x7F shl 21) or (b[at + 1].toInt() and 0x7F shl 14) or
            (b[at + 2].toInt() and 0x7F shl 7) or (b[at + 3].toInt() and 0x7F)

    private fun int32(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF shl 24) or (b[at + 1].toInt() and 0xFF shl 16) or
            (b[at + 2].toInt() and 0xFF shl 8) or (b[at + 3].toInt() and 0xFF)

    private fun int24(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF shl 16) or (b[at + 1].toInt() and 0xFF shl 8) or (b[at + 2].toInt() and 0xFF)

    /** Undo ID3 unsynchronisation: every FF 00 becomes FF. */
    private fun deUnsync(b: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(b.size)
        var i = 0
        while (i < b.size) {
            out.write(b[i].toInt())
            if (b[i] == 0xFF.toByte() && i + 1 < b.size && b[i + 1] == 0.toByte()) i++
            i++
        }
        return out.toByteArray()
    }

    private fun readId3(src: ByteSource): Lyrics? {
        val header = src.read(0, 10)
        val major = header[3].toInt()
        val flags = header[5].toInt()
        val size = syncSafe(header, 6)
        if (size <= 0 || size > MAX_TAG) return null
        var body = src.read(10, size)
        if (major < 4 && flags and 0x80 != 0) body = deUnsync(body)
        var pos = 0
        if (flags and 0x40 != 0) {
            pos = if (major >= 4) syncSafe(body, 0) else int32(body, 0) + 4
        }
        var unsynced: Lyrics? = null
        val idLen = if (major == 2) 3 else 4
        val headLen = if (major == 2) 6 else 10
        while (pos + headLen <= body.size) {
            val id = String(body, pos, idLen, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break
            val frameSize = when (major) {
                2 -> int24(body, pos + 3)
                3 -> int32(body, pos + 4)
                else -> syncSafe(body, pos + 4)
            }
            if (frameSize <= 0 || pos + headLen + frameSize > body.size) break
            var data = body.copyOfRange(pos + headLen, pos + headLen + frameSize)
            if (major >= 4) {
                val fmt = body[pos + 9].toInt()
                if (fmt and 0x0C != 0) { // compressed or encrypted: skip
                    pos += headLen + frameSize
                    continue
                }
                if (fmt and 0x01 != 0 && data.size > 4) data = data.copyOfRange(4, data.size)
                if (fmt and 0x02 != 0) data = deUnsync(data)
            }
            when (id) {
                "SYLT", "SLT" -> parseSylt(data)?.let { return it }
                "USLT", "ULT" -> if (unsynced == null) unsynced = parseUslt(data)
            }
            pos += headLen + frameSize
        }
        if (unsynced != null) return unsynced
        // FLAC files sometimes carry an ID3 tag in front of the real header.
        val after = 10L + size
        if (src.read(after, 4).startsWith("fLaC")) return readFlac(src, after)
        return null
    }

    private fun charsetOf(enc: Int) = when (enc) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    /** Index just past the string terminator that starts at [from]. */
    private fun skipString(b: ByteArray, from: Int, enc: Int): Pair<Int, Int> {
        if (enc == 1 || enc == 2) {
            var i = from
            while (i + 1 < b.size) {
                if (b[i] == 0.toByte() && b[i + 1] == 0.toByte()) return i to i + 2
                i += 2
            }
            return b.size to b.size
        }
        var i = from
        while (i < b.size) {
            if (b[i] == 0.toByte()) return i to i + 1
            i++
        }
        return b.size to b.size
    }

    private fun parseUslt(d: ByteArray): Lyrics? {
        if (d.size < 5) return null
        val enc = d[0].toInt()
        val (_, textStart) = skipString(d, 4, enc)
        if (textStart >= d.size) return null
        val text = String(d, textStart, d.size - textStart, charsetOf(enc)).trimEnd('\u0000')
        return LrcParser.parse(text, source = "tags")
    }

    private fun parseSylt(d: ByteArray): Lyrics? {
        if (d.size < 7) return null
        val enc = d[0].toInt()
        val format = d[4].toInt()
        if (format != 2) return null // MPEG-frame stamps can't map to time here
        var (_, pos) = skipString(d, 6, enc)
        val lines = ArrayList<LyricLine>()
        while (pos < d.size) {
            val (end, next) = skipString(d, pos, enc)
            if (next + 4 > d.size) break
            val text = String(d, pos, end - pos, charsetOf(enc))
                .trimStart('\n', '\r', '\uFEFF')
                .trim()
            lines += LyricLine(int32(d, next), text)
            pos = next + 4
        }
        val clean = lines.sortedBy { it.startMs }.dropWhile { it.text.isBlank() }
        return if (clean.isEmpty()) null else Lyrics(clean, synced = true, source = "tags")
    }

    // ---- Vorbis comments (FLAC, Ogg) -----------------------------------

    private fun le32(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF) or (b[at + 1].toInt() and 0xFF shl 8) or
            (b[at + 2].toInt() and 0xFF shl 16) or (b[at + 3].toInt() and 0xFF shl 24)

    /** Parses a comment block starting at the vendor length. */
    private fun vorbisComments(b: ByteArray, start: Int): Lyrics? {
        var pos = start
        val vendor = le32(b, pos)
        pos += 4 + vendor
        if (pos + 4 > b.size) return null
        val count = le32(b, pos)
        pos += 4
        val found = HashMap<String, String>()
        repeat(count.coerceIn(0, 10_000)) {
            if (pos + 4 > b.size) return@repeat
            val len = le32(b, pos)
            pos += 4
            if (len < 0 || pos + len > b.size) return@repeat
            val entry = String(b, pos, len, Charsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) found[entry.substring(0, eq).uppercase()] = entry.substring(eq + 1)
        }
        val candidates = listOf("SYNCEDLYRICS", "LYRICS_SYNCED", "LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS")
        var plain: Lyrics? = null
        for (key in candidates) {
            val parsed = found[key]?.let { LrcParser.parse(it, source = "tags") } ?: continue
            if (parsed.synced) return parsed
            if (plain == null) plain = parsed
        }
        return plain
    }

    private fun readFlac(src: ByteSource, start: Long): Lyrics? {
        var pos = start + 4
        while (pos < src.size) {
            val h = src.read(pos, 4)
            if (h.size < 4) return null
            val last = h[0].toInt() and 0x80 != 0
            val type = h[0].toInt() and 0x7F
            val len = int24(h, 1)
            if (type == 4) {
                if (len > MAX_TAG) return null
                return vorbisComments(src.read(pos + 4, len), 0)
            }
            if (last) return null
            pos += 4 + len
        }
        return null
    }

    private fun readOgg(src: ByteSource): Lyrics? {
        // Join the payloads of the first pages; the comment packet follows
        // the identification packet and usually ends within them.
        val payload = java.io.ByteArrayOutputStream()
        var pos = 0L
        var pages = 0
        while (pos < src.size && pages < 64 && payload.size() < MAX_TAG) {
            val h = src.read(pos, 27)
            if (h.size < 27 || !h.startsWith("OggS")) break
            val segs = h[26].toInt() and 0xFF
            val table = src.read(pos + 27, segs)
            val bodyLen = table.sumOf { it.toInt() and 0xFF }
            payload.write(src.read(pos + 27 + segs, bodyLen))
            pos += 27 + segs + bodyLen
            pages++
        }
        val b = payload.toByteArray()
        val vorbis = indexOf(b, byteArrayOf(3) + "vorbis".toByteArray())
        if (vorbis >= 0) return vorbisComments(b, vorbis + 7)
        val opus = indexOf(b, "OpusTags".toByteArray())
        if (opus >= 0) return vorbisComments(b, opus + 8)
        return null
    }

    private fun indexOf(b: ByteArray, pat: ByteArray): Int {
        outer@ for (i in 0..b.size - pat.size) {
            for (j in pat.indices) if (b[i + j] != pat[j]) continue@outer
            return i
        }
        return -1
    }

    // ---- MP4 -----------------------------------------------------------

    private val LYR = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())

    private fun readMp4(src: ByteSource): Lyrics? {
        val moov = findAtom(src, 0, src.size, "moov") ?: return null
        val udta = findAtom(src, moov.first, moov.second, "udta") ?: return null
        val meta = findAtom(src, udta.first, udta.second, "meta") ?: return null
        // meta is a full box: version and flags come first.
        val ilst = findAtom(src, meta.first + 4, meta.second, "ilst") ?: return null
        val lyr = findAtom(src, ilst.first, ilst.second, null, LYR) ?: return null
        val data = findAtom(src, lyr.first, lyr.second, "data") ?: return null
        val len = (data.second - data.first - 8).toInt()
        if (len <= 0 || len > MAX_TAG) return null
        val text = String(src.read(data.first + 8, len), Charsets.UTF_8)
        return LrcParser.parse(text, source = "tags")
    }

    /** Content range (start, end) of the first child atom named [type]. */
    private fun findAtom(src: ByteSource, from: Long, to: Long, type: String?, raw: ByteArray? = null): Pair<Long, Long>? {
        var pos = from
        while (pos + 8 <= to) {
            val h = src.read(pos, 16)
            if (h.size < 8) return null
            var size = int32(h, 0).toLong() and 0xFFFFFFFFL
            var header = 8L
            if (size == 1L && h.size >= 16) {
                size = ByteBuffer.wrap(h, 8, 8).long
                header = 16L
            } else if (size == 0L) {
                size = to - pos
            }
            if (size < header) return null
            val matches = if (raw != null) {
                (0 until 4).all { h[4 + it] == raw[it] }
            } else {
                String(h, 4, 4, Charsets.ISO_8859_1) == type
            }
            if (matches) return (pos + header) to minOf(pos + size, to)
            pos += size
        }
        return null
    }
}
