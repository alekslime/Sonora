package com.sonora.playback

import android.content.Context
import com.sonora.data.SonoraPrefs
import com.sonora.nowplaying.StoreBoot

/** Carries on from the last saved session, with no screen needed. */
object SessionResume {

    /** False when there is nothing to resume. Main thread. */
    suspend fun last(context: Context): Boolean {
        val app = context.applicationContext
        StoreBoot.ensure(app)
        val snapshot = SonoraPrefs.loadSnapshot(app) ?: return false
        val album = snapshot.toAlbum()?.takeIf { it.isReal } ?: return false
        PlaybackOrchestrator.startAlbum(
            app, album, snapshot.trackIndex, snapshot.positionMs,
            playing = true, shuffle = snapshot.shuffle,
        )
        return true
    }
}
