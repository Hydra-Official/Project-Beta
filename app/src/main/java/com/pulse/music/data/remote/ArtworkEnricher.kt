package com.pulse.music.data.remote

import com.pulse.music.data.local.db.ArtworkCacheDao
import com.pulse.music.data.local.db.ArtworkCacheEntity
import com.pulse.music.data.local.db.LibraryDao
import com.pulse.music.data.repository.DefaultLyricsRepository
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

interface ArtworkEnricher {
    suspend fun resolveFallbackArtwork(track: Track): String?
}

@Singleton
class DefaultArtworkEnricher @Inject constructor(
    private val musicBrainzApi: MusicBrainzApiService,
    private val artworkCacheDao: ArtworkCacheDao,
    private val libraryDao: LibraryDao,
) : ArtworkEnricher {

    private val rateLimitMutex = Mutex()
    private var lastRequestAtMs = 0L

    override suspend fun resolveFallbackArtwork(track: Track): String? {
        if (!track.artworkUrl.isNullOrBlank() && track.source != TrackSource.LOCAL) {
            return null
        }

        val cleanTitle = DefaultLyricsRepository.cleanTrackTitle(track.title)
        val cleanArtist = track.artistName
            .trim()
            .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
            ?: return null

        if (cleanTitle.isBlank()) return null

        val lookupKey = "${cleanArtist.lowercase()}|${cleanTitle.lowercase()}"
        val now = System.currentTimeMillis()
        val cached = artworkCacheDao.getArtwork(lookupKey)
        if (cached != null) {
            if (!cached.artworkUrl.isNullOrBlank()) return cached.artworkUrl
            if (now - cached.fetchedAt < NEGATIVE_CACHE_TTL_MS) return null
        }

        return try {
            val response = rateLimitMutex.withLock {
                val elapsed = System.currentTimeMillis() - lastRequestAtMs
                if (lastRequestAtMs > 0L && elapsed < MIN_REQUEST_INTERVAL_MS) {
                    delay(MIN_REQUEST_INTERVAL_MS - elapsed)
                }
                lastRequestAtMs = System.currentTimeMillis()
                musicBrainzApi.searchRecordings(
                    query = buildRecordingQuery(cleanTitle, cleanArtist),
                    limit = 5,
                )
            }

            val releaseId = pickBestReleaseId(response.recordings)
            val resolvedUrl = releaseId?.let {
                "${MusicBrainzApiService.COVER_ART_BASE_URL}$it/front-500"
            }

            artworkCacheDao.upsertArtwork(
                ArtworkCacheEntity(
                    lookupKey = lookupKey,
                    artworkUrl = resolvedUrl,
                    fetchedAt = System.currentTimeMillis(),
                ),
            )
            if (resolvedUrl != null && track.artworkUrl.isNullOrBlank()) {
                libraryDao.updateArtworkIfMissing(track.id, resolvedUrl)
            }
            resolvedUrl
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private fun pickBestReleaseId(recordings: List<MusicBrainzRecordingDto>): String? {
        val allReleases = recordings.flatMap { it.releases }.filter { it.id.isNotBlank() }
        if (allReleases.isEmpty()) return null
        return allReleases.firstOrNull { it.status.equals("Official", ignoreCase = true) }?.id
            ?: allReleases.first().id
    }

    companion object {
        private const val MIN_REQUEST_INTERVAL_MS = 1_100L
        private const val NEGATIVE_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L

        fun buildRecordingQuery(title: String, artist: String): String {
            val safeTitle = title.replace("\"", "").trim()
            val safeArtist = artist.replace("\"", "").trim()
            return "recording:\"$safeTitle\" AND artist:\"$safeArtist\""
        }
    }
}
