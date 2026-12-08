package com.pulse.music.ui.library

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
import com.pulse.music.ui.theme.PulseError
import com.pulse.music.ui.theme.PulseSurface

@Composable
fun ImportPlaylistDialog(
    state: PlaylistImportState,
    onImport: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
) {
    var link by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val result = state as? PlaylistImportState.Complete
    val canEnterLink = state == PlaylistImportState.Ready || state is PlaylistImportState.Failed
    val canDismiss = state != PlaylistImportState.Saving
    AlertDialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        containerColor = PulseSurface,
        title = { Text(if (result == null) "Import Spotify playlist" else result.playlist.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (state) {
                    PlaylistImportState.Ready, is PlaylistImportState.Failed -> {
                        Text("Paste a link to a Spotify playlist anyone can open.")
                        OutlinedTextField(
                            value = link,
                            onValueChange = { link = it.take(2048) },
                            label = { Text("Spotify playlist link") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state is PlaylistImportState.Failed) {
                            Text(state.message, color = PulseError)
                        }
                    }
                    PlaylistImportState.Reading -> {
                        Text("Reading playlist…")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is PlaylistImportState.Matching -> {
                        Text("Matching songs · ${state.processed} of ${state.total}")
                        LinearProgressIndicator(
                            progress = { state.processed.toFloat() / state.total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PlaylistImportState.Saving -> {
                        Text("Saving playlist…")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is PlaylistImportState.Complete -> {
                        val playlist = state.playlist
                        val count = playlist.tracks.size
                        Text("Imported $count ${if (count == 1) "song" else "songs"} into Your Library.")
                        if (playlist.unmatched > 0) Text("Couldn’t match ${playlist.unmatched} in the catalog.")
                        if (playlist.unsupported > 0) Text("Skipped ${playlist.unsupported} unavailable or non-song items.")
                        if (playlist.duplicates > 0) Text("Skipped ${playlist.duplicates} duplicate matches.")
                        when (val inaccessible = playlist.inaccessible) {
                            null -> Text("Spotify may only show the first 100 items of this playlist.")
                            0 -> Unit
                            else -> Text("Spotify didn’t expose $inaccessible items through the public link.")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (result != null) {
                Button(onClick = {
                    onDismiss()
                    onOpenPlaylist(result.playlistId)
                }) { Text("Open playlist") }
            } else if (canEnterLink) {
                Button(
                    enabled = link.isNotBlank(),
                    onClick = {
                        focusManager.clearFocus()
                        onImport(link)
                    },
                ) { Text("Import") }
            }
        },
        dismissButton = {
            if (canDismiss) {
                TextButton(onClick = onDismiss) { Text(if (result != null) "Done" else "Cancel") }
            }
        },
    )
}
