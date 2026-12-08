package com.pulse.music.domain.model

data class LyricsLine(
    val timeMs: Long,
    val text: String,
)

data class TrackLyrics(
    val syncedLines: List<LyricsLine> = emptyList(),
    val plainLyrics: String? = null,
    val isInstrumental: Boolean = false,
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasPlain: Boolean get() = !plainLyrics.isNullOrBlank()
}

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data object Loading : LyricsUiState
    data class Loaded(val lyrics: TrackLyrics) : LyricsUiState
    data object Instrumental : LyricsUiState
    data object NotFound : LyricsUiState
    data class Error(val message: String) : LyricsUiState
}
