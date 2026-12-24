package com.pulse.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulse.music.ui.components.LocalBottomChromePadding

@Composable
internal fun ReleaseNotes(update: AndroidRelease, message: String) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (update.notes.isNotBlank()) {
            Text("What’s new", fontWeight = FontWeight.Bold)
            Text(update.notes)
        }
        Text(message)
    }
}

@Composable
private fun UpdateSwitch(label: String, hint: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
internal fun UpdateSettings(updates: UpdateViewModel, playing: Boolean, onBack: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(theme.background).statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = LocalBottomChromePadding.current + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = theme.onBackground)
            }
            Text("Settings", style = MaterialTheme.typography.headlineSmall, color = theme.onBackground)
        }
        Text("App updates", style = MaterialTheme.typography.titleLarge, color = theme.onBackground)
        Surface(shape = RoundedCornerShape(16.dp), color = theme.surfaceVariant) {
            Column {
                UpdateSwitch("Automatic updates", "Check and download when Beta opens. You choose when to install.",
                    updates.automatic, updates::changeAutomatic)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = theme.outline)
                UpdateSwitch("Wi-Fi only", "Use Wi-Fi for downloads. Turn off to allow mobile data.",
                    updates.wifiOnly, updates::changeWifi)
            }
        }
        Surface(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Current version  •  Beta ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold)
                val update = updates.release
                val status = updates.status
                Text(when (status) {
                    UpdateStatus.IDLE -> "Check for a newer version of Beta."
                    UpdateStatus.CHECKING -> "Checking for updates…"
                    UpdateStatus.CURRENT -> "Beta is up to date."
                    UpdateStatus.AVAILABLE -> "Beta ${update?.versionName} is available."
                    UpdateStatus.WAITING_WIFI -> "Waiting for Wi-Fi to download Beta ${update?.versionName}."
                    UpdateStatus.DOWNLOADING -> "Downloading and verifying Beta ${update?.versionName}…"
                    UpdateStatus.READY -> if (playing) "Update ready. Pause playback to install." else "Beta ${update?.versionName} is ready to install."
                    UpdateStatus.CHECK_FAILED -> "Couldn’t check for updates. Try again later."
                    UpdateStatus.DOWNLOAD_FAILED -> "Couldn’t download or verify this update. Try again later."
                }, color = theme.onSurfaceVariant)
                if (updates.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (update != null && status != UpdateStatus.CHECK_FAILED && status != UpdateStatus.CHECKING) {
                    if (update.notes.isNotBlank()) {
                        Text("What’s new in ${update.versionName}", fontWeight = FontWeight.Bold)
                        Text(update.notes)
                    }
                    when (status) {
                        UpdateStatus.READY -> Button({ updates.prompt = true }, enabled = !playing) { Text("Review and install") }
                        UpdateStatus.AVAILABLE, UpdateStatus.DOWNLOAD_FAILED ->
                            Button({ updates.download() }) { Text("Download update") }
                        else -> Unit
                    }
                }
                OutlinedButton({ updates.checkUpdates(manual = true) }, enabled = !updates.busy) {
                    Text("Check for updates")
                }
            }
        }
    }
}
