package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.*
import com.dpsmpx.dpreader.text.WordIndex
import org.junit.Assert.*
import org.junit.Test

class PlaybackTest {
    private fun player() = Playback((0..2).map { Word("w" + it, SourceRange(it, it+1)) })
    @Test fun bookmarkExcerptIsBoundedAndDoesNotSeek() {
        val p = Playback(WordIndex.build("один два три четыре пять шесть семь " + "x".repeat(200)))
        p.seek(3, 0)
        val frame = p.frame
        assertEquals("два три четыре пять шесть", p.excerpt(1))
        assertEquals("семь …", p.excerpt(6))
        assertSame(frame, p.frame)
        assertEquals(3, p.index)
    }

    @Test fun defaultAndLimits() {
        assertEquals(400_000_000L, ReadingSpeed.durationNanos(150))
        assertEquals(2_000_000_000L, ReadingSpeed.durationNanos(30))
        assertEquals(30_000_000L, ReadingSpeed.durationNanos(2000))
        assertEquals(30, ReadingSpeed.clamp(-1))
        assertEquals(2000, ReadingSpeed.clamp(9999))
    }
    @Test fun noSkippingWhenLate() {
        val p = player(); p.play(0)
        assertFalse(p.tick(399_999_999))
        assertTrue(p.tick(5_000_000_000)); assertEquals(1, p.index)
        assertFalse(p.tick(5_000_000_000))
        assertTrue(p.tick(5_400_000_000)); assertEquals(2, p.index)
        assertTrue(p.tick(5_800_000_000)); assertEquals(Playback.State.FINISHED, p.state)
    }
    @Test fun pauseResumeAndSpeed() {
        val p = player(); p.play(0); p.pause(100_000_000)
        assertFalse(p.tick(900_000_000))
        p.speed(300, 900_000_000); p.play(900_000_000)
        assertEquals(150_000_000L, p.nextDelay(900_000_000)!!)
        assertFalse(p.tick(1_049_999_999)); assertTrue(p.tick(1_050_000_000))
        p.seek(0, 1_050_000_000); assertEquals(0, p.index)
    }
    @Test fun sentenceAndParagraphNavigation() {
        val words = (0..5).map { Word("w" + it, SourceRange(it, it+1), it in listOf(1,3,5), it == 3) }
        val p = Playback(words)
        p.seekBoundary(Playback.Boundary.SENTENCE, true, 0)
        assertEquals(2, p.index)
        p.seekBoundary(Playback.Boundary.PARAGRAPH, true, 0)
        assertEquals(4, p.index)
        p.seekBoundary(Playback.Boundary.PARAGRAPH, false, 0)
        assertEquals(0, p.index)
        p.seek(3,0)
        p.seekBoundary(Playback.Boundary.SENTENCE, false, 0)
        assertEquals(2, p.index)
    }
    @Test fun emptyAndRestart() {
        val empty = Playback(emptyList()); empty.play(0)
        assertNull(empty.frame); assertNull(empty.nextDelay(0))
        val p = player(); p.seek(2,0); p.play(0); p.tick(400_000_000)
        p.seek(0, 500_000_000); assertEquals(Playback.State.PAUSED, p.state)
    }

    @Test fun indexedNavigationMatchesPlainListAcrossBitSetWords() {
        val text = "One. Two three\n\n" + "middle ".repeat(128) + "end. Next!\n\nLast"
        val index = WordIndex.build(text)
        val indexed = Playback(index)
        val plain = Playback(index.toList())
        for (i in index.indices) for (unit in Playback.Boundary.entries) for (forward in listOf(false, true)) {
            indexed.seek(i, 0)
            plain.seek(i, 0)
            indexed.seekBoundary(unit, forward, 0)
            plain.seekBoundary(unit, forward, 0)
            assertEquals("$i, $unit, $forward", plain.index, indexed.index)
        }
    }

    @Test fun everyWordGetsItsIntervalEvenWhenCallbacksAreLate() {
        val words = WordIndex.build("слово ".repeat(100))
        for (rate in listOf(30, 150, 300, 1000, 2000)) {
            val p = Playback(words, rate)
            var now = 0L
            p.play(now)
            for (i in words.indices) {
                assertEquals(i, p.frame!!.cursor.wordIndex)
                val interval = ReadingSpeed.durationNanos(rate)
                assertEquals(interval, p.nextDelay(now)!!)
                assertFalse(p.tick(now + interval - 1))
                now += interval + (if (i % 3 == 0) 3 * interval else 0)
                assertTrue(p.tick(now))
                assertFalse(p.tick(now))
            }
            assertEquals(Playback.State.FINISHED, p.state)
            assertNull(p.nextDelay(now))
        }
    }

    @Test fun speedAndSeekWhilePlayingRescheduleWithoutAdvancing() {
        val p = player()
        p.play(0)
        p.speed(300, 200_000_000)
        assertEquals(100_000_000L, p.nextDelay(200_000_000)!!)
        p.seek(1, 250_000_000)
        assertFalse(p.tick(300_000_000))
        assertEquals(1, p.index)
        assertTrue(p.tick(450_000_000))
        assertEquals(2, p.index)
    }
}
