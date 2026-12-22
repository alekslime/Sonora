package com.sonora.playback

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.sonora.liquid.Bands
import com.sonora.liquid.PcmAnalyzer
import com.sonora.liquid.SPECTRUM_BINS
import com.sonora.liquid.VizFrame
import com.sonora.liquid.VizSignal
import com.sonora.liquid.WAVEFORM_POINTS
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Taps one player's decoded PCM (a [TeeAudioProcessor] in its audio
 * sink) and turns it into visualizer frames that line up with what is
 * actually heard.
 *
 * The decoder runs ahead of the speaker by the audio buffer (up to
 * ~750 ms), so frames are stamped with their position in the decoded
 * stream, and the main thread keeps the mapping from the player's clock
 * (item, position) to that stream. The renderer asks for the frame at
 * "now" every display frame and gets two neighbours blended, so the
 * picture moves at the screen's rate, not the analysis rate.
 *
 * Threads: [flush]/[handleBuffer] run on the playback thread; [bind],
 * [updateClock] and the listener on the main thread; [sample] on the
 * main (render) thread. The frame ring is guarded by [lock]; the clock
 * is a set of volatile fields written only on main.
 */
@OptIn(UnstableApi::class)
class AudioTap : TeeAudioProcessor.AudioBufferSink {

    private val main = Handler(Looper.getMainLooper())

    // --- Playback thread ------------------------------------------------------

    private val analyzer = PcmAnalyzer()
    private val history = FloatArray(analyzer.fftSize)
    private val window = FloatArray(analyzer.fftSize)
    private var historyPos = 0
    private var filled = 0
    private var sinceHop = 0
    private var sampleRate = 0
    private var channels = 0
    private var encoding = C.ENCODING_INVALID
    private var streamSamples = 0L
    private var writeGen = 0

    // --- Shared frame ring ----------------------------------------------------

    private class Slot {
        var gen = -1
        var streamMs = 0.0
        val spectrum = FloatArray(SPECTRUM_BINS)
        val wave = FloatArray(WAVEFORM_POINTS)
        var bass = 0f
        var mid = 0f
        var treble = 0f
        var pulse = 0f
    }

    private val lock = Any()
    private val ring = Array(RING) { Slot() }
    private var ringHead = 0
    private var ringCount = 0

