package com.pulse.music.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import com.pulse.music.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class OutputDevice(val info: AudioDeviceInfo, val name: String, val wireless: Boolean = false) {
    val id = info.id
    val speaker = info.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    val key = "${info.type}:$name"
}

internal data class OutputGroup(val devices: List<OutputDevice>) {
    val primary = devices.first()
    val others = devices.drop(1)
    val label = devices.joinToString(" + ") { it.name }
    val types = devices.joinToString("+") { it.info.type.toString() }
}

internal data class MultiState(
    val devices: List<OutputDevice> = emptyList(),
    val supported: List<OutputGroup> = emptyList(),
    val active: OutputGroup? = null,
    val requestId: Long = 0,
    val selectedAt: Long = 0,
    val switchFailed: Boolean = false,
    val autoSync: Boolean = true,
    val levels: Map<Int, Float> = emptyMap(),
    val delays: Map<Int, Int> = emptyMap(),
) {
    val enabled get() = active != null
    fun gain(device: OutputDevice) = levels[device.id] ?: if (device.speaker) .5f else 1f
    fun delayMs(device: OutputDevice) = if (autoSync) 0 else delays[device.id] ?: 0
}

private fun describe(device: AudioDeviceInfo): OutputDevice? = when (device.type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputDevice(device, "Phone speaker")
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> OutputDevice(device, "Wired headset")
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> OutputDevice(device, "Wired headphones")
    AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY ->
        OutputDevice(device, device.productName.toString().ifBlank { "USB audio" })
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER ->
        OutputDevice(device, device.productName.toString().ifBlank { "Bluetooth" }, wireless = true)
    else -> null
}

// Test groups independently. Two pairs working does not imply that their union works.
internal fun <T> outputCombinations(items: List<T>, size: Int): Sequence<List<T>> = sequence {
    if (size == 0) yield(emptyList())
    else for (index in 0..items.size - size) {
        for (tail in outputCombinations(items.drop(index + 1), size - 1)) yield(listOf(items[index]) + tail)
    }
}

internal object MultiAudio : AudioDeviceCallback() {
    private val state = MutableStateFlow(MultiState())
    val settings = state.asStateFlow()
    private var manager: AudioManager? = null
    private var context: Context? = null
    private val lock = Mutex()
    private val retryProbeAt = mutableMapOf<OutputGroup, Long>()

    fun start(context: Context) {
        this.context = context.applicationContext
        manager = context.getSystemService(AudioManager::class.java)
        manager?.registerAudioDeviceCallback(this, null)
        refresh()
    }

    fun stop() {
        manager?.unregisterAudioDeviceCallback(this)
        manager = null
        context = null
        retryProbeAt.clear()
        state.value = MultiState()
    }

