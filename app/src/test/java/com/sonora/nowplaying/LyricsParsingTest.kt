package com.sonora.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class LyricsParsingTest {

    // ---- LRC -----------------------------------------------------------

    @Test
    fun parsesStampsFractionsAndSorts() {
        val lrc = """
            [ti:Song]
            [ar:Someone]
            [00:12.50]Second
            [00:01.5]First
            [01:02.345]Third
        """.trimIndent()
        val lyrics = LrcParser.parse(lrc)!!
        assertTrue(lyrics.synced)
        assertEquals(listOf(1500, 12500, 62345), lyrics.lines.map { it.startMs })
        assertEquals(listOf("First", "Second", "Third"), lyrics.lines.map { it.text })
    }

    @Test
    fun repeatsLinesWithSeveralStamps() {
        val lyrics = LrcParser.parse("[00:10.00][00:40.00]Chorus\n[00:20.00]Verse")!!
        assertEquals(listOf(10000 to "Chorus", 20000 to "Verse", 40000 to "Chorus"), lyrics.lines.map { it.startMs to it.text })
    }

    @Test
    fun appliesOffsetAndDropsWordStamps() {
        val lyrics = LrcParser.parse("[offset:+500]\n[00:02.00]<00:02.00>Hello <00:02.50>world")!!
        assertEquals(1500, lyrics.lines.single().startMs)
        assertEquals("Hello world", lyrics.lines.single().text)
    }

    @Test
    fun keepsInnerBlankLinesAsBreaksButTrimsEnds() {
        val lyrics = LrcParser.parse("[00:00.00]\n[00:01.00]One\n[00:05.00]\n[00:09.00]Two\n[00:12.00]")!!
        assertEquals(listOf("One", "", "Two"), lyrics.lines.map { it.text })
    }

    @Test
    fun plainTextIsUnsynced() {
        val lyrics = LrcParser.parse("\uFEFFFirst line\r\nSecond line\r\n")!!
        assertFalse(lyrics.synced)
        assertEquals(listOf("First line", "Second line"), lyrics.lines.map { it.text })
    }

    @Test
    fun emptyOrTagsOnlyIsNull() {
        assertNull(LrcParser.parse(""))
        assertNull(LrcParser.parse("[ar:Someone]\n[ti:Song]\n"))
    }

    // ---- ID3 -----------------------------------------------------------

    private fun syncSafe(n: Int) = byteArrayOf(
        (n shr 21 and 0x7F).toByte(), (n shr 14 and 0x7F).toByte(), (n shr 7 and 0x7F).toByte(), (n and 0x7F).toByte(),
    )

    private fun be32(n: Int) = byteArrayOf((n shr 24).toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte())

    private fun id3(major: Int, vararg frames: Pair<String, ByteArray>): ByteArray {
        val body = ByteArrayOutputStream()
        frames.forEach { (id, data) ->
            body.write(id.toByteArray())
            body.write(if (major >= 4) syncSafe(data.size) else be32(data.size))
            body.write(byteArrayOf(0, 0))
            body.write(data)
        }
        val b = body.toByteArray()
        return "ID3".toByteArray() + byteArrayOf(major.toByte(), 0, 0) + syncSafe(b.size) + b + ByteArray(64)
    }

    @Test
    fun readsUsltWithLrcInside() {
        val text = "[00:03.00]Hi there\n[00:06.00]Bye"
        val uslt = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + text.toByteArray()
        val lyrics = EmbeddedLyrics.read(ArraySource(id3(4, "TIT2" to byteArrayOf(3, 65), "USLT" to uslt)))!!
        assertTrue(lyrics.synced)
        assertEquals(listOf(3000, 6000), lyrics.lines.map { it.startMs })
    }

    @Test
    fun readsUtf16Uslt() {
        val desc = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0, 0)
        val text = "Plain words".toByteArray(Charsets.UTF_16)
        val uslt = byteArrayOf(1) + "eng".toByteArray() + desc + text
        val lyrics = EmbeddedLyrics.read(ArraySource(id3(3, "USLT" to uslt)))!!
        assertFalse(lyrics.synced)
        assertEquals("Plain words", lyrics.lines.single().text)
    }

    @Test
    fun prefersSyltWithMillisecondStamps() {
        val sylt = ByteArrayOutputStream().apply {
            write(byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(2, 1) + byteArrayOf(0))
            write("Line one".toByteArray() + byteArrayOf(0) + be32(1200))
            write("Line two".toByteArray() + byteArrayOf(0) + be32(4800))
        }.toByteArray()
        val uslt = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + "unsynced".toByteArray()
        val lyrics = EmbeddedLyrics.read(ArraySource(id3(4, "USLT" to uslt, "SYLT" to sylt)))!!
        assertTrue(lyrics.synced)
        assertEquals(listOf(1200 to "Line one", 4800 to "Line two"), lyrics.lines.map { it.startMs to it.text })
    }

    // ---- FLAC / Ogg ------------------------------------------------------

    private fun le32(n: Int) = byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())

    private fun comments(vararg entries: String): ByteArray {
        val out = ByteArrayOutputStream()
        val vendor = "test".toByteArray()
        out.write(le32(vendor.size)); out.write(vendor)
        out.write(le32(entries.size))
        entries.forEach { val e = it.toByteArray(); out.write(le32(e.size)); out.write(e) }
        return out.toByteArray()
    }

    @Test
    fun readsFlacVorbisCommentPreferringSynced() {
        val streamInfo = byteArrayOf(0x00, 0, 0, 34) + ByteArray(34)
        val block = comments("TITLE=x", "LYRICS=plain only", "SYNCEDLYRICS=[00:01.00]Timed")
        val header = byteArrayOf(0x84.toByte(), 0, (block.size shr 8).toByte(), block.size.toByte())
        val file = "fLaC".toByteArray() + streamInfo + header + block
        val lyrics = EmbeddedLyrics.read(ArraySource(file))!!
        assertTrue(lyrics.synced)
        assertEquals("Timed", lyrics.lines.single().text)
    }

    @Test
    fun readsOpusTags() {
        val packet = "OpusTags".toByteArray() + comments("LYRICS=Just words")
        val head = "OggS".toByteArray() + ByteArray(22) + byteArrayOf(1) + byteArrayOf(packet.size.toByte()) + packet
        val lyrics = EmbeddedLyrics.read(ArraySource(head))
        assertNotNull(lyrics)
        assertEquals("Just words", lyrics!!.lines.single().text)
    }

    // ---- MP4 -----------------------------------------------------------

    private fun atom(type: ByteArray, body: ByteArray) = be32(8 + body.size) + type + body
    private fun atom(type: String, body: ByteArray) = atom(type.toByteArray(Charsets.ISO_8859_1), body)

    @Test
    fun readsMp4LyrAtom() {
        val data = atom("data", be32(1) + be32(0) + "[00:02.00]From mp4".toByteArray())
        val lyr = atom(byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte()), data)
        val ilst = atom("ilst", atom("\u00A9nam", atom("data", be32(1) + be32(0) + "T".toByteArray())) + lyr)
        val meta = atom("meta", be32(0) + atom("hdlr", ByteArray(25)) + ilst)
        val moov = atom("moov", atom("mvhd", ByteArray(100)) + atom("udta", meta))
        val file = atom("ftyp", "M4A ".toByteArray() + ByteArray(8)) + atom("mdat", ByteArray(300)) + moov
        val lyrics = EmbeddedLyrics.read(ArraySource(file))!!
        assertEquals(2000 to "From mp4", lyrics.lines.single().let { it.startMs to it.text })
    }

    @Test
    fun unknownOrBrokenFilesGiveNull() {
        assertNull(EmbeddedLyrics.read(ArraySource(ByteArray(0))))
        assertNull(EmbeddedLyrics.read(ArraySource("RIFF....WAVE".toByteArray())))
        assertNull(EmbeddedLyrics.read(ArraySource("ID3".toByteArray() + byteArrayOf(4, 0, 0, 0x7F, 0x7F, 0x7F, 0x7F))))
    }

    // ---- Matching and sleep fade -----------------------------------------

    @Test
    fun normalizeIgnoresCaseAndPunctuation() {
        assertEquals(LyricsStore.normalize("Green Day - 21 Guns"), LyricsStore.normalize("green day – 21  guns!"))
    }

    @Test
    fun sleepFadeIsFullThenEasesToSilence() {
        assertEquals(1f, SleepTimer.fadeGain(90_000L, 60_000L))
        assertEquals(0.25f, SleepTimer.fadeGain(30_000L, 60_000L), 0.001f)
        assertEquals(0f, SleepTimer.fadeGain(0L, 60_000L))
    }
}
