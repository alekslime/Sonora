package com.sonora.studio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/** Where the music is going: a stable [id] for remembering, and a [name] to show. */
data class OutputDevice(val id: String, val name: String)

/** The part of Studio that belongs to a speaker: EQ, preset and preamp. */
data class Tone(
    val eqEnabled: Boolean,
    val bands: List<Float>,
    val presetName: String,
    val preampDb: Float,
    val extraBoost: Boolean,
) {
    fun applyTo(config: AudioStudioConfig) = config.copy(
        eqEnabled = eqEnabled,
        bands = bands,
        presetName = presetName,
        preampDb = AudioStudioConfig.clampPreamp(preampDb, extraBoost),
        extraBoost = extraBoost,
    )

    companion object {
        fun of(c: AudioStudioConfig) = Tone(c.eqEnabled, c.bands, c.presetName, c.preampDb, c.extraBoost)
    }
}

/**
 * Pure per-device EQ rules. Devices in [profiles] have their own tone;
 * every other output shares one, kept in [shared] while a remembered
 * device plays so it comes back when that device goes.
 */
data class DeviceEqState(
    val profiles: Map<String, Tone> = emptyMap(),
    val names: Map<String, String> = emptyMap(),
    val shared: Tone? = null,
    val current: OutputDevice? = null,
) {
    fun hasOwn(device: OutputDevice?) = device != null && device.id in profiles

    /** The output changed: the new state and, when the sound should change, the config to use. */
    fun switchTo(device: OutputDevice, config: AudioStudioConfig): Pair<DeviceEqState, AudioStudioConfig?> {
        if (device.id == current?.id) return copy(current = device) to null
        val leaving = Tone.of(config)
        // Whatever was playing keeps what it sounded like. On a cold start
        // nothing was: the saved Studio may be the car's, so the shared
        // tone is kept (hand edits keep it current anyway).
        val stash = when {
            current == null -> if (shared == null) copy(shared = leaving) else this
            hasOwn(current) -> copy(profiles = profiles + (current.id to leaving))
            else -> copy(shared = leaving)
        }
        val next = stash.copy(current = device)
        val tone = next.profiles[device.id] ?: next.shared
        val changed = tone?.takeIf { it != leaving }?.applyTo(config)
        return next to changed
    }

    /** Studio was edited: it belongs to the playing device's profile, or to the shared one. */
    fun edited(config: AudioStudioConfig): DeviceEqState {
        val tone = Tone.of(config)
        return if (hasOwn(current)) copy(profiles = profiles + (current!!.id to tone)) else copy(shared = tone)
    }

    /** The playing device gets its own tone, starting from what plays now. */
    fun rememberCurrent(config: AudioStudioConfig): DeviceEqState {
        val device = current ?: return this
        return copy(
            profiles = profiles + (device.id to Tone.of(config)),
            names = names + (device.id to device.name),
            shared = shared ?: Tone.of(config),
        )
    }

    /** The playing device goes back to the shared tone; returns the config to use. */
    fun forgetCurrent(config: AudioStudioConfig): Pair<DeviceEqState, AudioStudioConfig?> {
        val device = current ?: return this to null
        val next = copy(profiles = profiles - device.id, names = names - device.id)
        return next to next.shared?.applyTo(config)
    }

    companion object {
        private const val FIELD = '\u001F'

        fun encode(state: DeviceEqState): String = buildList {
            state.shared?.let { add("s$FIELD${tone(it)}") }
            state.profiles.forEach { (id, t) -> add("p$FIELD${scrub(id)}$FIELD${scrub(state.names[id] ?: id)}$FIELD${tone(t)}") }
        }.joinToString("\n")

        fun decode(raw: String?): DeviceEqState {
            if (raw.isNullOrBlank()) return DeviceEqState()
            var out = DeviceEqState()
            raw.split("\n").forEach { line ->
                val f = line.split(FIELD)
                when {
                    f[0] == "s" && f.size == 6 -> parseTone(f.drop(1))?.let { out = out.copy(shared = it) }
                    f[0] == "p" && f.size == 8 -> parseTone(f.drop(3))?.let {
                        out = out.copy(profiles = out.profiles + (f[1] to it), names = out.names + (f[1] to f[2]))
                    }
                }
            }
            return out
        }

        private fun tone(t: Tone) = listOf(
            if (t.eqEnabled) "1" else "0",
            t.bands.joinToString(","),
            scrub(t.presetName),
            t.preampDb.toString(),
            if (t.extraBoost) "1" else "0",
        ).joinToString(FIELD.toString())

        private fun parseTone(f: List<String>): Tone? {
            val bands = f[1].split(",").mapNotNull { it.toFloatOrNull() }
            if (bands.size != AudioStudioConfig.BAND_COUNT) return null
            val preamp = f[3].toFloatOrNull() ?: return null
            return Tone(f[0] == "1", bands.map { AudioStudioConfig.clampDb(it) }, f[2], preamp, f[4] == "1")
        }

        private fun scrub(text: String) = text.replace(FIELD, ' ').replace('\n', ' ')

        /** Media's output among the connected ones: Bluetooth and the car first, the speaker last. */
        fun pick(devices: List<Triple<Int, String, String>>, speakerName: String): OutputDevice {
            val ranked = devices.sortedBy { (type, _, _) -> rank(type) }
            val best = ranked.firstOrNull { rank(it.first) < 99 } ?: return OutputDevice("speaker", speakerName)
            return describe(best.first, best.second, best.third, speakerName)
        }

        fun describe(type: Int, product: String, address: String, speakerName: String): OutputDevice {
            val label = product.trim()
            return when (type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST,
                -> OutputDevice("bt:" + address.ifBlank { label }.lowercase(), label.ifBlank { OutputRoutes.typeName(type) })
                AudioDeviceInfo.TYPE_BUS -> OutputDevice("car", label.ifBlank { "Car" })
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY,
                -> OutputDevice("usb:" + label.lowercase(), label.ifBlank { OutputRoutes.typeName(type) })
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_AUX_LINE,
                -> OutputDevice("wired", OutputRoutes.typeName(type))
                AudioDeviceInfo.TYPE_HDMI -> OutputDevice("hdmi", label.ifBlank { "HDMI" })
                else -> OutputDevice("speaker", speakerName)
            }
        }

        private fun rank(type: Int): Int = when (type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST,
            -> 0
            AudioDeviceInfo.TYPE_BUS -> 1
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> 2
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 3
            AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL, AudioDeviceInfo.TYPE_AUX_LINE -> 4
            AudioDeviceInfo.TYPE_HDMI -> 5
            else -> 99
        }
    }
}

