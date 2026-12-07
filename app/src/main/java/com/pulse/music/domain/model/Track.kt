package com.pulse.music.domain.model

enum class TrackSource {
    AUDIUS,
    LOCAL,
}

data class Track(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val albumTitle: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val streamUrl: String,
    val genre: String? = null,
    val playCount: Long = 0L,
    val source: TrackSource = TrackSource.AUDIUS,
)
