package com.pulse.music.data.remote

import com.pulse.music.domain.model.LyricsLine

object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""^\s*\[offset:\s*([+-]?\d+)\s*]\s*$""", RegexOption.IGNORE_CASE)

    fun parse(rawLrc: String?): List<LyricsLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()

        var offsetMs = 0L
        val parsed = mutableListOf<LyricsLine>()

        rawLrc.lineSequence().forEach { rawLine ->
            val offsetMatch = OFFSET_REGEX.matchEntire(rawLine)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val matches = TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) return@forEach

            val text = TIMESTAMP_REGEX.replace(rawLine, "").trim()
            if (text.isEmpty()) return@forEach

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fractionRaw = match.groupValues[3]
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val rawTimeMs = minutes * 60_000L + seconds * 1_000L + millis
                val adjustedMs = (rawTimeMs - offsetMs).coerceAtLeast(0L)
                parsed += LyricsLine(timeMs = adjustedMs, text = text)
            }
        }

        return parsed.sortedBy { it.timeMs }
    }

    /**
     * Returns the index of the active lyric line for [positionMs], or -1 if before the first line.
     */
    fun activeLineIndex(lines: List<LyricsLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timeMs) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
