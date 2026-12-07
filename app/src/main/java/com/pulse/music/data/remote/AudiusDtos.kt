package com.pulse.music.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AudiusResponse<T>(
    val data: T,
)

@Serializable
data class AudiusArtworkDto(
    @SerialName("150x150") val small: String? = null,
    @SerialName("480x480") val medium: String? = null,
    @SerialName("1000x1000") val large: String? = null,
) {
    fun bestUrl(): String? = medium ?: large ?: small
    fun highResUrl(): String? = large ?: medium ?: small
}

@Serializable
data class AudiusCoverPhotoDto(
    @SerialName("640x") val small: String? = null,
    @SerialName("2000x") val large: String? = null,
) {
    fun bestUrl(): String? = small ?: large
}

@Serializable
data class AudiusUserDto(
    val id: String = "",
    val name: String = "",
    val handle: String = "",
    val bio: String? = null,
    @SerialName("follower_count") val followerCount: Int = 0,
    @SerialName("track_count") val trackCount: Int = 0,
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("profile_picture") val profilePicture: AudiusArtworkDto? = null,
    @SerialName("cover_photo") val coverPhoto: AudiusCoverPhotoDto? = null,
)

@Serializable
data class AudiusTrackDto(
    val id: String = "",
    val title: String = "",
    val duration: Int = 0,
    val genre: String? = null,
    val mood: String? = null,
    @SerialName("play_count") val playCount: Long = 0L,
    @SerialName("favorite_count") val favoriteCount: Int = 0,
    val artwork: AudiusArtworkDto? = null,
    val user: AudiusUserDto? = null,
    @SerialName("is_streamable") val isStreamable: Boolean = true,
    @SerialName("is_stream_gated") val isStreamGated: Boolean = false,
)

@Serializable
data class AudiusPlaylistDto(
    val id: String = "",
    @SerialName("playlist_name") val playlistName: String = "",
    val description: String? = null,
    @SerialName("is_album") val isAlbum: Boolean = false,
    val artwork: AudiusArtworkDto? = null,
    val user: AudiusUserDto? = null,
    @SerialName("total_play_count") val totalPlayCount: Long = 0L,
    @SerialName("track_count") val trackCount: Int = 0,
)
