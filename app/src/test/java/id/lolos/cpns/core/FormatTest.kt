package id.lolos.cpns.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class FormatTest {

    @Test
    fun clockFormatting() {
        assertEquals("00:00", Fmt.clock(0))
        assertEquals("00:05", Fmt.clock(5))
        assertEquals("01:05", Fmt.clock(65))
        assertEquals("59:59", Fmt.clock(3599))
        assertEquals("1:00:00", Fmt.clock(3600))
        assertEquals("1:01:01", Fmt.clock(3661))
        assertEquals("00:00", Fmt.clock(-10))
    }

    @Test
    fun durationFormatting() {
        assertEquals("45 dtk", Fmt.duration(45))
        assertEquals("1 mnt", Fmt.duration(60))
        assertEquals("1 mnt 30 dtk", Fmt.duration(90))
        assertEquals("10 mnt", Fmt.duration(600))
        assertEquals("1 j", Fmt.duration(3600))
        assertEquals("1 j 30 mnt", Fmt.duration(5400))
        assertEquals("0 dtk", Fmt.duration(-5))
    }

    @Test
    fun dateFormatting() {
        val epoch = java.time.LocalDate.of(2026, 5, 10)
            .atTime(14, 5)
            .atZone(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        assertEquals("10 Mei 2026", Fmt.dateShort(epoch, ZoneOffset.UTC))
        assertEquals("10 Mei 2026 · 14:05", Fmt.dateTime(epoch, ZoneOffset.UTC))
        val jan = java.time.LocalDate.of(2026, 1, 3)
            .atTime(0, 7)
            .atZone(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        assertEquals("3 Jan 2026 · 00:07", Fmt.dateTime(jan, ZoneOffset.UTC))
    }

    @Test
    fun scoreFormatting() {
        assertEquals("0", Fmt.score(0))
        assertEquals("311", Fmt.score(311))
        assertEquals("1.234", Fmt.score(1234))
        assertEquals("1.234.567", Fmt.score(1234567))
        assertEquals("-5", Fmt.score(-5))
        assertEquals("-12.345", Fmt.score(-12345))
    }

    @Test
    fun optionsLetters() {
        assertEquals("A", Options.letter(0))
        assertEquals("E", Options.letter(4))
        assertEquals("–", Options.letter(null))
        assertEquals("–", Options.letter(9))
        assertEquals(0, Options.indexOfLetter("A"))
        assertEquals(2, Options.indexOfLetter("c"))
        assertEquals(3, Options.indexOfLetter(" D "))
        assertEquals(1, Options.indexOfLetter("1"))
        assertEquals(4, Options.indexOfLetter("4"))
        assertEquals(0, Options.indexOfLetter("0"))
        assertEquals(null, Options.indexOfLetter("Z"))
        assertEquals(null, Options.indexOfLetter(""))
    }
}
