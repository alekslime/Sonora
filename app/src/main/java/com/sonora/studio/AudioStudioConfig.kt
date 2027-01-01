package com.sonora.studio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Normalization mode. Applied only when the metadata exists (M5/M6). */
enum class ReplayGainMode { OFF, TRACK, ALBUM }

/** A named ten-band curve. */
data class EqPreset(val name: String, val bands: List<Float>) {
    init {
        require(bands.size == AudioStudioConfig.BAND_COUNT) { "EQ presets need 10 bands" }
    }
}

/**
 * M4 audio configuration model. UI-adjustable now; the M5/M6 engine reads
 * it to shape real audio. EQ bands clamp to [-12, +12]; the preamp does
 * too, unless [extraBoost] lets it reach [MAX_BOOST_DB].
 */
data class AudioStudioConfig(
    val eqEnabled: Boolean = true,
    val bands: List<Float> = List(BAND_COUNT) { 0f },
    val presetName: String = "Flat",
    val preampDb: Float = 0f,
    /** Opens the preamp up to [MAX_BOOST_DB], for quiet car stereos. */
    val extraBoost: Boolean = false,
    val replayGain: ReplayGainMode = ReplayGainMode.OFF,
    val gapless: Boolean = true,
    val crossfadeEnabled: Boolean = false,
    val crossfadeSecs: Int = 4,
    /** Songs start and stop like a record; takes the place of [crossfadeEnabled]. */
    val vinylStops: Boolean = true,
    /** Needle noise around those starts and stops. */
    val vinylCrackle: Boolean = true,
    /** Playback speed, 1 = as recorded. */
    val speed: Float = 1f,
    /** Pitch shift in semitones, independent of [speed]. */
    val pitchSemitones: Int = 0,
) {
    /** The pitch as a frequency ratio, for the player. */
    val pitchFactor: Float get() = Math.pow(2.0, pitchSemitones / 12.0).toFloat()

    init {
        require(bands.size == BAND_COUNT) { "EQ needs 10 bands" }
    }

    companion object {
        const val BAND_COUNT = 10
        const val MIN_DB = -12f
        const val MAX_DB = 12f
        /** Preamp ceiling with extra boost on; the limiter keeps it from cracking up. */
        const val MAX_BOOST_DB = 30f
        const val MIN_CROSSFADE_SECS = 1
        const val MAX_CROSSFADE_SECS = 12
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2f
        const val MAX_PITCH = 6
        /** Speeds offered as one-tap choices. */
        val SPEEDS = listOf(0.75f, 0.9f, 1f, 1.1f, 1.25f, 1.5f)

        fun clampSpeed(speed: Float): Float =
            if (speed.isNaN()) 1f else (Math.round(speed.coerceIn(MIN_SPEED, MAX_SPEED) * 100f) / 100f)

        fun clampPitch(semitones: Int): Int = semitones.coerceIn(-MAX_PITCH, MAX_PITCH)

        /** "1×", "1.25×", "0.9×". */
        fun speedLabel(speed: Float): String {
            val s = clampSpeed(speed)
            val text = if (s == s.toInt().toFloat()) "${s.toInt()}" else "%.2f".format(java.util.Locale.ROOT, s).trimEnd('0')
            return "$text×"
        }

        /** Center frequencies in Hz, low to high. */
        val BAND_HZ = listOf(32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

        val BUILT_IN_PRESETS = listOf(
            EqPreset("Flat", List(BAND_COUNT) { 0f }),
            EqPreset("Bass Boost", listOf(5f, 4f, 3f, 1.5f, 0f, 0f, 0f, 0f, 0f, 0f)),
            EqPreset("Treble Boost", listOf(0f, 0f, 0f, 0f, 0f, 0f, 1.5f, 3f, 4f, 5f)),
            EqPreset("Vocal", listOf(-1f, -1f, 0f, 1f, 3f, 3f, 2f, 0f, -1f, -1f)),
            EqPreset("Electronic", listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 4f)),
        )

        fun clampDb(value: Float): Float = value.coerceIn(MIN_DB, MAX_DB)

        /** Highest preamp setting for the given boost mode. */
        fun preampMax(extraBoost: Boolean): Float = if (extraBoost) MAX_BOOST_DB else MAX_DB

        fun clampPreamp(value: Float, extraBoost: Boolean): Float =
            value.coerceIn(MIN_DB, preampMax(extraBoost))

        /**
         * Effective crossfade at a track boundary. Never crossfades into a
         * gapless boundary (true gapless album playback stays intact) or
         * when the listener disabled crossfade.
         *
         * With a track duration, smart timing kicks in: longer tracks get
         * longer fades (capped at [MAX_CROSSFADE_SECS]), shorter tracks get
         * proportionally less (still at least [MIN_CROSSFADE_SECS]).
         */
        fun effectiveCrossfadeMs(
            config: AudioStudioConfig,
            gaplessBoundary: Boolean,
            trackDurationMs: Long = 0L,
        ): Long {
            if (!config.crossfadeEnabled || gaplessBoundary) return 0L
            val baseSecs = config.crossfadeSecs.coerceIn(MIN_CROSSFADE_SECS, MAX_CROSSFADE_SECS)
            if (trackDurationMs <= 0L) return baseSecs * 1000L
            val durationSecs = trackDurationMs / 1000L
            val smartSecs = when {
                durationSecs >= 180 -> MAX_CROSSFADE_SECS
                durationSecs >= 90 -> (baseSecs * 3 / 2).coerceAtLeast(MIN_CROSSFADE_SECS)
                else -> (baseSecs * 2 / 3).coerceAtLeast(MIN_CROSSFADE_SECS)
            }
            return smartSecs.coerceIn(MIN_CROSSFADE_SECS, MAX_CROSSFADE_SECS) * 1000L
        }
    }
}

