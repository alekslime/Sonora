package com.sonora

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.sonora.auto.VoicePlay
import kotlinx.coroutines.launch
import com.sonora.i18n.tr

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Hold the splash until the library is ready (capped), so launch
        // goes straight from the logo to content without a blank frame.
        val shownAt = android.os.SystemClock.uptimeMillis()
        splash.setKeepOnScreenCondition {
            !AppStartup.ready && android.os.SystemClock.uptimeMillis() - shownAt < 2_000L
        }
        // Leave like liquid: the lens swells a touch while the splash
        // melts away, instead of a hard cut to the first frame.
        splash.setOnExitAnimationListener { provider ->
            val view = provider.view
            val icon = runCatching { provider.iconView }.getOrNull()
            val ease = android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f)
            icon?.animate()?.scaleX(1.18f)?.scaleY(1.18f)?.setDuration(420L)?.setInterpolator(ease)?.start()
            view.animate()
                .alpha(0f)
                .setDuration(380L)
                .setInterpolator(ease)
                .withEndAction { provider.remove() }
                .start()
        }
        // The blurred artwork backdrop bleeds under the system bars;
        // screens pad their own content below the status bar.
        enableEdgeToEdge()
        setContent {
            SonoraApp()
        }
        if (savedInstanceState == null) {
            handleVoice(intent)
            com.sonora.settings.CarLink.listenToAll(this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleVoice(intent)
    }

    /** "Hey Google, play Lateralus on Spindle" on the phone. */
    private fun handleVoice(intent: Intent?) {
        if (intent?.action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return
        val query = intent.getStringExtra(SearchManager.QUERY)
        val request = VoicePlay.request(query, intent.extras)
        lifecycleScope.launch {
            if (!VoicePlay.play(this@MainActivity, request)) {
                val what = query?.takeIf { it.isNotBlank() }?.let { "\u201C$it\u201D" } ?: tr(R.string.voice_any_music)
                Toast.makeText(this@MainActivity, tr(R.string.voice_not_found, what), Toast.LENGTH_SHORT).show()
            }
        }
    }
}
