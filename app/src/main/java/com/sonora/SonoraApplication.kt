package com.sonora

import android.app.Application
import com.sonora.data.CrashLog

/** Process entry point: installs the on-device crash log before anything else runs. */
class SonoraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.sonora.i18n.Strings.init(this)
        CrashLog.install(this)
        com.sonora.widget.WidgetUpdater.watch(this)
        // EQ per speaker or car, switched as outputs come and go.
        com.sonora.studio.DeviceEq.boot(this)
    }
}
