package com.pulse.music.data.repository

import com.pulse.music.data.local.db.LyricsDao
import com.pulse.music.data.local.db.LyricsEntity
import com.pulse.music.data.remote.LrcParser
import com.pulse.music.data.remote.LrclibApiService
import com.pulse.music.data.remote.LrclibRecordDto
import com.pulse.music.domain.model.LyricsUiState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackLyrics
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

interface LyricsRepository {
    suspend fun getLyrics(track: Track, forceRefresh: Boolean = false): LyricsUiState
}

@Singleton
class DefaultLyricsRepository @Inject constructor(
    private val api: LrclibApiService,
    private val lyricsDao: LyricsDao,
) : LyricsRepository {

    override suspend fun getLyrics(track: Track, forceRefresh: Boolean): LyricsUiState {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = lyricsDao.getLyrics(track.id)
            if (cached != null) {
                if (cached.found) {
                    return cached.toUiState()
                }
                if (now - cached.fetchedAt < NEGATIVE_CACHE_TTL_MS) {
                    return LyricsUiState.NotFound
                }
            }
        }

        val cleanTitle = cleanTrackTitle(track.title)
        val cleanArtist = track.artistName
            .trim()
            .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it in 1..3600 }

        return try {
            val record = fetchBestRecord(
                rawTitle = track.title.trim(),
                cleanTitle = cleanTitle,
                artist = cleanArtist,
                album = track.albumTitle?.trim()?.takeIf { it.isNotBlank() },
                durationSec = durationSec,
            )

            if (record == null) {
                lyricsDao.upsertLyrics(
                    LyricsEntity(
                        trackId = track.id,
                        syncedLyrics = null,
                        plainLyrics = null,
                        isInstrumental = false,
                        found = false,
                        fetchedAt = now,
                    ),
                )
                LyricsUiState.NotFound
            } else {
                val entity = LyricsEntity(
                    trackId = track.id,
                    syncedLyrics = record.syncedLyrics?.takeIf { it.isNotBlank() },
                    plainLyrics = record.plainLyrics?.takeIf { it.isNotBlank() },
                    isInstrumental = record.instrumental,
                    found = true,
                    fetchedAt = now,
                )
                lyricsDao.upsertLyrics(entity)
                entity.toUiState()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            LyricsUiState.Error(t.localizedMessage ?: "Couldn't load lyrics right now")
        }
    }

    private suspend fun fetchBestRecord(
        rawTitle: String,
        cleanTitle: String,
        artist: String?,
        album: String?,
        durationSec: Int?,
    ): LrclibRecordDto? {
        // 1. Exact metadata match via /api/get
        if (!artist.isNullOrBlank() && rawTitle.isNotBlank()) {
            val exact = api.getLyrics(
                trackName = rawTitle,
                artistName = artist,
                albumName = album,
                durationSeconds = durationSec,
            )
            if (exact.isSuccessful) {
                val body = exact.body()
                if (body != null && body.hasUsableContent()) {
                    return body
                }
            }
        }

        // 2. Structured search fallback via /api/search
        val structuredCandidates = if (cleanTitle.isNotBlank()) {
            api.searchLyrics(
                trackName = cleanTitle,
                artistName = artist,
            )
        } else {
            emptyList()
        }

        val bestStructured = selectBestCandidate(
            candidates = structuredCandidates,
            cleanTitle = cleanTitle,
            artist = artist,
            durationSec = durationSec,
        )
        if (bestStructured != null) return bestStructured

        // 3. Broad query fallback if artist/title tags were noisy (common in local audio)
        val broadQuery = listOfNotNull(cleanTitle.takeIf { it.isNotBlank() }, artist).joinToString(" ")
        if (broadQuery.isBlank()) return null

        val broadCandidates = api.searchLyrics(query = broadQuery)
        return selectBestCandidate(
            candidates = broadCandidates,
            cleanTitle = cleanTitle,
            artist = artist,
            durationSec = durationSec,
        )
    }

    private fun selectBestCandidate(
        candidates: List<LrclibRecordDto>,
        cleanTitle: String,
        artist: String?,
        durationSec: Int?,
    ): LrclibRecordDto? {
        val usable = candidates.filter { it.hasUsableContent() }
        if (usable.isEmpty()) return null

        return usable.maxByOrNull { record ->
            var score = 0
            if (!record.syncedLyrics.isNullOrBlank()) score += 100
            else if (!record.plainLyrics.isNullOrBlank()) score += 50
            else if (record.instrumental) score += 20

            val recTitle = record.trackName?.trim().orEmpty()
            if (recTitle.equals(cleanTitle, ignoreCase = true)) {
                score += 40
            } else if (recTitle.contains(cleanTitle, ignoreCase = true) || cleanTitle.contains(recTitle, ignoreCase = true)) {
                score += 15
            }

            if (!artist.isNullOrBlank()) {
                val recArtist = record.artistName?.trim().orEmpty()
                if (recArtist.equals(artist, ignoreCase = true)) {
                    score += 35
                } else if (recArtist.contains(artist, ignoreCase = true) || artist.contains(recArtist, ignoreCase = true)) {
                    score += 15
                }
            }

            if (durationSec != null && record.duration != null) {
                val diff = abs(record.duration - durationSec)
                score += when {
                    diff <= 2.0 -> 30
                    diff <= 5.0 -> 20
                    diff <= 10.0 -> 10
                    diff > 30.0 -> -25
                    else -> 0
                }
            }
            score
        }
    }

    private fun LrclibRecordDto.hasUsableContent(): Boolean =
        instrumental || !syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank()

    private fun LyricsEntity.toUiState(): LyricsUiState {
        val parsedSynced = LrcParser.parse(syncedLyrics)
        val hasPlain = !plainLyrics.isNullOrBlank()
        return when {
            isInstrumental && parsedSynced.isEmpty() && !hasPlain -> LyricsUiState.Instrumental
            parsedSynced.isNotEmpty() || hasPlain -> LyricsUiState.Loaded(
                TrackLyrics(
                    syncedLines = parsedSynced,
                    plainLyrics = plainLyrics,
                    isInstrumental = isInstrumental,
                ),
            )
            else -> LyricsUiState.NotFound
        }
    }

    companion object {
        private const val NEGATIVE_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L

        private val FILE_EXT_REGEX = Regex("""\.(mp3|flac|m4a|wav|ogg|opus|aac)$""", RegexOption.IGNORE_CASE)
        private val NOISE_BRACKETS_REGEX = Regex(
            """[\(\[](official\s*(audio|video|music\s*video|lyric\s*video)?|lyrics?|hd|hq|explicit|clean|remastered(\s*\d{4})?|audio|visuali[sz]er)[\)\]]""",
            RegexOption.IGNORE_CASE,
        )
        private val FEAT_REGEX = Regex("""\s*[\(\[]?(feat\.?|ft\.?)\s+[^\)\]]+[\)\]]?""", RegexOption.IGNORE_CASE)
        private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")

        fun cleanTrackTitle(rawTitle: String): String =
            rawTitle
                .replace(FILE_EXT_REGEX, "")
                .replace(NOISE_BRACKETS_REGEX, "")
                .replace(FEAT_REGEX, "")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
                .ifBlank { rawTitle.trim() }
    }
}
