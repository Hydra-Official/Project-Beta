package com.pulse.music.ui.library

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import com.pulse.music.ui.theme.PulseGreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pulse.music.ui.theme.PulseSurface

@Composable
fun ImportPlaylistDialog(
    onImport: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var link by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PulseSurface,
        title = { Text("Import Spotify playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Paste a public playlist link. You can keep browsing during import.")
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it.take(2048) },
                    label = { Text("Spotify playlist link") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(enabled = link.isNotBlank(), onClick = {
                focusManager.clearFocus()
                onImport(link.trim())
            }) { Text("Import") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun ImportProgress(state: PlaylistImportState, close: () -> Unit, open: (Long) -> Unit) {
    if (state == PlaylistImportState.Ready) return
    val label = when (state) {
        PlaylistImportState.Reading -> "Reading playlist…"
        is PlaylistImportState.Matching -> "Matching songs · ${state.processed} of ${state.total}"
        PlaylistImportState.Saving -> "Saving playlist…"
        is PlaylistImportState.Complete -> with(state.playlist) {
            buildString {
                append("Imported $name · ${tracks.size} songs")
                if (unmatched > 0) append(" · $unmatched need a match")
                if (unsupported > 0) append(" · $unsupported skipped")
                if (inaccessible == null) append(" · Spotify may limit results to 100 songs")
                else if (inaccessible > 0) append(" · $inaccessible omitted")
            }
        }
        is PlaylistImportState.Failed -> state.message
        PlaylistImportState.Ready -> return
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        color = PulseSurface, shape = RoundedCornerShape(12.dp), shadowElevation = 6.dp,
    ) {
        Column {
            Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f).padding(vertical = 10.dp), style = MaterialTheme.typography.bodySmall)
                if (state is PlaylistImportState.Complete) {
                    TextButton(onClick = { close(); open(state.playlistId) }) { Text("Open") }
                }
                if (state != PlaylistImportState.Saving) {
                    TextButton(onClick = close) {
                        Text(if (state is PlaylistImportState.Complete || state is PlaylistImportState.Failed) "Dismiss" else "Cancel")
                    }
                }
            }
            when (state) {
                is PlaylistImportState.Matching -> LinearProgressIndicator(
                    progress = { state.processed.toFloat() / state.total.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth(), color = PulseGreen,
                )
                PlaylistImportState.Reading, PlaylistImportState.Saving ->
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = PulseGreen)
                else -> Unit
            }
        }
    }
}
