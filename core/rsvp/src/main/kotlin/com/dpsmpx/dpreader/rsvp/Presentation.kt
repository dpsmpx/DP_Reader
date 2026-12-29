// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.ReadingCursor
import com.dpsmpx.dpreader.model.ReadingFrame
import com.dpsmpx.dpreader.model.ReadingSpeed
import com.dpsmpx.dpreader.model.Word
import com.dpsmpx.dpreader.text.Graphemes

enum class ReadingMode { CLASSIC, ADAPTIVE, CHUNK }

data class Presentation(
    val mode: ReadingMode = ReadingMode.ADAPTIVE,
    val strength: Int = 100,
    val groupSize: Int = 3
) {
    init {
        require(strength in 50..150)
        require(groupSize in 2..5)
    }

    internal fun frame(words: List<Word>, index: Int, wpm: Int): ReadingFrame? {
        val first = words.getOrNull(index) ?: return null
        val base = ReadingSpeed.durationNanos(wpm)
        val cursor = ReadingCursor(index)
        return when (mode) {
            ReadingMode.CLASSIC -> ReadingFrame(first, cursor, base)
            ReadingMode.ADAPTIVE -> {
                val extra = extraPercent(first)
                ReadingFrame(first, cursor, base + base * extra * strength / 10_000)
            }
            ReadingMode.CHUNK -> {
                var count = 1
                var last = first
                var text = first.text
                while (count < groupSize && index + count < words.size && text.length < 32 &&
                    !last.sentenceEnd && !last.paragraphEnd && !clauseEnd(last.text)) {
                    val next = words[index + count]
                    if (text.length + 1 + next.text.length > 32) break
                    text += " " + next.text
                    last = next
                    count++
                }
                ReadingFrame(first, cursor, base * count, count, text)
            }
        }
    }

    // Only the strongest punctuation pause applies. Trust the scanner on abbreviations.
    private fun extraPercent(word: Word): Int {
        var letters = 0
        for (cluster in Graphemes.ranges(word.text)) {
            if (Character.isLetterOrDigit(word.text.codePointAt(cluster.start))) letters++
            if (letters >= 12) break
        }
        val length = when {
            letters >= 12 -> 40
            letters >= 8 -> 20
            else -> 0
        }
        val pause = when {
            word.paragraphEnd -> 100
            word.sentenceEnd -> 60
            clauseEnd(word.text) -> 25
            else -> 0
        }
        return length + pause
    }

    private fun clauseEnd(text: String): Boolean {
        var i = text.lastIndex
        while (i >= 0 && text[i] in "»”’\")]}") i--
        return i >= 0 && text[i] in ",;:"
    }
}
