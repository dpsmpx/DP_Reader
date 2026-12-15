// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.SourceRange
import com.dpsmpx.dpreader.model.Word
import java.util.concurrent.CancellationException
import kotlin.collections.AbstractList

/**
 * Immutable random-access list: only source text and compact primitive offsets/flags
 * retained, not a Word object and string per token. This is not a disk-backed index.
 */
class WordIndex private constructor(
    private val source: String,
    private val offsets: IntArray,
    private val flags: ByteArray,
    override val size: Int
) : AbstractList<Word>(), RandomAccess {
    override fun get(index: Int): Word {
        if (index !in 0 until size) throw IndexOutOfBoundsException("Word index $index")
        val start = offsets[index * 2]
        val end = offsets[index * 2 + 1]
        val flag = flags[index].toInt()
        return Word(source.substring(start, end), SourceRange(start, end), flag and 1 != 0, flag and 2 != 0)
    }
    companion object {
        const val MAX_WORDS = 2_000_000
        fun build(source: String, markdown: Boolean = false, maxWords: Int = MAX_WORDS): WordIndex {
            require(maxWords in 1..MAX_WORDS)
            var capacity = minOf(4096, maxWords)
            var offsets = IntArray(capacity * 2)
            var flags = ByteArray(capacity)
            var size = 0
            for (word in Tokenizer.words(source, markdown)) {
                if (size and 1023 == 0 && Thread.currentThread().isInterrupted) throw CancellationException()
                require(size < maxWords) { "Word limit exceeded" }
                if (size == capacity) {
                    capacity = minOf(maxWords, capacity * 2)
                    offsets = offsets.copyOf(capacity * 2)
                    flags = flags.copyOf(capacity)
                }
                offsets[size * 2] = word.source.start
                offsets[size * 2 + 1] = word.source.endExclusive
                flags[size] = ((if (word.sentenceEnd) 1 else 0) or (if (word.paragraphEnd) 2 else 0)).toByte()
                size++
            }
            return WordIndex(source, offsets, flags, size)
        }
    }
}
