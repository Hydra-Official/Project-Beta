package com.pulse.music.ui.player

import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect

internal data class AudioOutput(val label: String, val icon: ImageVector)

private val mediaAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()

private fun selectedOutput(audio: AudioManager, router: MediaRouter): AudioOutput {
    val route = router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
    val name = route.name.toString().trim()
    // Ask for the music route, since a connected accessory may be idle or used only for calls.
    val device = if (Build.VERSION.SDK_INT >= 33) {
        audio.getAudioDevicesForAttributes(mediaAttributes).firstOrNull()
    } else null
    val product = device?.productName?.toString()?.trim().orEmpty()
        .takeUnless { it == Build.MODEL }.orEmpty()
    return when (device?.type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE ->
            AudioOutput("Phone speaker", Icons.Rounded.Speaker)
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> AudioOutput("Earpiece", Icons.Rounded.Speaker)
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES ->
            AudioOutput("Wired headphones", Icons.Rounded.Headphones)
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY ->
            AudioOutput(product.ifBlank { "USB audio" }, Icons.Rounded.Usb)
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST, AudioDeviceInfo.TYPE_HEARING_AID ->
            AudioOutput(product.ifBlank { name.ifBlank { "Bluetooth audio" } }, Icons.Rounded.BluetoothAudio)
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC ->
            AudioOutput(product.ifBlank { "HDMI audio" }, Icons.Rounded.Tv)
        else -> {
            val icon = when (route.deviceType) {
                MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH -> Icons.Rounded.BluetoothAudio
                MediaRouter.RouteInfo.DEVICE_TYPE_TV -> Icons.Rounded.Tv
                else -> Icons.Rounded.Speaker
            }
            AudioOutput(name.ifBlank { "This device" }, icon)
        }
    }
}

@Composable
internal fun rememberAudioOutput(): AudioOutput {
    val context = LocalContext.current.applicationContext
    val audio = remember(context) { checkNotNull(context.getSystemService(AudioManager::class.java)) }
    val router = remember(context) { checkNotNull(context.getSystemService(MediaRouter::class.java)) }
    var output by remember(context) { mutableStateOf(selectedOutput(audio, router)) }

    LifecycleStartEffect(context) {
        fun refresh() { output = selectedOutput(audio, router) }
        val routes = object : MediaRouter.SimpleCallback() {
            override fun onRouteSelected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) = refresh()
            override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) = refresh()
        }
        val devices = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) = refresh()
            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = refresh()
        }
        router.addCallback(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, routes)
        audio.registerAudioDeviceCallback(devices, null)
        refresh()
        onStopOrDispose {
            audio.unregisterAudioDeviceCallback(devices)
            router.removeCallback(routes)
        }
    }
    return output
}
