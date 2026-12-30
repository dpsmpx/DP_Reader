// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.model

/** Offsets in UTF-16 code units of the original document. */
data class SourceRange(val start: Int, val endExclusive: Int) {
    init { require(start >= 0 && endExclusive >= start) }
}
data class Word(val text: String, val source: SourceRange, val sentenceEnd: Boolean = false, val paragraphEnd: Boolean = false) {
    init { require(text.isNotBlank()) }
}
data class ReadingCursor(val wordIndex: Int) { init { require(wordIndex >= 0) } }
/** The cursor and word always identify the first source word, including in a group. */
data class ReadingFrame(
    val word: Word,
    val cursor: ReadingCursor,
    val durationNanos: Long,
    val wordCount: Int = 1,
    val displayText: String = word.text,
    val characterOffset: Int = 0,
    val characterDivisor: Int = 1,
    val focus: SourceRange? = null
)

object ReadingSpeed {
    const val MIN = 30
    const val MAX = 2000
    const val DEFAULT = 150
    const val DEFAULT_STEP = 5
    fun clamp(wpm: Int) = wpm.coerceIn(MIN, MAX)
    fun durationNanos(wpm: Int): Long = 60_000_000_000L / clamp(wpm)
}

/** Inclusive search for the word ending a unit. Returns -1 if there is no such word. */
interface BoundaryIndex {
    fun nextEnd(from: Int, paragraphOnly: Boolean): Int
    fun previousEnd(from: Int, paragraphOnly: Boolean): Int
}
