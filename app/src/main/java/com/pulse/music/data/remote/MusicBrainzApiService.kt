package com.pulse.music.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface MusicBrainzApiService {

    @GET("recording/")
    suspend fun searchRecordings(
        @Query("query") query: String,
        @Query("fmt") fmt: String = "json",
        @Query("limit") limit: Int = 5,
    ): MusicBrainzRecordingResponse

    companion object {
        const val BASE_URL = "https://musicbrainz.org/ws/2/"
        const val COVER_ART_BASE_URL = "https://coverartarchive.org/release/"
    }
}