    @Volatile
    var lastFrameAtMs = 0L
        private set

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        sampleRate = sampleRateHz
        channels = channelCount
        this.encoding = encoding
        historyPos = 0
        filled = 0
        sinceHop = 0
        streamSamples = 0L
        val gen = ++writeGen
        main.post { onFlush(gen) }
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val ch = channels
        if (ch <= 0 || sampleRate <= 0) return
        val data = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_FLOAT -> 4
            C.ENCODING_PCM_32BIT -> 4
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_8BIT -> 1
            else -> return
        }
        val frameBytes = bytesPerSample * ch
        while (data.remaining() >= frameBytes) {
            var sum = 0f
            for (c in 0 until ch) sum += readSample(data)
            history[historyPos] = sum / ch
            historyPos = (historyPos + 1) % history.size
            if (filled < history.size) filled++
            streamSamples++
            if (++sinceHop >= HOP && filled == history.size) {
                sinceHop = 0
                analyzeWindow()
            }
        }
    }

    private fun readSample(data: ByteBuffer): Float = when (encoding) {
        C.ENCODING_PCM_16BIT -> data.short / 32768f
        C.ENCODING_PCM_FLOAT -> data.float
        C.ENCODING_PCM_32BIT -> data.int / 2147483648f
        C.ENCODING_PCM_24BIT -> {
            val b0 = data.get().toInt() and 0xFF
            val b1 = data.get().toInt() and 0xFF
            val b2 = data.get().toInt()
            ((b2 shl 16) or (b1 shl 8) or b0) / 8388608f
        }
        else -> ((data.get().toInt() and 0xFF) - 128) / 128f
    }

    private fun analyzeWindow() {
        val n = history.size
        for (i in 0 until n) window[i] = history[(historyPos + i) % n]
        val signal = analyzer.analyze(window, sampleRate, HOP.toFloat() / sampleRate)
        // Stamp at the window's centre: that is the moment it describes.
        val streamMs = (streamSamples - n / 2) * 1000.0 / sampleRate
        synchronized(lock) {
            val slot = ring[ringHead]
            slot.gen = writeGen
            slot.streamMs = streamMs
            signal.frame.spectrum.copyInto(slot.spectrum)
            signal.frame.waveform.copyInto(slot.wave)
            slot.bass = signal.bands.bass
            slot.mid = signal.bands.mid
            slot.treble = signal.bands.treble
            slot.pulse = signal.bands.pulse
            ringHead = (ringHead + 1) % RING
            if (ringCount < RING) ringCount++
        }
        lastFrameAtMs = SystemClock.elapsedRealtime()
    }

    // --- Main thread: stream <-> player clock -----------------------------------

    private var player: ExoPlayer? = null
    private var curGen = -1
    private var curItem = -1
    private var baseOffsetMs = 0.0
    private var pendingGen = -1
    private var lastSeekAtMs = 0L
    private var lastDurationMs = 0L

    @Volatile private var clockGen = -1
    @Volatile private var clockStreamMs = 0.0
    @Volatile private var clockAtMs = 0L
    @Volatile private var clockPlaying = false
    @Volatile private var clockSpeed = 1f

    private val listener = object : Player.Listener {
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
            ) {
                lastSeekAtMs = SystemClock.elapsedRealtime()
            }
            updateClock()
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            val p = player ?: return
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            ) {
                return
            }
            if (pendingGen >= 0) {
                // The decoder flushed at the boundary: the new stream
                // starts exactly at the new item's 0.
                curGen = pendingGen
                baseOffsetMs = 0.0
                pendingGen = -1
            } else {
                // Gapless with no flush: one continuous stream, so the
                // new item's 0 sits one old-item length further on.
                baseOffsetMs += lastDurationMs
            }
            curItem = p.currentMediaItemIndex
            updateClock()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) = updateClock()
    }

    /** Attaches the tap's clock to [player]; call once, on main. */
    fun bind(player: ExoPlayer) {
        this.player = player
        player.addListener(listener)
    }

    private fun onFlush(gen: Int) {
        val p = player ?: return
        val now = SystemClock.elapsedRealtime()
        val duration = p.duration
        val nearEnd = duration != C.TIME_UNSET && duration - p.currentPosition < BOUNDARY_WINDOW_MS
        val boundary = p.isPlaying && nearEnd && now - lastSeekAtMs > SEEK_GRACE_MS
        if (boundary) {
            // Decoder reconfigured for the next item while the current
            // one is still audible; activate at the transition.
            pendingGen = gen
        } else {
            // Seek, new queue or prepare: stream 0 is where the player
            // now stands.
            curGen = gen
            curItem = p.currentMediaItemIndex
            baseOffsetMs = -p.currentPosition.toDouble()
            pendingGen = -1
        }
        updateClock()
    }

    /** Re-reads the bound player's clock; cheap, call from the poll loop. */
    fun updateClock() {
        val p = player ?: return
        val duration = p.duration
        if (duration != C.TIME_UNSET && duration > 0) lastDurationMs = duration
        if (curGen < 0 || p.currentMediaItemIndex != curItem) {
            clockGen = -1
            return
        }
        clockStreamMs = baseOffsetMs + p.currentPosition
        clockAtMs = SystemClock.elapsedRealtime()
        clockSpeed = p.playbackParameters.speed
        clockPlaying = p.isPlaying
        clockGen = curGen
    }

    /** True while frames are arriving for the playing stream. */
    fun isLive(nowMs: Long): Boolean = clockPlaying && clockGen >= 0 && nowMs - lastFrameAtMs < LIVE_MS

    /**
     * The frame for what is audible at [nowMs], blended from the two
     * nearest analyzed frames; null when paused or nothing matches.
     */
    fun sample(nowMs: Long): VizSignal? {
        val gen = clockGen
        if (gen < 0 || !clockPlaying) return null
        val ahead = (nowMs - clockAtMs).coerceIn(0L, MAX_EXTRAPOLATE_MS)
        val target = clockStreamMs + ahead * clockSpeed
        synchronized(lock) {
            var before: Slot? = null
            var after: Slot? = null
            for (k in 0 until ringCount) {
                val slot = ring[(ringHead - 1 - k + RING) % RING]
                if (slot.gen != gen) continue
                if (slot.streamMs <= target) {
                    before = slot
                    break
                }
                after = slot
            }
            val a = before
            val b = after
            return when {
                a != null && b != null -> {
                    val span = (b.streamMs - a.streamMs).coerceAtLeast(1e-3)
                    blend(a, b, ((target - a.streamMs) / span).toFloat().coerceIn(0f, 1f))
                }
                a != null && target - a.streamMs < EDGE_MS -> blend(a, a, 0f)
                b != null && b.streamMs - target < EDGE_MS -> blend(b, b, 0f)
                else -> null
            }
        }
    }

    private fun blend(a: Slot, b: Slot, t: Float): VizSignal {
        val u = 1f - t
        val spectrum = FloatArray(SPECTRUM_BINS) { i -> a.spectrum[i] * u + b.spectrum[i] * t }
        val wave = FloatArray(WAVEFORM_POINTS) { i -> a.wave[i] * u + b.wave[i] * t }
        return VizSignal(
            bands = Bands(
                bass = a.bass * u + b.bass * t,
                mid = a.mid * u + b.mid * t,
                treble = a.treble * u + b.treble * t,
                pulse = maxOf(a.pulse, b.pulse),
            ),
            frame = VizFrame(wave, spectrum, SystemClock.elapsedRealtime()),
        )
    }

    companion object {
        /** Samples between analyses: ~86 frames a second at 44.1 kHz. */
        const val HOP = 512

        /** ~3 s of frames at 44.1 kHz; covers the largest decode lead. */
        const val RING = 256

        private const val BOUNDARY_WINDOW_MS = 4_000L
        private const val SEEK_GRACE_MS = 800L
        private const val MAX_EXTRAPOLATE_MS = 400L
        private const val EDGE_MS = 60.0
        private const val LIVE_MS = 500L
    }
}

/** The tap of whichever player is audible (front, after a crossfade). */
object VizFeed {
    @Volatile
    var active: AudioTap? = null
}
