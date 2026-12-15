// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.SourceRange
import com.dpsmpx.dpreader.model.Word
import java.util.concurrent.CancellationException

/**
 * Forward-only lexical scanner. The compact index consumes primitive spans,
 * not temporary regex matches, Word objects or per-token substrings.
 */
object Tokenizer {
    private val abbreviations = setOf("mr.", "mrs.", "ms.", "dr.", "prof.", "г.", "ул.", "рис.", "стр.", "им.", "см.", "т.", "д.", "п.")
    private const val terminal = ",.;:!?…»”’\")]}%"
    private const val closing = "»”’\")]}"
    private fun number(cp: Int): Boolean = when (Character.getType(cp)) {
        Character.DECIMAL_DIGIT_NUMBER.toInt(), Character.LETTER_NUMBER.toInt(),
        Character.OTHER_NUMBER.toInt() -> true
        else -> false
    }
    private fun lexical(cp: Int) = Character.isLetter(cp) || number(cp)
    private fun joiner(c: Char) = c == '\'' || c == '’' || c == '-' || c == '‐' || c == '‑'
    private fun interrupt(offset: Int) {
        if ((offset and 4095) < 2 && Thread.currentThread().isInterrupted) throw CancellationException()
    }

    internal class Scanner(private val text: String) {
        var start = 0
            private set
        var end = 0
            private set
        var flags = 0
            private set
        private var position = 0
        private fun keycap(i: Int): Boolean {
            if (i >= text.length || text[i] !in "0123456789#*") return false
            var p = i + 1
            if (p < text.length && text[p] == '\uFE0F') p++
            return p < text.length && text[p] == '\u20E3'
        }
        private fun begins(i: Int): Boolean {
            val cp = text.codePointAt(i)
            return lexical(cp) || Graphemes.symbol(cp) || keycap(i)
        }
        private fun letters(i: Int, marks: Boolean): Int {
            var p = i
            while (p < text.length) {
                val cp = text.codePointAt(p)
                if (!(if (marks) lexical(cp) || Graphemes.mark(cp) else number(cp))) break
                interrupt(p)
                p += Character.charCount(cp)
            }
            return p
        }
        fun next(): Boolean {
            while (position < text.length && !begins(position)) {
                interrupt(position)
                position += Character.charCount(text.codePointAt(position))
            }
            if (position == text.length) return false
            start = position
            val cp = text.codePointAt(start)
            end = if (keycap(start) || Graphemes.symbol(cp) && !lexical(cp)) Graphemes.end(text, start)
            else {
                var p = letters(start, true)
                while (p + 1 < text.length) {
                    interrupt(p)
                    val after = text.codePointAt(p + 1)
                    if (joiner(text[p]) && lexical(after)) p = letters(p + 1, true)
                    else if ((text[p] == '.' || text[p] == ',') && number(after)) p = letters(p + 1, false)
                    else break
                }
                p
            }
            while (end < text.length && text[end] in terminal) { interrupt(end); end++ }
            position = end
            var newline = false
            var paragraph = false
            while (position < text.length && !begins(position)) {
                interrupt(position)
                val c = text.codePointAt(position)
                if (c == 10) {
                    if (newline) paragraph = true
                    newline = true
                } else if (c != 13 && c != 9 && Character.getType(c) != Character.SPACE_SEPARATOR.toInt()) newline = false
                position += Character.charCount(c)
            }
            var last = end
            while (last > start && text[last - 1] in closing) last--
            val punctuation = last > start && text[last - 1] in ".!?…"
            val shortAbbreviation = punctuation && position < text.length && last - start <= 8 &&
                (text.substring(start, last).lowercase(java.util.Locale.ROOT) in abbreviations ||
                    (last - start == 2 && text[start].isLetter() && text[last - 1] == '.'))
            flags = (if (punctuation && !shortAbbreviation) 1 else 0) or (if (paragraph) 2 else 0)
            return true
        }
    }
    internal fun scanner(source: String, markdown: Boolean) = Scanner(if (markdown) MarkdownProse.mask(source) else source)
    fun words(source: String, markdown: Boolean = false): Sequence<Word> = sequence {
        val scanner = scanner(source, markdown)
        while (scanner.next()) yield(Word(source.substring(scanner.start, scanner.end),
            SourceRange(scanner.start, scanner.end), scanner.flags and 1 != 0, scanner.flags and 2 != 0))
    }
}
