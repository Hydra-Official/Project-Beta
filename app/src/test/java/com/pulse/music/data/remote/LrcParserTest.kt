package com.pulse.music.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses centisecond, millisecond, and multi-timestamp lines in chronological order`() {
        val raw = """
            [ti:Starlight]
            [ar:Luma]
            [00:10.50][00:45.250] Chorus line
            [00:05.2] Intro verse
            [00:20] Plain seconds line
            [00:25.00]
        """.trimIndent()

        val lines = LrcParser.parse(raw)

        assertEquals(4, lines.size)
        assertEquals(5_200L, lines[0].timeMs)
        assertEquals("Intro verse", lines[0].text)
        assertEquals(10_500L, lines[1].timeMs)
        assertEquals("Chorus line", lines[1].text)
        assertEquals(20_000L, lines[2].timeMs)
        assertEquals("Plain seconds line", lines[2].text)
        assertEquals(45_250L, lines[3].timeMs)
        assertEquals("Chorus line", lines[3].text)
    }

    @Test
    fun `applies offset tag and clamps at zero`() {
        val raw = """
            [offset:+500]
            [00:00.20] Early line
            [00:02.00] Second line
        """.trimIndent()

        val lines = LrcParser.parse(raw)

        assertEquals(2, lines.size)
        assertEquals(0L, lines[0].timeMs)
        assertEquals(1_500L, lines[1].timeMs)
    }

    @Test
    fun `binary search finds active lyric line accurately`() {
        val lines = LrcParser.parse(
            """
            [00:05.00] Line 0
            [00:12.00] Line 1
            [00:20.00] Line 2
            """.trimIndent(),
        )

        assertEquals(-1, LrcParser.activeLineIndex(lines, 2_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 11_999L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 12_000L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 99_000L))
        assertTrue(LrcParser.parse("").isEmpty())
    }
}