/**
 * Per-device EQ, live. Watches the audio outputs (from the playback
 * service, so it works in the car with the screen off) and swaps the
 * Studio tone when the output changes; [onApply] pushes a new config to
 * the players and saves it.
 */
object DeviceEq {
    var state by mutableStateOf(DeviceEqState())
        private set

    private var manager: AudioManager? = null
    private var callback: AudioDeviceCallback? = null
    private var speakerName = "Phone speaker"
    private var onApply: (AudioStudioConfig) -> Unit = {}
    var onSave: (DeviceEqState) -> Unit = {}

    private val bootScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    /**
     * Once per process, after the saved Studio is loaded (else defaults
     * would be taken for the shared tone). A new tone goes to the
     * players through the session, is saved, and shows in Studio.
     */
    fun boot(app: Context) {
        bootScope.launch {
            com.sonora.nowplaying.StoreBoot.ensure(app)
            load(com.sonora.data.SonoraPrefs.loadDeviceEq(app))
            onSave = { s -> bootScope.launch { com.sonora.data.SonoraPrefs.saveDeviceEq(app, s) } }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                start(app, com.sonora.i18n.tr(com.sonora.R.string.out_speaker)) { config ->
                    AudioStudioStore.replace(config)
                    if (com.sonora.playback.PlaybackOrchestrator.state != null) {
                        com.sonora.playback.ServiceEngine.get(app).sendStudio(config)
                    }
                    bootScope.launch { com.sonora.data.SonoraPrefs.saveStudio(app, config) }
                }
            }
        }
    }

    fun load(saved: DeviceEqState) {
        state = saved.copy(current = state.current)
    }

    /** Starts watching outputs; the first callback reports what is connected now. */
    fun start(context: Context, speaker: String, apply: (AudioStudioConfig) -> Unit) {
        stop()
        speakerName = speaker
        onApply = apply
        val am = context.getSystemService(AudioManager::class.java) ?: return
        manager = am
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
        }
        callback = cb
        am.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
    }

    fun stop() {
        callback?.let { runCatching { manager?.unregisterAudioDeviceCallback(it) } }
        callback = null
    }

    /** What media plays through right now. */
    fun currentOutput(am: AudioManager): OutputDevice {
        val routed = if (Build.VERSION.SDK_INT >= 33) {
            runCatching {
                am.getAudioDevicesForAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build(),
                )
            }.getOrNull().orEmpty()
        } else {
            emptyList()
        }
        val candidates = routed.ifEmpty {
            runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }.getOrDefault(emptyList())
        }
        val list = candidates.map { d ->
            val address = if (Build.VERSION.SDK_INT >= 28) runCatching { d.address }.getOrDefault("") else ""
            Triple(d.type, d.productName?.toString().orEmpty(), address)
        }
        return DeviceEqState.pick(list, speakerName)
    }

    fun refresh() {
        val am = manager ?: return
        val device = currentOutput(am)
        val (next, config) = state.switchTo(device, AudioStudioStore.config)
        state = next
        onSave(next)
        if (config != null) onApply(config)
    }

    /** Studio changed by hand: remember it for the right device. */
    fun edited(config: AudioStudioConfig) {
        val next = state.edited(config)
        if (next != state) {
            state = next
            onSave(next)
        }
    }

    fun setOwn(on: Boolean) {
        val config = AudioStudioStore.config
        if (on) {
            state = state.rememberCurrent(config)
        } else {
            val (next, applied) = state.forgetCurrent(config)
            state = next
            applied?.let { onApply(it) }
        }
        onSave(state)
    }
}
