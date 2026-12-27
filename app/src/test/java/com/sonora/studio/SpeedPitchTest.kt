package com.sonora.studio

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedPitchTest {
    @Test fun speedsClampAndRound() {
        assertEquals(0.5f, AudioStudioConfig.clampSpeed(0.1f))
        assertEquals(2f, AudioStudioConfig.clampSpeed(9f))
        assertEquals(1.25f, AudioStudioConfig.clampSpeed(1.2501f))
        assertEquals(1f, AudioStudioConfig.clampSpeed(Float.NaN))
    }

    @Test fun labels() {
        assertEquals("1×", AudioStudioConfig.speedLabel(1f))
        assertEquals("1.25×", AudioStudioConfig.speedLabel(1.25f))
        assertEquals("0.9×", AudioStudioConfig.speedLabel(0.9f))
        assertEquals("2×", AudioStudioConfig.speedLabel(2f))
    }

    @Test fun pitchIsARatio() {
        assertEquals(1f, AudioStudioConfig().pitchFactor, 0.0001f)
        assertEquals(2f, AudioStudioConfig(pitchSemitones = 12).pitchFactor, 0.0001f)
        assertEquals(1.0595f, AudioStudioConfig(pitchSemitones = 1).pitchFactor, 0.0001f)
        assertEquals(6, AudioStudioConfig.clampPitch(40))
        assertEquals(-6, AudioStudioConfig.clampPitch(-40))
    }
}
