package com.pulse.music.domain.model

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null,
    // Media3's actual playback order, including shuffle and repeat.
    val previousIndex: Int = -1,
    val nextIndex: Int = -1,
)
