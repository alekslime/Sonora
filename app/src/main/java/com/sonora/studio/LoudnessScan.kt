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

    /** Decodes [uri] and measures it. Blocking; null when it cannot be decoded. */
    fun measure(context: Context, uri: String): MeasuredLoudness? {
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
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(input, null, null, 0)
                start()
            }
            var meter: LoudnessMeter? = null
            var floatPcm = false
            var shorts = ShortArray(0)
            var floats = FloatArray(0)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            while (true) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(DECODE_TIMEOUT_US)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, DECODE_TIMEOUT_US)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val format = codec.outputFormat
                        floatPcm = format.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            format.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        meter = LoudnessMeter(
                            format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                        )
                    }
                    outIndex >= 0 -> {
                        val buffer = codec.getOutputBuffer(outIndex)
                        if (buffer != null && info.size > 0) {
                            val m = meter ?: LoudnessMeter(
                                input.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                                input.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                            ).also { meter = it }
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            val ordered = buffer.order(ByteOrder.nativeOrder())
                            if (floatPcm) {
                                val n = info.size / 4
                                if (floats.size < n) floats = FloatArray(n)
                                ordered.asFloatBuffer().get(floats, 0, n)
                                m.add(floats, n)
                            } else {
                                val n = info.size / 2
                                if (shorts.size < n) shorts = ShortArray(n)
                                ordered.asShortBuffer().get(shorts, 0, n)
                                m.add(shorts, n)
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        val done = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        if (done || (meter?.seconds ?: 0.0) >= MAX_SECONDS) break
                    }
                }
            }
            val m = meter ?: return null
            m.integratedLufs()?.let { MeasuredLoudness(it, m.peak) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
