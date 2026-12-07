package com.pulse.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.pulse.music.data.local.mediastore.LocalAudioScanner
import com.pulse.music.playback.PulsePlaybackService
import com.pulse.music.ui.navigation.PulseApp
import com.pulse.music.ui.theme.PulseTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var openNowPlayingSignal by mutableIntStateOf(0)
    private var audioPermissionRevision by mutableIntStateOf(0)

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        audioPermissionRevision++
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Media notification displays automatically when granted */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        handleIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            PulseTheme {
                PulseApp(
                    openNowPlayingSignal = openNowPlayingSignal,
                    audioPermissionRevision = audioPermissionRevision,
                    onRequestAudioPermission = ::requestAudioPermission,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(PulsePlaybackService.EXTRA_OPEN_NOW_PLAYING, false) == true) {
            openNowPlayingSignal++
        }
    }

    private fun requestAudioPermission() {
        val permission = LocalAudioScanner.requiredAudioPermission()
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            audioPermissionRevision++
        } else {
            audioPermissionLauncher.launch(permission)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = Manifest.permission.POST_NOTIFICATIONS
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(permission)
            }
        }
    }
}
