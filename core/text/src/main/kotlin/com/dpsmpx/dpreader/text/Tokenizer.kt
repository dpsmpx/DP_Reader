// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.SourceRange
import com.dpsmpx.dpreader.model.Word

/**
 * Lazy Unicode lexical tokens with source offsets, internal hyphens/apostrophes,
 * and standalone symbol/emoji graphemes. Preserve adjacent terminal punctuation.
 */
object Tokenizer {
    private val lexical = Regex("""(?:[0-9#*]\uFE0F?\u20E3|(?=\p{So})\X|[\p{L}\p{N}][\p{L}\p{N}\p{M}]*+(?:['’\-‐‑][\p{L}\p{N}][\p{L}\p{N}\p{M}]*+|[.,](?=\p{N})\p{N}++)*+)""")
    private val sentence = Regex("[.!?…][»”’\")\\]}]*$")
    private val paragraph = Regex("\\r?\\n[\\p{Zs}\\t]*\\r?\\n")
    private val abbreviations = setOf("mr.", "mrs.", "ms.", "dr.", "prof.", "г.", "ул.", "рис.", "стр.", "им.", "см.", "т.", "д.", "п.")
    private val terminal = ",.;:!?…»”’\")]}%"
    private fun isAbbreviation(value: String): Boolean {
        val normalized = value.trimEnd('»', '”', '’', '"', ')', ']', '}').lowercase(java.util.Locale.ROOT)
        return normalized in abbreviations || (normalized.length == 2 && normalized[0].isLetter() && normalized[1] == '.')
    }
    fun words(source: String, markdown: Boolean = false): Sequence<Word> = sequence {
        val text = if (markdown) MarkdownProse.mask(source) else source
        val matches = lexical.findAll(text).iterator()
        if (!matches.hasNext()) return@sequence
        var current = matches.next()
        while (true) {
            val next = if (matches.hasNext()) matches.next() else null
            var end = current.range.last + 1
            val limit = next?.range?.first ?: text.length
            while (end < limit && text[end] in terminal) end++
            val value = text.substring(current.range.first, end)
            val paragraphEnd = limit - end >= 2 && paragraph.toPattern().matcher(text).region(end, limit).find()
            yield(Word(value, SourceRange(current.range.first, end),
                sentence.containsMatchIn(value) && (next == null || !isAbbreviation(value)), paragraphEnd))
            if (next == null) break
            current = next
        }
    }
}
