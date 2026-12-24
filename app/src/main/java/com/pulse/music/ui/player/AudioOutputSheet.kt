package com.pulse.music.ui.player

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.content.Intent
import android.database.ContentObserver
import android.media.AudioManager
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.mediarouter.app.SystemOutputSwitcherDialogController
import com.pulse.music.playback.MultiAudio
import com.pulse.music.playback.MultiState
import com.pulse.music.ui.theme.*
import kotlin.math.roundToInt

private const val MUSIC = AudioManager.STREAM_MUSIC

private val nearbyPermissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)

@RequiresApi(34)
@Composable
private fun ConnectedOutputs(output: AudioOutput, onFallback: () -> Unit) {
    val context = LocalContext.current
    val router = remember(context) { MediaRouter2.getInstance(context) }
    var routes by remember { mutableStateOf<List<MediaRoute2Info>>(emptyList()) }
    var selected by remember { mutableStateOf(router.systemController.selectedRoutes) }
    val fallback by rememberUpdatedState(onFallback)
    LifecycleResumeEffect(router) {
        fun refresh() {
            selected = router.systemController.selectedRoutes
            routes = router.routes.filter { it.isSystemRoute }
        }
        val changes = object : MediaRouter2.RouteCallback() {
            override fun onRoutesUpdated(routes: List<MediaRoute2Info>) = refresh()
        }
        val controller = object : MediaRouter2.ControllerCallback() {
            override fun onControllerUpdated(controller: MediaRouter2.RoutingController) = refresh()
        }
        val transfers = object : MediaRouter2.TransferCallback() {
            override fun onTransfer(oldController: MediaRouter2.RoutingController,
                                    newController: MediaRouter2.RoutingController) = refresh()
            override fun onTransferFailure(requestedRoute: MediaRoute2Info) = fallback()
        }
        val preference = RouteDiscoveryPreference.Builder(listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO), false).build()
        router.registerRouteCallback(context.mainExecutor, changes, preference)
        router.registerControllerCallback(context.mainExecutor, controller)
        router.registerTransferCallback(context.mainExecutor, transfers)
        refresh()
        onPauseOrDispose {
            router.unregisterTransferCallback(transfers)
            router.unregisterControllerCallback(controller)
            router.unregisterRouteCallback(changes)
        }
    }
    if (routes.isEmpty()) DeviceRow(output, true) {}
    routes.forEach { route ->
        val active = selected.any { it.id == route.id }
        val name = route.name.toString()
        val device = when (route.type) {
            MediaRoute2Info.TYPE_BUILTIN_SPEAKER -> AudioOutput("Phone speaker", Icons.Rounded.Speaker)
            MediaRoute2Info.TYPE_BLUETOOTH_A2DP, MediaRoute2Info.TYPE_BLE_HEADSET,
            MediaRoute2Info.TYPE_HEARING_AID -> AudioOutput(name, Icons.Rounded.BluetoothAudio)
            MediaRoute2Info.TYPE_WIRED_HEADPHONES, MediaRoute2Info.TYPE_WIRED_HEADSET ->
                AudioOutput(name, Icons.Rounded.Headphones)
            else -> if (active) output else AudioOutput(name, Icons.Rounded.Speaker)
        }
        DeviceRow(device, active) {
            try {
                router.transferTo(route)
            } catch (_: SecurityException) {
                onFallback()
            }
        }
    }
}

