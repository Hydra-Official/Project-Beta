package com.pulse.music.ui.player

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val PLAYER_ARTWORK_SIZE = 1_024
private val RESIZABLE_ARTWORK_HOSTS = setOf("yt3.googleusercontent.com", "lh3.googleusercontent.com")
private val ARTWORK_SIZE = Regex("""=(?:w(\d+)-h(\d+)|s(\d+))(-[^/]*)?$""")

/** Select a larger rendition of an existing cover for the full-screen player. */
internal fun playerArtworkOverride(thumbnailUrl: String?): String? {
    val url = thumbnailUrl?.toHttpUrlOrNull() ?: return null
    if (!url.isHttps || url.host !in RESIZABLE_ARTWORK_HOSTS) return null
    val rendition = ARTWORK_SIZE.find(url.encodedPath) ?: return null
    val square = rendition.groupValues[3].toIntOrNull()
    val width = square ?: rendition.groupValues[1].toIntOrNull() ?: return null
    val height = square ?: rendition.groupValues[2].toIntOrNull() ?: return null
    if (width >= PLAYER_ARTWORK_SIZE && height >= PLAYER_ARTWORK_SIZE) return null

    val dimensions = if (square == null) "w$PLAYER_ARTWORK_SIZE-h$PLAYER_ARTWORK_SIZE" else "s$PLAYER_ARTWORK_SIZE"
    val upgradedPath = url.encodedPath.replaceRange(rendition.range, "=$dimensions${rendition.groupValues[4]}")
    return url.newBuilder().encodedPath(upgradedPath).build().toString()
}