/** In-memory M4 store; M5 backs it with persistent preferences. */
object AudioStudioStore {
    var config by mutableStateOf(AudioStudioConfig())
        private set

    fun setEqEnabled(enabled: Boolean) {
        config = config.copy(eqEnabled = enabled)
    }

    fun setBand(index: Int, valueDb: Float) {
        if (index !in 0 until AudioStudioConfig.BAND_COUNT) return
        val bands = config.bands.toMutableList()
        bands[index] = AudioStudioConfig.clampDb(valueDb)
        config = config.copy(bands = bands, presetName = "Custom")
    }

    fun applyPreset(preset: EqPreset) {
        config = config.copy(
            bands = preset.bands.map { AudioStudioConfig.clampDb(it) },
            presetName = preset.name,
        )
    }

    fun setPreamp(valueDb: Float) {
        config = config.copy(preampDb = AudioStudioConfig.clampPreamp(valueDb, config.extraBoost))
    }

    /** Turning extra boost off brings a preamp above +12 dB back down to it. */
    fun setExtraBoost(enabled: Boolean) {
        config = config.copy(
            extraBoost = enabled,
            preampDb = AudioStudioConfig.clampPreamp(config.preampDb, enabled),
        )
    }

    fun setReplayGain(mode: ReplayGainMode) {
        config = config.copy(replayGain = mode)
    }

    fun setGapless(enabled: Boolean) {
        config = config.copy(gapless = enabled)
    }

    fun setCrossfadeEnabled(enabled: Boolean) {
        config = config.copy(crossfadeEnabled = enabled, vinylStops = config.vinylStops && !enabled)
    }

    fun setVinylCrackle(enabled: Boolean) {
        config = config.copy(vinylCrackle = enabled)
    }

    /** A song either slows to a stop or blends into the next: turning one on turns the other off. */
    fun setVinylStops(enabled: Boolean) {
        config = config.copy(vinylStops = enabled, crossfadeEnabled = config.crossfadeEnabled && !enabled)
    }

    fun setCrossfadeSecs(secs: Int) {
        config = config.copy(
            crossfadeSecs = secs.coerceIn(
                AudioStudioConfig.MIN_CROSSFADE_SECS,
                AudioStudioConfig.MAX_CROSSFADE_SECS,
            ),
        )
    }

    fun setSpeed(speed: Float) {
        config = config.copy(speed = AudioStudioConfig.clampSpeed(speed))
    }

    fun setPitch(semitones: Int) {
        config = config.copy(pitchSemitones = AudioStudioConfig.clampPitch(semitones))
    }

    /** Bulk replace for M5 preference restore. */
    fun replace(config: AudioStudioConfig) {
        this.config = config
    }
}
