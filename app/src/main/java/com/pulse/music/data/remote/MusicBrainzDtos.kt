package com.pulse.music.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class MusicBrainzRecordingResponse(
    val recordings: List<MusicBrainzRecordingDto> = emptyList(),
)

@Serializable
data class MusicBrainzRecordingDto(
    val id: String = "",
    val title: String = "",
    val releases: List<MusicBrainzReleaseDto> = emptyList(),
)

@Serializable
data class MusicBrainzReleaseDto(
    val id: String = "",
    val title: String = "",
    val status: String? = null,
)
