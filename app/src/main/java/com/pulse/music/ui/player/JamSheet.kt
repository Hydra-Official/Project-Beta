package com.pulse.music.ui.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.playback.jam.JamState
import com.pulse.music.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JamSheet(
    state: JamState,
    onCreate: () -> Unit,
    onJoin: (String) -> Unit,
    onLeave: () -> Unit,
    onChoose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val green = ButtonDefaults.buttonColors(containerColor = PulseGreen, contentColor = PulseAccentInk)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PulseSurface,
        contentColor = PulseTextPrimary,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Groups, null, tint = PulseGreen, modifier = Modifier.size(32.dp))
                Text(when {
                    state.hosting -> "Your Jam"
                    state.guest -> "In a Jam"
                    else -> "Listen together"
                }, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close Jam") }
            }
            when {
                state.connecting -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = PulseGreen)
                    TextButton(onClick = onLeave) { Text("Cancel", color = PulseTextPrimary) }
                }
                state.active -> {
                    val code = state.code.chunked(4).joinToString(" ")
                    Text(if (state.phones == 1) "Waiting for friends to join" else "${state.phones} phones connected",
                        color = PulseGreen, fontWeight = FontWeight.Bold)
                    Column(Modifier.fillMaxWidth().background(PulseSurfaceElevated, RoundedCornerShape(18.dp))
                        .padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Invite code", color = PulseTextSecondary)
                        Text(code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextButton(onClick = {
                                context.getSystemService(ClipboardManager::class.java)
                                    ?.setPrimaryClip(ClipData.newPlainText("Jam", code))
                                Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                            }) { Text("Copy code", color = PulseGreen) }
                            TextButton(onClick = {
                                val invite = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Join my Beta Jam on the same Wi-Fi or hotspot. Open Jam and enter $code")
                                }
                                context.startActivity(Intent.createChooser(invite, "Share Jam code"))
                            }) { Text("Share", color = PulseGreen) }
                        }
                    }
                    Text(state.message ?: "Everyone can play, pause and seek. For other songs, load the same song on both phones before joining.",
                        color = PulseTextSecondary)
                    if (state.hosting) {
                        Button(onClick = onChoose, modifier = Modifier.fillMaxWidth(), colors = green) {
                            Text("Choose on-device music", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(onClick = { onLeave(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.hosting) "End Jam for everyone" else "Leave Jam", color = PulseTextPrimary)
                    }
                }
                else -> {
                    Text("Connect phones to the same Wi-Fi or hotspot. On-device songs play from the host. For other songs, start the same song on each phone before joining.",
                        color = PulseTextSecondary)
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().height(50.dp), colors = green) {
                        Text("Start a Jam", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = PulseOutline)
                    Text("Join a Jam", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = input,
                        onValueChange = { value ->
                            input = value.substringAfterLast("and enter ").uppercase()
                                .filter { it.isLetterOrDigit() }.take(4)
                        },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Invite code") },
                        placeholder = { Text("4 characters") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false),
                        shape = RoundedCornerShape(14.dp),
                    )
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(onClick = { onJoin(input) }, enabled = input.length == 4,
                        modifier = Modifier.fillMaxWidth().height(50.dp), colors = green) {
                        Text("Join Jam", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