@Composable
private fun DeviceRow(device: AudioOutput, active: Boolean, onSelect: () -> Unit) {
    val tint = if (active) PulseGreen else PulseTextPrimary
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .then(if (active) Modifier.background(PulseSurfaceElevated) else Modifier)
            .selectable(active, role = Role.RadioButton) { if (!active) onSelect() }
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(device.icon, null, tint = tint)
        Text(device.label, Modifier.weight(1f), color = tint, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (active) Icon(Icons.Rounded.Check, null, tint = PulseGreen)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioOutputSheet(output: AudioOutput, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val audio = remember(context) { checkNotNull(context.getSystemService(AudioManager::class.java)) }
    val multi by MultiAudio.settings.collectAsStateWithLifecycle()
    var checking by remember(multi.devices) { mutableStateOf(false) }
    LaunchedEffect(multi.devices, multi.enabled) {
        if (!multi.enabled && multi.devices.size > 1) {
            checking = true
            try {
                MultiAudio.check(multi.devices)
            } finally {
                checking = false
            }
        }
    }
    fun hasAccess() = Build.VERSION.SDK_INT >= 34 && nearbyPermissions.all {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }
    var allowed by remember { mutableStateOf(hasAccess()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        allowed = hasAccess()
    }
    LifecycleResumeEffect(context) {
        allowed = hasAccess()
        onPauseOrDispose {}
    }

    fun moreDevices() {
        if (SystemOutputSwitcherDialogController.showDialog(context)) return
        try {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Audio output settings unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PulseSurface,
        contentColor = PulseTextPrimary,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Audio output", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close audio output") }
            }
            Spacer(Modifier.height(12.dp))
            if (checking && multi.supported.isEmpty()) {
                Text("Checking connected outputs…", Modifier.padding(12.dp),
                    color = PulseTextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
            if (multi.supported.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.SpeakerGroup, null, tint = PulseGreen)
                    Text("Multi Audio", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    if (multi.enabled) {
                        TextButton(onClick = { MultiAudio.select(null) }) {
                            Text("Turn off", color = PulseGreen)
                        }
                    }
                }
                if (multi.switchFailed) {
                    Text("Couldn't switch outputs. Tap a pairing to try again.",
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = PulseTextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                for (group in multi.supported.sortedByDescending { it.devices.size }) {
                    val active = group == multi.active
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (active) PulseGreen.copy(alpha = .12f) else PulseSurfaceElevated)
                            .selectable(active, role = Role.RadioButton) { MultiAudio.select(group) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(group.label, Modifier.weight(1f), color = if (active) PulseGreen else PulseTextPrimary,
                            style = MaterialTheme.typography.bodyMedium)
                        if (active) Icon(Icons.Rounded.Check, null, tint = PulseGreen)
                        else Icon(Icons.Rounded.Add, null, tint = PulseTextSecondary)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                if (!multi.enabled) {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = PulseOutline)
                    Text("Single output", Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall)
                }
            }
            if (multi.enabled) {
                MultiControls(multi)
            } else if (Build.VERSION.SDK_INT >= 34 && allowed) {
                ConnectedOutputs(output, ::moreDevices)
            } else {
                DeviceRow(output, true) {}
                if (Build.VERSION.SDK_INT >= 34) {
                    TextButton(onClick = { request.launch(nearbyPermissions) }) {
                        Text("Show connected devices", color = PulseGreen)
                    }
                }
            }
            if (!multi.enabled) Row(
                Modifier.fillMaxWidth().clickable(onClick = ::moreDevices).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Rounded.Devices, null, tint = PulseTextSecondary)
                Text("More devices", Modifier.weight(1f), color = PulseTextSecondary)
                Icon(Icons.Rounded.ChevronRight, null, tint = PulseTextSecondary)
            }
            if (!multi.enabled) {
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = PulseOutline)
                key(output) { MediaVolume(audio) }
            }
        }
    }
}

@Composable
private fun MultiControls(state: MultiState) {
    val group = state.active ?: return
    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = PulseOutline)
    group.devices.forEach { device ->
        Level(device.name, state.gain(device)) { MultiAudio.level(device, it) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Auto sync", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Switch(checked = state.autoSync, onCheckedChange = MultiAudio::setAutoSync,
            modifier = Modifier.semantics { contentDescription = "Auto sync" },
            colors = SwitchDefaults.colors(checkedTrackColor = PulseGreen))
    }
    if (state.autoSync) return
    group.others.forEach { device ->
        var delay by remember(group, device.id) { mutableFloatStateOf(state.delayMs(device).toFloat()) }
        val label = device.name + " delay"
        Text("$label · ${delay.roundToInt()} ms", style = MaterialTheme.typography.titleSmall)
        Slider(value = delay, valueRange = 0f..400f, onValueChange = { delay = it },
            onValueChangeFinished = { MultiAudio.setDelay(device, delay.roundToInt()) },
            modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun Level(label: String, level: Float, change: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${(level * 100).roundToInt()}%", color = PulseTextSecondary)
    }
    Slider(value = level, onValueChange = change,
        modifier = Modifier.semantics { contentDescription = "$label volume" })
}

@Composable
private fun MediaVolume(audio: AudioManager) {
    val context = LocalContext.current
    val max = remember(audio) { audio.getStreamMaxVolume(MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(MUSIC)) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    val value = dragging ?: volume.toFloat()
    LifecycleResumeEffect(audio) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { volume = audio.getStreamVolume(MUSIC) }
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        volume = audio.getStreamVolume(MUSIC)
        onPauseOrDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Media volume", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(if (audio.isVolumeFixed) "Fixed" else "${(value * 100 / max).roundToInt()}%",
            color = PulseTextSecondary, style = MaterialTheme.typography.labelLarge)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (value < .5f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeDown, null)
        Slider(
            modifier = Modifier.weight(1f).semantics { contentDescription = "Media volume" },
            value = value,
            valueRange = 0f..max.toFloat(),
            enabled = !audio.isVolumeFixed,
            onValueChange = { next ->
                dragging = next
                if (next.roundToInt() != volume) {
                    try {
                        audio.setStreamVolume(MUSIC, next.roundToInt(), 0)
                        volume = audio.getStreamVolume(MUSIC)
                    } catch (_: SecurityException) {
                        dragging = null
                        Toast.makeText(context, "Volume is restricted by your phone", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onValueChangeFinished = {
                dragging = null
                volume = audio.getStreamVolume(MUSIC)
            },
            colors = SliderDefaults.colors(thumbColor = PulseGreen, activeTrackColor = PulseGreen,
                inactiveTrackColor = PulseOutline),
        )
        Icon(Icons.Rounded.VolumeUp, null)
    }
}
