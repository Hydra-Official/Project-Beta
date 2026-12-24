package com.pulse.music.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class CatalogCollectionRoute(
    val collectionId: String,
    val title: String = "",
    val isAlbum: Boolean = true,
)

@Serializable
data class UserPlaylistRoute(
    val playlistId: Long,
)

@Serializable
data object LikedSongsRoute

@Serializable
data object LocalMusicRoute

@Serializable
data object RecentlyPlayedRoute

@Serializable
data class ArtistDetailRoute(
    val artistId: String,
    val artistName: String = "",
)

@Serializable
data object SettingsRoute
