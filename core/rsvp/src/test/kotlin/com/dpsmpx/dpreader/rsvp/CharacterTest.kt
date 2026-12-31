// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.SourceRange
import com.dpsmpx.dpreader.model.Word
import com.dpsmpx.dpreader.text.WordIndex
import org.junit.Assert.*
import org.junit.Test

class CharacterTest {
    private val chars = Presentation(ReadingMode.CHARACTER)
    private val focus = Presentation(ReadingMode.ORP)
    private fun player(text: String, options: Presentation = chars) =
        Playback(listOf(Word(text, SourceRange(0, text.length))), presentation = options)

    @Test fun wholeClustersAndElapsedWord() {
        val parts = listOf("а́", "👩🏽‍💻", "🇷🇺", "!")
        val p = player(parts.joinToString(""))
        p.play(0)
        for ((i, part) in parts.withIndex()) {
            assertEquals(part, p.frame!!.displayText)
            assertEquals(0, p.index)
            assertNull(p.measuredWpm)
            assertTrue(p.tick((i + 1) * 100_000_000L))
        }
        assertEquals(150, p.measuredWpm)
        assertEquals(Playback.State.FINISHED, p.state)
    }

    @Test fun pauseSpeedAndMinimumInterval() {
        val p = player("abcd")
        p.play(0)
        p.tick(100_000_000)
        p.pause(150_000_000)
        p.speed(2000, 900_000_000)
        p.play(1_000_000_000)
        assertEquals("b", p.frame!!.displayText)
        assertEquals(17_000_000L, p.nextDelay(1_000_000_000))
        assertTrue(p.tick(1_017_000_000))
        assertEquals(34_000_000L, p.nextDelay(1_017_000_000))
        p.present(focus, 1_020_000_000)
        assertEquals("abcd", p.frame!!.displayText)
        assertEquals(0, p.frame!!.characterOffset)
    }

    @Test fun seekAndRestoreRequireClusterBoundary() {
        val p = Playback(WordIndex.build("а́б в"), presentation = chars)
        p.restore(0, 1, 0)
        assertEquals("а́", p.frame!!.displayText)
        p.restore(0, 2, 0)
        assertEquals("б", p.frame!!.displayText)
        assertEquals("[а́б] в", p.context())
        p.play(0)
        p.tick(200_000_000)
        assertNull(p.measuredWpm)
        p.tick(600_000_000)
        assertEquals(150, p.measuredWpm)
        p.seek(0, 700_000_000)
        assertEquals("а́", p.frame!!.displayText)
    }

    @Test fun focusNeverSplitsGlyphCluster() {
        val f = player("а👩🏽‍💻бв", focus).frame!!
        val range = f.focus!!
        assertEquals("👩🏽‍💻", f.displayText.substring(range.start, range.endExclusive))
        assertEquals(400_000_000L, f.durationNanos)
        assertEquals(SourceRange(0, 2), player("е́", focus).frame!!.focus)
    }

    @Test fun guideIsIndependentOfTimingAndUsesDisplayedOffsets() {
        for (mode in listOf(ReadingMode.CLASSIC, ReadingMode.ADAPTIVE, ReadingMode.ORP)) {
            val f = player("пакетов", Presentation(mode)).frame!!
            assertEquals(SourceRange(2, 3), f.focus)
            assertEquals(SourceRange(1, 3), player("па́ра", Presentation(mode)).frame!!.focus)
        }
        val group = Playback(WordIndex.build("я тут"), presentation = Presentation(ReadingMode.CHUNK))
        assertEquals("я тут", group.frame!!.displayText)
        assertEquals(SourceRange(2, 3), group.frame!!.focus)
        val p = player("бе́")
        p.play(0)
        p.tick(200_000_000)
        assertEquals("е́", p.frame!!.displayText)
        assertEquals(SourceRange(0, 2), p.frame!!.focus)
    }
}
