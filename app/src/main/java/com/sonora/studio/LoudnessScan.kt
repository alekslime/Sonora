package com.sonora.studio

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.BatteryManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import com.sonora.data.LibraryHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import java.io.File
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/**
 * Volume levelling for songs without ReplayGain tags: Spindle measures
 * them itself, once, and keeps the result in files/loudness.tsv. The song
 * about to play is measured first; the rest of the library while the
 * phone charges (in the car, typically). Only while levelling is on.
 */
object LoudnessScan {
    private const val FILE = "loudness.tsv"
    private const val MAX_SECONDS = 20 * 60
    private const val DECODE_TIMEOUT_US = 10_000L
    private const val IDLE_CHECK_MS = 60_000L
    private const val BETWEEN_SONGS_MS = 250L

    private val measured = ConcurrentHashMap<String, MeasuredLoudness>()

    /** Songs that cannot be decoded: not retried this run. */
    private val failed: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val urgent = Channel<String>(Channel.UNLIMITED)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var started = false
    private lateinit var app: Context

    /** Measured songs, for the Studio line. */
    var count by mutableIntStateOf(0)
        private set

    fun start(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        scope.launch {
            runCatching { measured.putAll(Loudness.decode(File(app.filesDir, FILE).readText())) }
            count = measured.size
            loop()
        }
    }

    /** Tags for an untagged song, if it has been measured. */
    fun tagsFor(uri: String): ReplayGainTags? {
        val song = measured[uri] ?: return null
        val album = albumOf(uri)?.tracks?.map { t -> t.uri?.let { measured[it] } ?: return Loudness.tags(song, null) }
        return Loudness.tags(song, album)
    }

    /** Measure this song soon (it is about to play). */
    fun request(uri: String) {
        if (!started || measured.containsKey(uri) || uri in failed) return
        urgent.trySend(uri)
    }

    private fun levelling() = AudioStudioStore.config.replayGain != ReplayGainMode.OFF

    private suspend fun loop() {
        while (true) {
            val next = urgent.tryReceive().getOrNull()
                ?: if (levelling() && charging()) nextUnmeasured() else null
            if (next == null) {
                // Wait for a request, or look again in a while.
                select {
                    urgent.onReceive { uri -> measureAndSave(uri) }
                    onTimeout(IDLE_CHECK_MS) {}
                }
                continue
            }
            measureAndSave(next)
            delay(BETWEEN_SONGS_MS)
        }
    }

    private fun measureAndSave(uri: String) {
        if (!levelling() || measured.containsKey(uri) || uri in failed) return
        // Tagged files are levelled by their own tags.
        if (ReplayGain.readTags(app.contentResolver, uri)?.trackGainDb != null) {
            failed += uri
            return
        }
        val result = measure(app, uri)
        if (result == null) {
            failed += uri
            return
        }
        measured[uri] = result
        count = measured.size
        runCatching {
            val file = File(app.filesDir, FILE)
            val tmp = File(app.filesDir, "$FILE.tmp")
            tmp.writeText(Loudness.encode(measured))
            tmp.renameTo(file)
        }
    }

    private fun nextUnmeasured(): String? = LibraryHolder.albums?.asSequence()
        ?.flatMap { it.tracks.asSequence() }
        ?.mapNotNull { it.uri }
        ?.firstOrNull { it.isNotEmpty() && !measured.containsKey(it) && it !in failed }

    private fun charging(): Boolean {
        val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
        return battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    }

    @Volatile private var albumIndex: Pair<List<Album>, Map<String, Album>>? = null

    private fun albumOf(uri: String): Album? {
        val albums = LibraryHolder.albums ?: return null
        val index = albumIndex?.takeIf { it.first === albums }
            ?: (albums to albums.flatMap { a -> a.tracks.mapNotNull { t -> t.uri?.let { it to a } } }.toMap()).also { albumIndex = it }
        return index.second[uri]
    }

    /** Decodes [uri] (four stretches of a long song) and measures it. Blocking; null when it cannot be decoded. */
    fun measure(context: Context, uri: String, only: List<LongRange>? = null): MeasuredLoudness? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, Uri.parse(uri), null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val input = extractor.getTrackFormat(track)
            val mime = input.getString(MediaFormat.KEY_MIME) ?: return null
            val durationUs = if (input.containsKey(MediaFormat.KEY_DURATION)) input.getLong(MediaFormat.KEY_DURATION) else 0L
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(input, null, null, 0)
                start()
            }
            val pcm = Pcm()
            for ((index, window) in (only ?: Loudness.windows(durationUs, MAX_SECONDS * 1_000_000L)).withIndex()) {
                if (index > 0) {
                    codec.flush()
                    pcm.meter?.restart()
                }
                extractor.seekTo(window.first, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                decodeWindow(codec, extractor, pcm, window.first, window.last)
            }
            val meter = pcm.meter ?: return null
            meter.integratedLufs()?.let { MeasuredLoudness(it, meter.peak) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private class Pcm {
        var float = false

        /** Made from the decoder's real output (HE-AAC doubles the file's stated rate). */
        var meter: LoudnessMeter? = null
        var shorts = ShortArray(0)
        var floats = FloatArray(0)
    }

    /** Feeds and drains the decoder from [fromUs] until audio reaches [toUs] or the file ends. */
    private fun decodeWindow(codec: MediaCodec, extractor: MediaExtractor, pcm: Pcm, fromUs: Long, toUs: Long) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var idle = 0
        while (true) {
            var fed = false
            // Fill every free input; wait only when nothing could be fed.
            while (!inputDone) {
                val inIndex = codec.dequeueInputBuffer(0)
                if (inIndex < 0) break
                fed = true
                val size = extractor.readSampleData(codec.getInputBuffer(inIndex)!!, 0)
                if (size < 0 || extractor.sampleTime > toUs) {
                    codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    inputDone = true
                } else {
                    codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
            val outIndex = codec.dequeueOutputBuffer(info, if (fed) 0 else DECODE_TIMEOUT_US)
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val format = codec.outputFormat
                pcm.float = format.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    format.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                continue
            }
            if (outIndex < 0) {
                // A decoder that stops answering is given up on.
                if (!fed && ++idle > 500) return
                continue
            }
            idle = 0
            val buffer = codec.getOutputBuffer(outIndex)
            val done = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            if (buffer != null && info.size > 0 && info.presentationTimeUs >= fromUs) {
                val meter = pcm.meter ?: codec.outputFormat.let { f ->
                    pcm.float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    LoudnessMeter(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), f.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
                }.also { pcm.meter = it }
                buffer.position(info.offset)
                buffer.limit(info.offset + info.size)
                val ordered = buffer.order(ByteOrder.nativeOrder())
                if (pcm.float) {
                    val n = info.size / 4
                    if (pcm.floats.size < n) pcm.floats = FloatArray(n)
                    ordered.asFloatBuffer().get(pcm.floats, 0, n)
                    meter.add(pcm.floats, n)
                } else {
                    val n = info.size / 2
                    if (pcm.shorts.size < n) pcm.shorts = ShortArray(n)
                    ordered.asShortBuffer().get(pcm.shorts, 0, n)
                    meter.add(pcm.shorts, n)
                }
            }
            codec.releaseOutputBuffer(outIndex, false)
            if (done) return
        }
    }
}