    override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) = refresh()
    override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = refresh()

    private fun refresh() {
        val devices = manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.mapNotNull(::describe)
            ?.distinctBy { it.id }
            ?.sortedWith(compareByDescending<OutputDevice> { it.wireless }.thenBy { it.id }) ?: return
        if (devices == state.value.devices) return
        retryProbeAt.clear()
        state.value = MultiState(devices)
    }

    private fun preferences() = context?.getSharedPreferences("output_sync", Context.MODE_PRIVATE)
    private fun autoKey(group: OutputGroup) = "auto/" + group.devices.joinToString("/") { it.key }
    private fun delayKey(group: OutputGroup, device: OutputDevice) =
        if (group.primary.wireless && device.speaker) group.primary.name else group.primary.key + "/" + device.key

    fun select(group: OutputGroup?) {
        val now = SystemClock.elapsedRealtime()
        val auto = group?.let { preferences()?.getBoolean(autoKey(it), true) } ?: true
        val delays = group?.others?.associate { device ->
            device.id to (preferences()?.getInt(delayKey(group, device), 0) ?: 0).coerceIn(0, 400)
        }.orEmpty()
        state.update { current ->
            if (group == null || current.supported.any { it === group }) current.copy(
                active = group, delays = delays, autoSync = auto, requestId = current.requestId + 1,
                selectedAt = now, switchFailed = false,
            )
            else current
        }
    }

    fun level(device: OutputDevice, value: Float) = state.update {
        it.copy(levels = it.levels + (device.id to value.coerceIn(0f, 1f)))
    }

    fun setAutoSync(enabled: Boolean) {
        val group = state.value.active ?: return
        state.update { if (it.active === group) it.copy(autoSync = enabled) else it }
        preferences()?.edit()?.putBoolean(autoKey(group), enabled)?.apply()
    }

    fun setDelay(device: OutputDevice, ms: Int) {
        val group = state.value.active ?: return
        val value = ms.coerceIn(0, 400)
        state.update { it.copy(delays = it.delays + (device.id to value)) }
        preferences()?.edit()?.putInt(delayKey(group, device), value)?.apply()
    }

    // A playback error is not a capability check. A late error for A must also
    // leave a newer selection alone, even after switching A -> B -> A.
    fun switchFailed(request: MultiState) = state.update {
        if (it.active != null && it.active === request.active && it.requestId == request.requestId)
            it.copy(active = null, delays = emptyMap(), switchFailed = true)
        else it
    }

    suspend fun check(devices: List<OutputDevice>) = lock.withLock {
        // Probe only connected outputs, off the main thread, while the picker is visible.
        for (size in 2..devices.size) {
            var passed = false
            for (members in outputCombinations(devices, size)) {
                if (state.value.devices !== devices || state.value.enabled) return@withLock
                val group = OutputGroup(members)
                if (group in state.value.supported) {
                    passed = true
                    continue
                }
                if (SystemClock.elapsedRealtime() < (retryProbeAt[group] ?: 0L)) continue
                val supported = withContext(Dispatchers.IO) {
                    tryProbe(group) ?: run {
                        delay(450)
                        if (state.value.devices !== devices || state.value.enabled) return@withContext null
                        tryProbe(group)
                    }
                } ?: continue
                if (state.value.devices !== devices || state.value.enabled) return@withLock
                if (supported) {
                    retryProbeAt.remove(group)
                    passed = true
                    state.update { it.copy(supported = it.supported + group) }
                } else {
                    retryProbeAt[group] = SystemClock.elapsedRealtime() + 30_000
                }
                if (BuildConfig.DEBUG) Log.d("BetaMulti", "Probe ${group.types}: $supported")
            }
            if (!passed) break
        }
    }

    // Android can invalidate an AudioTrack during routing. An interrupted
    // probe gives no verdict and should never enter the negative cache.
    private suspend fun tryProbe(group: OutputGroup): Boolean? = try {
        probe(group)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: RuntimeException) {
        if (BuildConfig.DEBUG) Log.w("BetaMulti", "Probe interrupted: ${group.types}", error)
        null
    }

    private suspend fun probe(group: OutputGroup): Boolean? {
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val silence = ByteArray(48000)
        val tracks = mutableListOf<AudioTrack>()
        val last = IntArray(group.devices.size)
        try {
            for (device in group.devices) {
                val track = AudioTrack.Builder().setAudioFormat(format).setAudioAttributes(attributes)
                    .setBufferSizeInBytes(silence.size).build()
                tracks.add(track)
                track.setVolume(0f)
                if (!track.setPreferredDevice(device.info)) return false
                if (track.write(silence, 0, silence.size, AudioTrack.WRITE_NON_BLOCKING) < 0) return null
            }
            tracks.forEach { it.play() }
            var valid = 0
            repeat(12) { sample ->
                delay(85)
                var matches = true
                for ((i, track) in tracks.withIndex()) {
                    val position = track.playbackHeadPosition
                    if (track.routedDevice?.id != group.devices[i].id || position <= last[i]) matches = false
                    last[i] = position
                    if (track.write(silence, 0, silence.size, AudioTrack.WRITE_NON_BLOCKING) < 0) return null
                }
                valid = if (matches) valid + 1 else 0
                if (valid >= 5 && sample >= 6) return true
            }
            if (BuildConfig.DEBUG) Log.d("BetaMulti", "Requested ${group.types}, routed " +
                tracks.joinToString("+") { it.routedDevice?.type.toString() })
            return false
        } finally {
            tracks.forEach { it.release() }
        }
    }
}
