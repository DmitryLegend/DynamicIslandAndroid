package dev.dynamicisland

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure JVM checks of the small helpers, no Android needed. */
class LogicTest {
    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("0:00", formatTime(0))
        assertEquals("0:05", formatTime(5_000))
        assertEquals("1:05", formatTime(65_000))
        assertEquals("59:59", formatTime(3_599_000))
        assertEquals("0:00", formatTime(-1))
    }

    @Test
    fun findsTheCurrentLyricLine() {
        val lines = listOf(Lyric(0, "a"), Lyric(2_000, "b"), Lyric(5_000, "c"))
        assertEquals(-1, LyricsClient.indexAt(lines, -1))
        assertEquals(0, LyricsClient.indexAt(lines, 1_999))
        assertEquals(1, LyricsClient.indexAt(lines, 2_000))
        assertEquals(2, LyricsClient.indexAt(lines, 60_000))
    }
}
