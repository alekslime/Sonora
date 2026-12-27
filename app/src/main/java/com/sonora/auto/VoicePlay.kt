package com.sonora.auto

import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import com.sonora.playback.PlaybackOrchestrator

/** Starts what the car or the Assistant asked for, through Spindle's own queue. */
object VoicePlay {

    /** The Assistant's words plus the MediaStore hints it may send along. */
    fun request(query: String?, extras: Bundle?): VoiceRequest = VoiceRequest(
        query = query.orEmpty(),
        focus = VoiceRequest.focusOf(extras?.getString(MediaStore.EXTRA_MEDIA_FOCUS)),
        artist = extras?.getString(MediaStore.EXTRA_MEDIA_ARTIST),
        album = extras?.getString(MediaStore.EXTRA_MEDIA_ALBUM),
        title = extras?.getString(MediaStore.EXTRA_MEDIA_TITLE),
        playlist = extras?.getString(MediaStore.EXTRA_MEDIA_PLAYLIST),
    )

    /** Finds and plays [req]; false when nothing in the library matches. Main thread. */
    suspend fun play(context: Context, req: VoiceRequest): Boolean {
        val play = VoiceSearch.find(req, AutoBrowser(context).source()) ?: return false
        start(context, play)
        return true
    }

    fun start(context: Context, play: AutoPlay) {
        val album = play.album.takeIf { it.isReal } ?: return
        val index = if (play.shuffle) album.tracks.indices.random() else play.index
        PlaybackOrchestrator.startAlbum(context, album, index, shuffle = play.shuffle)
    }
}
