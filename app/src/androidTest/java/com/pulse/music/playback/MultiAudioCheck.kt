@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.pulse.music.playback

import android.app.Activity
import android.app.Instrumentation
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

/** Run explicitly on a connected device with a local, nonmusical test sound. */
class MultiAudioCheck : Instrumentation() {
    private lateinit var file: File

    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        file = File(arguments.getString("sound") ?: "/system/media/audio/ui/simple_ripple_up.ogg")
        start()
    }

    override fun onStart() {
        val report = Bundle()
        val result = runCatching {
            check(file.canRead()) { "No local test sound" }
            runBlocking {
                withContext(Dispatchers.Main) {
                    MultiAudio.start(targetContext)
                    val player = ExoPlayer.Builder(targetContext, MultiRenderersFactory(targetContext))
                        .setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true).build()
                    try {
                        val devices = MultiAudio.settings.value.devices
                        report.putString("connected", devices.joinToString { it.info.type.toString() })
                        MultiAudio.check(devices)
                        val groups = MultiAudio.settings.value.supported.sortedByDescending { it.devices.size }
                        report.putString("verified", groups.joinToString { it.types })
                        if (devices.size < 2) {
                            check(groups.isEmpty())
                            return@withContext
                        }
                        check(groups.isNotEmpty()) { "No concurrent routes" }
                        val original = MultiAudio.settings.value.supported
                        MultiAudio.select(groups.first())
                        val stale = MultiAudio.settings.value
                        MultiAudio.select(groups.getOrNull(1))
                        MultiAudio.select(groups.first())
                        MultiAudio.switchFailed(stale)
                        check(MultiAudio.settings.value.active === groups.first())
                        MultiAudio.switchFailed(MultiAudio.settings.value)
                        check(MultiAudio.settings.value.run { switchFailed && !enabled && supported == original })
                        MultiAudio.check(devices)
                        check(MultiAudio.settings.value.supported == original)
                        player.volume = .16f
                        if (groups.size >= 2) {
                            MultiAudio.select(groups.first())
                            check(!MultiAudio.settings.value.switchFailed)
                            player.setMediaItems(List(24) { MediaItem.fromUri(Uri.fromFile(file)) })
                            player.prepare()
                            player.play()
                            delay(1800)
                            for (index in 1..15) {
                                MultiAudio.select(groups[index % 2])
                                delay(if (index % 4 == 0) 410 else 75)
                                check(MultiAudio.settings.value.supported == original)
                            }
                            delay(6800)
                            check(player.isPlaying && MultiAudio.settings.value.active === groups[1]) {
                                "Last selection did not stay active"
                            }
                            report.putString("rapidSwitch", "15 changes, final group ${groups[1].types}")
                            player.stop()
                            delay(1000)
                        }
                        for (group in groups) {
                            MultiAudio.select(group)
                            player.setMediaItems(List(24) { MediaItem.fromUri(Uri.fromFile(file)) })
                            player.prepare()
                            player.play()
                            delay(8200)
                            check(player.isPlaying && player.currentMediaItemIndex > 2 &&
                                MultiAudio.settings.value.active == group) {
                                "Playback failed for ${group.types}"
                            }
                            player.pause()
                            delay(300)
                            player.seekTo(2, 100)
                            player.play()
                            delay(2900)
                            check(player.isPlaying && MultiAudio.settings.value.active == group) {
                                "Resume failed for ${group.types}"
                            }
                            MultiAudio.select(null)
                            delay(600)
                            check(player.isPlaying) { "Could not restore normal playback" }
                            player.stop()
                            delay(1000)
                        }
                    } finally {
                        player.release()
                        MultiAudio.stop()
                    }
                }
            }
        }
        report.putString("stream", result.exceptionOrNull()?.stackTraceToString() ?: "Playback, pause, seek, resume and disable passed")
        finish(if (result.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED, report)
    }
}
