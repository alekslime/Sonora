package com.sonora.studio

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceEqTest {
    private val speaker = OutputDevice("speaker", "Phone speaker")
    private val car = OutputDevice("bt:aa:bb", "Corolla")
    private val flat = AudioStudioConfig()
    private val bassy = flat.copy(bands = List(10) { if (it < 3) 6f else 0f }, presetName = "Bass", preampDb = 2f)
    private val loud = flat.copy(preampDb = 20f, extraBoost = true, presetName = "Car")

    @Test
    fun carGetsItsOwnToneAndTheSharedOneComesBack() {
        var s = DeviceEqState().switchTo(speaker, bassy).first
        s = s.switchTo(car, bassy).first
        s = s.rememberCurrent(bassy)
        s = s.edited(loud)
        val (home, toSpeaker) = s.switchTo(speaker, loud)
        assertEquals(Tone.of(bassy), Tone.of(toSpeaker!!))
        val (_, toCar) = home.switchTo(car, toSpeaker)
        assertEquals(Tone.of(loud), Tone.of(toCar!!))
    }

    @Test
    fun devicesWithoutTheirOwnShareOneTone() {
        val headphones = OutputDevice("wired", "Wired headphones")
        var s = DeviceEqState().switchTo(speaker, flat).first
        s = s.edited(bassy)
        val (next, change) = s.switchTo(headphones, bassy)
        assertNull(change)
        assertEquals(Tone.of(bassy), next.shared)
    }

    @Test
    fun coldStartInTheCarKeepsTheSharedTone() {
        val saved = DeviceEqState(profiles = mapOf(car.id to Tone.of(loud)), names = mapOf(car.id to "Corolla"), shared = Tone.of(bassy))
        val (s, change) = saved.switchTo(car, loud)
        assertNull(change)
        assertEquals(Tone.of(bassy), s.shared)
        assertEquals(Tone.of(bassy), Tone.of(s.switchTo(speaker, loud).second!!))
    }

    @Test
    fun forgettingFallsBackToShared() {
        var s = DeviceEqState().switchTo(speaker, bassy).first.switchTo(car, bassy).first.rememberCurrent(bassy).edited(loud)
        val (after, applied) = s.forgetCurrent(loud)
        assertEquals(Tone.of(bassy), Tone.of(applied!!))
        assertEquals(false, after.hasOwn(car))
    }

    @Test
    fun savedStateRoundTrips() {
        val s = DeviceEqState(profiles = mapOf(car.id to Tone.of(loud)), names = mapOf(car.id to "Corolla"), shared = Tone.of(bassy))
        assertEquals(s, DeviceEqState.decode(DeviceEqState.encode(s)))
        assertEquals(DeviceEqState(), DeviceEqState.decode("junk\np\u001Fonly"))
    }

    @Test
    fun bluetoothWinsOverTheSpeaker() {
        val picked = DeviceEqState.pick(
            listOf(
                Triple(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "", ""),
                Triple(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Corolla", "AA:BB"),
            ),
            "Phone speaker",
        )
        assertEquals(OutputDevice("bt:aa:bb", "Corolla"), picked)
        assertEquals("speaker", DeviceEqState.pick(listOf(Triple(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "", "")), "Phone speaker").id)
    }
}
