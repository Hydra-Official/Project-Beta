package com.pulse.music.domain.model

data class Album(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val artworkUrl: String? = null,
    val description: String? = null,
    val trackCount: Int = 0,
    val isAlbum: Boolean = true,
)
