package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.*
import org.junit.Assert.*
import org.junit.Test

class PlaybackTest {
    private fun player() = Playback((0..2).map { Word("w" + it, SourceRange(it, it+1)) })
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
}
