package com.sonora.auto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarStartPolicyTest {
    @Test fun startsWhenQuietAndOnBluetooth() = assertTrue(CarStartPolicy.shouldStart(false, true, 100_000L, null))
    @Test fun neverOverMusicAlreadyPlaying() = assertFalse(CarStartPolicy.shouldStart(true, true, 100_000L, null))
    @Test fun neverOutOfThePhoneSpeaker() = assertFalse(CarStartPolicy.shouldStart(false, false, 100_000L, null))
    @Test fun oneStartPerConnection() {
        assertFalse(CarStartPolicy.shouldStart(false, true, 130_000L, 100_000L))
        assertTrue(CarStartPolicy.shouldStart(false, true, 160_000L, 100_000L))
    }
}
