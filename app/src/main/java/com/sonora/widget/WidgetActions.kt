package com.sonora.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sonora.playback.PlaybackOrchestrator
import com.sonora.playback.ServiceEngine
import com.sonora.playback.SessionResume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The widget's buttons. Play with nothing loaded carries on from last time. */
class WidgetActions : BroadcastReceiver() {
    companion object {
        const val PLAY_PAUSE = "app.spindle.widget.PLAY_PAUSE"
        const val NEXT = "app.spindle.widget.NEXT"
        const val PREVIOUS = "app.spindle.widget.PREVIOUS"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val done = goAsync()
        scope.launch {
            try {
                val engine = ServiceEngine.get(app)
                // A session whose service has gone (swiped away while paused)
                // is a ghost: start again from the saved session instead.
                val live = PlaybackOrchestrator.state?.takeIf {
                    it.album.isReal && !(engine.hadConnection.value && !engine.connected.value)
                }
                when (intent.action) {
                    PLAY_PAUSE -> if (live != null) live.toggle() else SessionResume.last(app)
                    NEXT -> live?.next()
                    PREVIOUS -> live?.prev()
                }
                WidgetUpdater.requestUpdate(app)
            } finally {
                done.finish()
            }
        }
    }
}
