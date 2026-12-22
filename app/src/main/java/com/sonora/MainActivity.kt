package com.sonora

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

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
        // The blurred artwork backdrop bleeds under the system bars;
        // screens pad their own content below the status bar.
        enableEdgeToEdge()
        setContent {
            SonoraApp()
        }
    }
}
