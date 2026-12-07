package com.pulse.music.domain.model

data class UserPlaylist(
    val id: Long,
    val name: String,
    val description: String = "",
    val trackCount: Int = 0,
    val coverArtworkUrls: List<String> = emptyList(),
    val createdAt: Long = 0L,
)
