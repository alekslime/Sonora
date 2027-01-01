package com.sonora.playback

/**
 * M6 custom commands from UI to [SonoraPlaybackService], sent through the
 * MediaController. Standard transport (play/pause/seek) uses the platform
 * controller calls; everything SONORA-specific goes through these.
 */
object PlaybackCommands {
    /** Cue one track: [EXTRA_INDEX] + [EXTRA_URI]. Keeps playing state. */
    const val CUE = "sonora.cue"

    /** Load a queue: [EXTRA_URIS] + [EXTRA_INDEX] + [EXTRA_SINGLE] + [EXTRA_POSITION]. */
    const val QUEUE = "sonora.queue"

    /**
     * The queue changed under the playing track: [EXTRA_URIS],
     * [EXTRA_TITLES], [EXTRA_ARTISTS] and [EXTRA_INDEX], the playing
     * track's new position. The playing item is left alone.
     */
    const val QUEUE_EDIT = "sonora.queue_edit"

    /** Full Studio config snapshot (EQ, preamp, RG, gapless, crossfade). */
    const val STUDIO = "sonora.studio"

    /** Mirror repeat-one into the engine: [EXTRA_ENABLED]. */
    const val REPEAT_ONE = "sonora.repeat_one"

    /** Like or unlike the playing song: the heart on the lock screen, notification and car. */
    const val LIKE = "sonora.like"

    const val EXTRA_INDEX = "index"
    const val EXTRA_URI = "uri"
    const val EXTRA_URIS = "uris"
    const val EXTRA_TITLES = "titles"
    const val EXTRA_ARTISTS = "artists"
    const val EXTRA_SINGLE = "single"
    const val EXTRA_POSITION = "position"
    const val EXTRA_ENABLED = "enabled"
    const val EXTRA_EQ_ENABLED = "eq_enabled"
    const val EXTRA_BANDS = "bands"
    const val EXTRA_PREAMP = "preamp"
    const val EXTRA_RG = "rg"
    const val EXTRA_GAPLESS = "gapless"
    const val EXTRA_XFADE_ENABLED = "xfade_enabled"
    const val EXTRA_XFADE_SECS = "xfade_secs"
    const val EXTRA_VINYL = "vinyl"
    const val EXTRA_CRACKLE = "vinyl_crackle"
    const val EXTRA_SPEED = "speed"
    const val EXTRA_PITCH = "pitch"
}
