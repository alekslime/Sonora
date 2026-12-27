package com.sonora.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.snapshotFlow
import com.sonora.MainActivity
import com.sonora.R
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.ArtworkCache
import com.sonora.data.LibraryHolder
import com.sonora.data.SonoraPrefs
import com.sonora.nowplaying.queueArtAlbum
import com.sonora.playback.PlaybackOrchestrator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Draws every Spindle widget: the live session when there is one, else
 * the last saved one, ready to carry on. Updates are coalesced, so a
 * burst of changes (a skip flips track and play state) draws once.
 */
object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pending: Job? = null

    private data class Shown(val title: String, val artist: String, val art: Album?, val playing: Boolean)

    /** Redraws whenever the song, the play state or the session changes. */
    fun watch(context: Context) {
        val app = context.applicationContext
        scope.launch {
            snapshotFlow {
                val live = PlaybackOrchestrator.state
                Triple(live?.album?.id, live?.trackIndex, live?.isPlaying)
            }.collect { requestUpdate(app) }
        }
    }

    fun requestUpdate(context: Context) {
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            delay(150)
            runCatching { draw(app) }
        }
    }

    private suspend fun draw(app: Context) {
        val manager = AppWidgetManager.getInstance(app)
        val ids = manager.getAppWidgetIds(ComponentName(app, SpindleWidget::class.java))
        if (ids.isEmpty()) return
        val shown = current(app)
        val bitmap = withContext(Dispatchers.IO) {
            val cover = shown?.art?.let { ArtworkCache.getOrLoad(app, it, ArtSize.CARD) }
            if (shown == null) null else SleeveArt.draw(cover, shown.playing)
        }
        manager.updateAppWidget(ids, views(app, shown?.title, shown?.artist, bitmap, shown?.playing == true))
    }

    /** The widget's views; null text shows the idle state. */
    internal fun views(app: Context, title: String?, artist: String?, sleeve: android.graphics.Bitmap?, playing: Boolean): RemoteViews =
        RemoteViews(app.packageName, R.layout.widget_player).apply {
            setTextViewText(R.id.widget_title, title ?: app.getString(R.string.widget_idle_title))
            setTextViewText(R.id.widget_artist, artist ?: app.getString(R.string.widget_idle_subtitle))
            if (sleeve != null) setImageViewBitmap(R.id.widget_sleeve, sleeve) else setImageViewResource(R.id.widget_sleeve, R.mipmap.ic_sonora)
            setImageViewResource(R.id.widget_play, if (playing) R.drawable.widget_pause else R.drawable.widget_play)
            setContentDescription(R.id.widget_play, app.getString(if (playing) R.string.widget_pause else R.string.widget_play))
            setOnClickPendingIntent(R.id.widget_root, openApp(app))
            setOnClickPendingIntent(R.id.widget_play, action(app, WidgetActions.PLAY_PAUSE, 1))
            setOnClickPendingIntent(R.id.widget_next, action(app, WidgetActions.NEXT, 2))
            setOnClickPendingIntent(R.id.widget_prev, action(app, WidgetActions.PREVIOUS, 3))
        }

    private suspend fun current(app: Context): Shown? {
        val library = LibraryHolder.albums ?: emptyList()
        PlaybackOrchestrator.state?.takeIf { it.album.isReal }?.let { live ->
            val art = queueArtAlbum(live.album, live.trackIndex, library)
            return Shown(live.track.title, live.track.artist ?: art.artist, art, live.isPlaying)
        }
        val snapshot = SonoraPrefs.loadSnapshot(app) ?: return null
        val album = snapshot.toAlbum() ?: return null
        val index = snapshot.trackIndex.coerceIn(album.tracks.indices)
        val art = queueArtAlbum(album, index, library)
        val track = album.tracks[index]
        return Shown(track.title, track.artist ?: art.artist, art, playing = false)
    }

    private fun openApp(app: Context) = PendingIntent.getActivity(
        app, 0,
        Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(app: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        app, code,
        Intent(app, WidgetActions::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
