package com.sonora.playback

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/** What the record does with each song: written by the service, read on the playback thread. */
object VinylPlan {
    /** By song address; empty when the effect is off. */
    @Volatile
    var edges: Map<String, VinylEdge> = emptyMap()

    /** Whether the needle is heard too. */
    @Volatile
    var crackle = true

    /** Where songs' sound dies away ([SongTail]), as far as known. */
    val audibleEndsUs = ConcurrentHashMap<String, Long>()

    /** How far the sound is behind the player's clock after a spin-up; lyrics follow the sound. */
    @Volatile
    var behindMs = 0L
}

/**
 * Runs decoded songs through a [VinylMotor] on their way to the speaker.
 * Everything but a record's start and stop passes through untouched.
 */
@OptIn(UnstableApi::class)
class VinylSink(sink: AudioSink) : ForwardingAudioSink(sink) {

    private class Song(val offsetUs: Long, val uri: String?, var durationUs: Long, val period: Any?)

    private val songs = ArrayDeque<Song>()
    private var song: Song? = null

    /** The next buffer opens a song, or a new spot in it. */
    private var fresh = true

    private var motor: VinylMotor? = null
    private var encoding = C.ENCODING_INVALID
    private var rate = 0
    private var channels = 0
    private var samples = FloatArray(0)

    // The player offers a buffer again until it is taken whole.
    private var offered: ByteBuffer? = null
    private var bent: ByteBuffer? = null
    private var spare: ByteBuffer = ByteBuffer.allocateDirect(0)

    /** A song whose audio times start at [offsetUs] was lined up. */
    fun queued(offsetUs: Long, uri: String?, durationUs: Long, period: Any? = null) {
        songs.removeAll { it.offsetUs == offsetUs }
        songs.addLast(Song(offsetUs, uri, durationUs, period))
        while (songs.size > MAX_SONGS) songs.removeFirst()
    }

    /** Lengths are often only known once a song has been opened, after it was lined up. */
    fun lengthsKnown(durationUs: (period: Any) -> Long?) {
        for (song in songs) song.period?.let(durationUs)?.let { song.durationUs = it }
    }

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        song = songs.lastOrNull { it.offsetUs == outputStreamOffsetUs }
        fresh = true
        super.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        val pcm = inputFormat.sampleMimeType == MimeTypes.AUDIO_RAW && Pcm.width(inputFormat.pcmEncoding) != null
        if (!pcm) {
            motor = null
        } else if (motor == null || rate != inputFormat.sampleRate || channels != inputFormat.channelCount) {
            rate = inputFormat.sampleRate
            channels = inputFormat.channelCount
            motor = VinylMotor(rate, channels)
        }
        encoding = inputFormat.pcmEncoding
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (buffer !== offered) {
            offered = buffer
            bent = bend(buffer, presentationTimeUs)
        }
        val taken = super.handleBuffer(bent ?: buffer, presentationTimeUs, encodedAccessUnitCount)
        if (taken) {
            if (bent != null) buffer.position(buffer.limit())
            offered = null
            bent = null
        }
        return taken
    }

    /** The buffer's sound as the record plays it; null to play it as it is. */
    private fun bend(buffer: ByteBuffer, timeUs: Long): ByteBuffer? {
        val motor = motor ?: return null
        val song = song ?: return null
        val atUs = timeUs - song.offsetUs
        val edge = song.uri?.let { VinylPlan.edges[it] }
        motor.crackle = VinylPlan.crackle
        if (fresh) {
            fresh = false
            motor.start(spinUp = edge?.starts == true && atUs < START_US)
        }
        val audibleUs = song.uri?.let { VinylPlan.audibleEndsUs[it] }
        val endUs = song.durationUs.takeIf { it != C.TIME_UNSET } ?: audibleUs
        val end = endUs?.takeIf { edge?.stops == true && it >= MIN_SONG_US }?.let(::frames)
        val audible = audibleUs?.let(::frames)
        val count = buffer.remaining() / (Pcm.width(encoding)!! * channels)
        val at = frames(atUs)
        if (!motor.needed(at, count, end, audible)) {
            VinylPlan.behindMs = 0L
            return null
        }

        val n = count * channels
        if (samples.size < n) samples = FloatArray(n)
        val from = buffer.duplicate().order(ByteOrder.nativeOrder())
        for (i in 0 until n) samples[i] = Pcm.read(from, encoding)
        motor.process(samples, count, at, end, audible)
        VinylPlan.behindMs = motor.behindMs
        if (spare.capacity() < buffer.remaining()) spare = ByteBuffer.allocateDirect(buffer.remaining()).order(ByteOrder.nativeOrder())
        spare.clear()
        for (i in 0 until n) Pcm.write(spare, encoding, samples[i])
        spare.flip()
        return spare
    }

    private fun frames(us: Long): Long = us * rate / 1_000_000L

    override fun flush() {
        forget()
        super.flush()
    }

    override fun reset() {
        forget()
        super.reset()
    }

    private fun forget() {
        motor?.reset()
        fresh = true
        offered = null
        bent = null
    }

    private companion object {
        /**
         * A song counts as begun at its start within this much: the player
         * may announce a song just after its first chunk of sound.
         */
        const val START_US = 500_000L

        /** Shorter ones (skits, jingles) have no room to slow down. */
        const val MIN_SONG_US = 6_000_000L
        const val MAX_SONGS = 8
    }
}

/** The usual audio renderer, telling the [VinylSink] which song is which. */
@OptIn(UnstableApi::class)
class VinylAudioRenderer(
    context: Context,
    adapter: MediaCodecAdapter.Factory,
    selector: MediaCodecSelector,
    decoderFallback: Boolean,
    handler: Handler,
    listener: AudioRendererEventListener,
    private val sink: VinylSink,
) : MediaCodecAudioRenderer(context, adapter, selector, decoderFallback, handler, listener, sink) {

    override fun onStreamChanged(
        formats: Array<out Format>,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        val timeline = timeline
        val index = timeline.getIndexOfPeriod(mediaPeriodId.periodUid)
        if (index != C.INDEX_UNSET) {
            val period = timeline.getPeriod(index, Timeline.Period())
            val window = timeline.getWindow(period.windowIndex, Timeline.Window())
            sink.queued(offsetUs, window.mediaItem.localConfiguration?.uri?.toString(), period.durationUs, mediaPeriodId.periodUid)
        }
        super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun onTimelineChanged(timeline: Timeline) {
        super.onTimelineChanged(timeline)
        sink.lengthsKnown { uid ->
            timeline.getIndexOfPeriod(uid).takeIf { it != C.INDEX_UNSET }
                ?.let { timeline.getPeriod(it, Timeline.Period()).durationUs }
                ?.takeIf { it != C.TIME_UNSET }
        }
    }
}

/**
 * Plays audio through a [VinylSink], with [tap] hearing what comes out.
 * The tap sits after gapless trimming, so it gets exactly the samples
 * that will be played.
 */
@OptIn(UnstableApi::class)
class VinylRenderersFactory(
    context: Context,
    private val tap: TeeAudioProcessor.AudioBufferSink,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = VinylSink(
        DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf(TeeAudioProcessor(tap)))
            .build(),
    )

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        out += VinylAudioRenderer(
            context, codecAdapterFactory, mediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, audioSink as VinylSink,
        )
    }
}
