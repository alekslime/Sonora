package com.sonora.studio

import android.media.AudioManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The phone names the output media plays through, with a stable id. */
@RunWith(AndroidJUnit4::class)
class DeviceEqProbeTest {
    @Test
    fun namesTheCurrentOutput() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val out = DeviceEq.currentOutput(ctx.getSystemService(AudioManager::class.java))
        android.util.Log.i("DEVICEEQ", "current output: ${out.id.substringBefore(':')} '${out.name}'")
        assertTrue(out.id.isNotBlank() && out.name.isNotBlank())
    }
}
