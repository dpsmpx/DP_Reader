// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.ReadingSpeed
import com.dpsmpx.dpreader.text.WordIndex
import org.junit.Assert.*
import org.junit.Test

class PresentationTest {
    private val classic = Presentation(ReadingMode.CLASSIC)
    private val group = Presentation(ReadingMode.CHUNK)
    private fun duration(text: String, options: Presentation = Presentation()): Long =
        Playback(WordIndex.build(text), presentation = options).frame!!.durationNanos

    @Test fun adaptationUsesLettersAndStrongestBoundaryOnly() {
        assertEquals(ReadingMode.ADAPTIVE, Presentation().mode)
        assertEquals(400_000_000L, duration("Dr. Brown"))
        assertEquals(400_000_000L, duration("а́бвгдеё"))
        assertEquals(480_000_000L, duration("абвгдеёж"))
        assertEquals(500_000_000L, duration("слово,» ещё"))
        assertEquals(640_000_000L, duration("слово!"))
        assertEquals(960_000_000L, duration("abcdefghijkl.\n\nnext"))
        assertEquals(680_000_000L, duration("abcdefghijkl.\n\nnext", Presentation(strength = 50)))
        assertEquals(400_000_000L, duration("abcdefghijkl.\n\nnext", classic))
    }

    @Test fun settingsAreBounded() {
        assertThrows(IllegalArgumentException::class.java) { Presentation(strength = 49) }
        assertThrows(IllegalArgumentException::class.java) { Presentation(groupSize = 6) }
        assertThrows(IllegalArgumentException::class.java) { Presentation(groupSize = 1) }
        assertThrows(IllegalArgumentException::class.java) { Presentation(strength = 151) }
    }

    @Test fun chunkRespectsClausesParagraphsAndWordBoundaries() {
        val long = "x".repeat(40)
        val index = WordIndex.build("Да, мы дома. Вечер\n\nза окном 👩🏽‍💻 $long end")
        val p = Playback(index, presentation = group)
        p.play(0)
        var now = 0L
        val frames = mutableListOf<String>()
        while (p.state == Playback.State.PLAYING) {
            val f = p.frame!!
            frames.add(f.displayText)
            assertEquals(400_000_000L * f.wordCount, f.durationNanos)
            now += f.durationNanos
            assertTrue(p.tick(now))
        }
        assertEquals(listOf("Да,", "мы дома.", "Вечер", "за окном 👩🏽‍💻", long, "end"), frames)
        assertEquals(150, p.measuredWpm)
    }

    @Test fun allModesCompleteEverySourceWordExactlyOnceDespiteStalls() {
        val words = WordIndex.build("Первое слово.\n\nHow are you, friend? We read one more word.")
        for (rate in listOf(30, 150, 300, 1000, 2000)) {
            for (mode in ReadingMode.entries) {
                val p = Playback(words, rate, Presentation(mode, 150, 5))
                var now = 0L
                var expected = 0
                p.play(now)
                val collected = StringBuilder()
                while (p.state == Playback.State.PLAYING) {
                    val frame = p.frame!!
                    assertEquals(expected, frame.cursor.wordIndex)
                    collected.append(frame.displayText)
                    val complete = mode != ReadingMode.CHARACTER || collected.length >= words[expected].text.length
                    val end = expected + frame.wordCount
                    if (complete) {
                        assertEquals(words.subList(expected, end).joinToString(" ") { it.text }, collected.toString())
                        collected.clear()
                    }
                    assertFalse(p.tick(now + frame.durationNanos - 1))
                    now += frame.durationNanos + 1_000_000_000L
                    assertTrue(p.tick(now))
                    assertFalse(p.tick(now))
                    if (complete) expected = end
                }
                assertEquals(words.size, expected)
                assertTrue(p.measuredWpm!! < rate)
            }
        }
    }

    @Test fun measuredSpeedCountsCompletedWordsAndExcludesPause() {
        val p = Playback(WordIndex.build("one two three four"), presentation = group)
        p.play(0)
        p.pause(600_000_000)
        assertNull(p.measuredWpm)
        p.play(10_600_000_000)
        assertTrue(p.tick(11_500_000_000))
        assertEquals(120, p.measuredWpm)
        p.speed(300, 11_500_000_000)
        assertTrue(p.tick(11_700_000_000))
        assertEquals(141, p.measuredWpm)
        p.seek(0, 12_000_000_000)
        assertNull(p.measuredWpm)
    }

    @Test fun switchingKeepsCursorResetsAverageAndRetimesTheFrame() {
        val p = Playback(WordIndex.build("first second, third fourth fifth"), presentation = classic)
        p.play(0)
        p.tick(400_000_000)
        assertEquals(150, p.measuredWpm)
        p.present(Presentation(), 500_000_000)
        assertNull(p.measuredWpm)
        assertEquals(1, p.index)
        assertEquals(500_000_000L, p.nextDelay(500_000_000))
        p.speed(300, 750_000_000)
        assertEquals(125_000_000L, p.nextDelay(750_000_000))
        p.pause(800_000_000)
        p.seek(2, 900_000_000)
        p.present(group, 1_000_000_000)
        assertEquals(Playback.State.PAUSED, p.state)
        assertEquals(2, p.index)
        assertEquals("third fourth fifth", p.frame!!.displayText)
        p.play(1_000_000_000)
        assertEquals(3 * ReadingSpeed.durationNanos(300), p.nextDelay(1_000_000_000))
    }

    @Test fun previewBoundsAndEmptyInput() {
        val p = Playback(WordIndex.build("а б в г д е ж з и к л м н"), presentation = group)
        assertEquals("[а б в] г д е", p.context())
        p.seek(5, 0)
        assertEquals("в г д [е ж з] и к л", p.context())
        p.seek(12, 0)
        assertEquals("к л м [н]", p.context())
        val empty = Playback(emptyList(), presentation = group)
        empty.present(classic, 0)
        assertNull(empty.frame)
        assertEquals("", empty.context())
    }
}
