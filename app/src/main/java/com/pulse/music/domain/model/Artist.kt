package com.pulse.music.domain.model

data class Artist(
    val id: String,
    val name: String,
    val handle: String,
    val bio: String? = null,
    val avatarUrl: String? = null,
    val coverUrl: String? = null,
    val followerCount: Int = 0,
    val trackCount: Int = 0,
    val isVerified: Boolean = false,
)
