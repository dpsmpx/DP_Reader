// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dpsmpx.dpreader.rsvp.Playback
import com.dpsmpx.dpreader.text.Graphemes
import com.dpsmpx.dpreader.text.WordIndex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextDeviceTest {
    @Test fun graphemesOnAndroid() {
        val samples = listOf("е\u0301", "👩🏽‍💻", "🇷🇺", "1️⃣", "☺️")
        val text = samples.joinToString("")
        assertEquals(samples, Graphemes.ranges(text).map { text.substring(it.start, it.endExclusive) }.toList())
        val index = WordIndex.build(samples.joinToString(" "))
        assertEquals(samples, index.map { it.text })
    }
    @Test fun mixedScriptAbbreviationsAndParagraphs() {
        val words = WordIndex.build("Dr. Smith visited г. Сочи.\n\nЕ\u0301сли да, читайте!")
        assertEquals(listOf("Dr.", "Smith", "visited", "г.", "Сочи.", "Е\u0301сли", "да,", "читайте!"),
            words.map { it.text })
        assertFalse(words[0].sentenceEnd)
        assertFalse(words[3].sentenceEnd)
        assertTrue(words[4].sentenceEnd)
        assertTrue(words[4].paragraphEnd)
        assertTrue(words.last().sentenceEnd)
    }

    @Test fun buildAndSeekMillionWords() {
        val runtime = Runtime.getRuntime()
        val start = SystemClock.elapsedRealtime()
        val text = "word ".repeat(1_000_000)
        val index = WordIndex.build(text)
        val buildMs = SystemClock.elapsedRealtime() - start
        assertEquals(1_000_000, index.size)
        val player = Playback(index)
        player.seek(999_999, 0)
        assertEquals("word", player.frame!!.word.text)
        assertEquals(4_999_995, player.frame!!.word.source.start)
        player.seekBoundary(Playback.Boundary.PARAGRAPH, false, 0)
        assertEquals(0, player.index)
        player.seekBoundary(Playback.Boundary.SENTENCE, true, 0)
        assertEquals(999_999, player.index)
        // Heap snapshot, not peak memory or a benchmark threshold.
        Log.i("DPReaderQA", "million-word index: elapsedMs=$buildMs heapUsedBytes=" +
            (runtime.totalMemory() - runtime.freeMemory()))
    }
}
