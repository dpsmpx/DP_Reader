// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.SourceRange
import com.dpsmpx.dpreader.model.Word

/**
 * Lazy Unicode lexical tokens, including combining marks and internal hyphens/apostrophes.
 * Preserve terminal punctuation. Full language-aware grapheme segmentation follows in 0.2.
 */
object Tokenizer {
    private val lexical = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*(?:['’\\-‐‑][\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*|[.,](?=\\p{N})\\p{N}+)*")
    private val sentence = Regex("[.!?…][»”’\")\\]}]*$")
    private val paragraph = Regex("\\r?\\n[\\p{Zs}\\t]*\\r?\\n")
    private val abbreviations = setOf("mr.", "mrs.", "ms.", "dr.", "prof.", "г.", "ул.", "рис.", "стр.", "им.", "см.", "т.", "д.", "п.")
    private val terminal = ",.;:!?…»”’\")]}%"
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
            val gap = text.substring(end, limit)
            yield(Word(value, SourceRange(current.range.first, end),
                sentence.containsMatchIn(value) && (next == null || value.lowercase(java.util.Locale.ROOT) !in abbreviations), paragraph.containsMatchIn(gap)))
            if (next == null) break
            current = next
        }
    }
}
