package com.pulse.music.domain.model

enum class TrackSource {
    ONLINE,
    LOCAL,
    UNAVAILABLE;

    companion object {
        fun fromStored(value: String?): TrackSource = when (value) {
            "ONLINE", "YOUTUBE_MUSIC" -> ONLINE
            "LOCAL" -> LOCAL
            else -> UNAVAILABLE
        }
    }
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
    val source: TrackSource = TrackSource.ONLINE,
) {
    val isJam: Boolean get() = id.startsWith("jam:")
    val isPlayable: Boolean get() = source != TrackSource.UNAVAILABLE && streamUrl.isNotBlank()
}

internal const val CATALOG_SCHEME = "pulsemusic"
internal const val CATALOG_HOST = "catalog"
private const val EXISTING_ID_PREFIX = "youtube-music:"
private val CATALOG_ID = Regex("[A-Za-z0-9_-]{11}")

internal fun isCatalogTrackId(id: String): Boolean = CATALOG_ID.matches(id)
internal fun catalogTrackId(videoId: String): String = "$EXISTING_ID_PREFIX$videoId"
internal fun catalogTrackUri(videoId: String): String = "$CATALOG_SCHEME://$CATALOG_HOST/$videoId"

internal fun storedStreamUrl(id: String, uri: String, source: TrackSource): String = when (source) {
    TrackSource.ONLINE -> id.removePrefix(EXISTING_ID_PREFIX).takeIf(::isCatalogTrackId)?.let(::catalogTrackUri).orEmpty()
    TrackSource.LOCAL -> uri
    TrackSource.UNAVAILABLE -> ""
}
