// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.BoundaryIndex
import com.dpsmpx.dpreader.model.SourceRange
import com.dpsmpx.dpreader.model.Word
import java.util.BitSet
import java.util.concurrent.CancellationException
import kotlin.collections.AbstractList

/**
 * Immutable random-access list: only source text and compact primitive offsets/flags
 * retained, not a Word object and string per token. This is not a disk-backed index.
 */
class WordIndex private constructor(
    private val source: String,
    private val offsets: IntArray,
    private val sentences: BitSet,
    private val paragraphs: BitSet,
    override val size: Int
) : AbstractList<Word>(), RandomAccess, BoundaryIndex {
    override fun nextEnd(from: Int, paragraphOnly: Boolean): Int {
        val paragraph = paragraphs.nextSetBit(from)
        if (paragraphOnly) return paragraph
        val sentence = sentences.nextSetBit(from)
        return if (sentence < 0 || paragraph in 0 until sentence) paragraph else sentence
    }

    override fun previousEnd(from: Int, paragraphOnly: Boolean): Int {
        val paragraph = paragraphs.previousSetBit(from)
        return if (paragraphOnly) paragraph else maxOf(paragraph, sentences.previousSetBit(from))
    }

    override fun get(index: Int): Word {
        if (index !in 0 until size) throw IndexOutOfBoundsException("Word index $index")
        val start = offsets[index * 2]
        val end = offsets[index * 2 + 1]
        return Word(source.substring(start, end), SourceRange(start, end), sentences[index], paragraphs[index])
    }
    companion object {
        const val MAX_WORDS = 2_000_000
        fun build(source: String, markdown: Boolean = false, maxWords: Int = MAX_WORDS): WordIndex {
            require(maxWords in 1..MAX_WORDS)
            var capacity = minOf(4096, maxWords)
            var offsets = IntArray(capacity * 2)
            val sentences = BitSet()
            val paragraphs = BitSet()
            var size = 0
            val scanner = Tokenizer.scanner(source, markdown)
            while (scanner.next()) {
                if (size and 1023 == 0 && Thread.currentThread().isInterrupted) throw CancellationException()
                require(size < maxWords) { "Word limit exceeded" }
                if (size == capacity) {
                    capacity = minOf(maxWords, capacity * 2)
                    offsets = offsets.copyOf(capacity * 2)
                }
                offsets[size * 2] = scanner.start
                offsets[size * 2 + 1] = scanner.end
                if (scanner.flags and 1 != 0) sentences.set(size)
                if (scanner.flags and 2 != 0) paragraphs.set(size)
                size++
            }
            return WordIndex(source, offsets, sentences, paragraphs, size)
        }
    }
}
