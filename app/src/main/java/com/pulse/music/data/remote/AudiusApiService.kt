package com.pulse.music.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AudiusApiService {

    @GET("tracks/trending")
    suspend fun getTrendingTracks(
        @Query("genre") genre: String? = null,
        @Query("time") time: String = "week",
        @Query("limit") limit: Int = 25,
    ): AudiusResponse<List<AudiusTrackDto>>

    @GET("tracks/search")
    suspend fun searchTracks(
        @Query("query") query: String,
        @Query("limit") limit: Int = 25,
    ): AudiusResponse<List<AudiusTrackDto>>

    @GET("playlists/trending")
    suspend fun getTrendingPlaylists(
        @Query("type") type: String = "playlist",
        @Query("time") time: String = "week",
        @Query("limit") limit: Int = 15,
    ): AudiusResponse<List<AudiusPlaylistDto>>

    @GET("playlists/search")
    suspend fun searchPlaylists(
        @Query("query") query: String,
        @Query("limit") limit: Int = 20,
    ): AudiusResponse<List<AudiusPlaylistDto>>

    @GET("playlists/{playlistId}")
    suspend fun getPlaylist(
        @Path("playlistId") playlistId: String,
    ): AudiusResponse<List<AudiusPlaylistDto>>

    @GET("playlists/{playlistId}/tracks")
    suspend fun getPlaylistTracks(
        @Path("playlistId") playlistId: String,
    ): AudiusResponse<List<AudiusTrackDto>>

    @GET("users/search")
    suspend fun searchUsers(
        @Query("query") query: String,
        @Query("limit") limit: Int = 15,
    ): AudiusResponse<List<AudiusUserDto>>

    @GET("users/{userId}")
    suspend fun getUser(
        @Path("userId") userId: String,
    ): AudiusResponse<AudiusUserDto>

    @GET("users/{userId}/tracks")
    suspend fun getUserTracks(
        @Path("userId") userId: String,
        @Query("limit") limit: Int = 30,
    ): AudiusResponse<List<AudiusTrackDto>>

    @GET("users/{userId}/albums")
    suspend fun getUserAlbums(
        @Path("userId") userId: String,
        @Query("limit") limit: Int = 20,
    ): AudiusResponse<List<AudiusPlaylistDto>>

    @GET("users/{userId}/playlists")
    suspend fun getUserPlaylists(
        @Path("userId") userId: String,
        @Query("limit") limit: Int = 20,
    ): AudiusResponse<List<AudiusPlaylistDto>>
}
