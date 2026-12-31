// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.*

/** Single-thread confined. Clock supplied by caller; no sleeps, threads or Android references. */
class Playback(
    private val words: List<Word>,
    initialWpm: Int = ReadingSpeed.DEFAULT,
    presentation: Presentation = Presentation()
) {
    enum class State { PAUSED, PLAYING, FINISHED }
    var state = if (words.isEmpty()) State.FINISHED else State.PAUSED
        private set
    var index = 0
        private set
    var wpm = ReadingSpeed.clamp(initialWpm)
        private set
    var presentation = presentation
        private set
    var frame = presentation.frame(words, index, wpm)
        private set
    val size get() = words.size
    private var deadline = 0L
    private var remaining = frame?.durationNanos ?: 0L
    private var startedAt = 0L
    private var frameElapsed = 0L
    private var restoredMidWord = false
    private var partialWordNanos = 0L
    private var completedNanos = 0L
    private var completedWords = 0

    /** Average over completed frames in the current uninterrupted range. Excludes paused time. */
    val measuredWpm: Int? get() = if (completedNanos == 0L) null else
        (completedWords * 60_000_000_000.0 / completedNanos + 0.5).toInt()

    fun play(now: Long) {
        if (state != State.PAUSED) return
        state = State.PLAYING
        startedAt = now
        deadline = now + remaining
    }

    fun pause(now: Long) {
        if (state != State.PLAYING) return
        frameElapsed += (now - startedAt).coerceAtLeast(0)
        remaining = (deadline - now).coerceIn(0L, frame!!.durationNanos)
        state = State.PAUSED
    }

    fun nextDelay(now: Long): Long? =
        if (state == State.PLAYING) (deadline - now).coerceAtLeast(0L) else null

    /** A late callback completes exactly one frame. No frame is skipped to catch up. */
    fun tick(now: Long): Boolean {
        if (state != State.PLAYING || now < deadline) return false
        val current = frame!!
        val count = current.wordCount
        partialWordNanos += frameElapsed + (now - startedAt).coerceAtLeast(0)
        val nextOffset = current.characterOffset + current.displayText.length
        if (presentation.mode == ReadingMode.CHARACTER && nextOffset < current.word.text.length) {
            startCharacter(current, nextOffset, now)
            return true
        }
        if (!restoredMidWord) {
            completedWords += count
            completedNanos += partialWordNanos
        }
        restoredMidWord = false
        partialWordNanos = 0L
        if (index + count >= size) {
            state = State.FINISHED
        } else {
            startFrame(index + count, now)
        }
        return true
    }

    private fun startFrame(target: Int, now: Long) {
        index = target
        frame = presentation.frame(words, index, wpm)
        resetInterval(now)
    }

    private fun startCharacter(current: ReadingFrame, offset: Int, now: Long) {
        frame = presentation.character(current.word, current.cursor, ReadingSpeed.durationNanos(wpm),
            offset, current.characterDivisor)
        resetInterval(now)
    }

    private fun resetInterval(now: Long) {
        remaining = frame!!.durationNanos
        frameElapsed = 0L
        startedAt = now
        deadline = now + remaining
    }

    fun seek(target: Int, now: Long) {
        if (words.isEmpty()) return
        if (state == State.FINISHED) state = State.PAUSED
        partialWordNanos = 0L
        restoredMidWord = false
        completedWords = 0
        completedNanos = 0L
        startFrame(target.coerceIn(0, words.lastIndex), now)
    }

    fun restore(target: Int, offset: Int, now: Long) {
        seek(target, now)
        val current = frame ?: return
        if (presentation.mode != ReadingMode.CHARACTER || offset !in 1 until current.word.text.length) return
        val text = current.word.text
        var position = 0
        while (position < offset) position = com.dpsmpx.dpreader.text.Graphemes.end(text, position)
        if (position == offset) {
            restoredMidWord = true
            startCharacter(current, offset, now)
        }
    }

    /** Re-present the current source position with a fresh interval and measurement. */
    fun present(value: Presentation, now: Long) {
        if (presentation == value) return
        presentation = value
        seek(index, now)
    }

    /** A short label for a saved word, without changing the current frame. */
    fun excerpt(start: Int): String {
        require(start in words.indices)
        return (start until minOf(start + 5, size)).joinToString(" ") { i ->
            words[i].text.let { if (it.length <= 48) it else "…" }
        }
    }

    /** A bounded preview of the accepted text, never the editable draft. */
    fun context(): String {
        val current = frame ?: return ""
        val after = index + current.wordCount
        fun preview(i: Int) = words[i].text.let { if (it.length <= 48) it else "…" }
        return buildList {
            for (i in maxOf(0, index - 3) until index) add(preview(i))
            val shown = if (presentation.mode == ReadingMode.CHARACTER) current.word.text else current.displayText
            add("[" + shown.let { if (it.length <= 48) it else "…" } + "]")
            for (i in after until minOf(words.size, after + 3)) add(preview(i))
        }.joinToString(" ")
    }

    enum class Boundary { SENTENCE, PARAGRAPH }
    /** Previous/next unit start; at end, stop at the last available word. */
    fun seekBoundary(boundary: Boundary, forward: Boolean, now: Long) {
        if (words.isEmpty()) return
        val indexed = words as? BoundaryIndex
        val paragraphOnly = boundary == Boundary.PARAGRAPH
        fun end(i: Int) = words[i].let { it.paragraphEnd || (!paragraphOnly && it.sentenceEnd) }
        fun unitStart(at: Int): Int {
            if (at == 0) return 0
            if (indexed != null) return indexed.previousEnd(at - 1, paragraphOnly) + 1
            var start = at
            while (start > 0 && !end(start - 1)) start--
            return start
        }
        val target = if (forward) {
            val last = indexed?.nextEnd(index, paragraphOnly)
                ?: (index..words.lastIndex).firstOrNull { end(it) } ?: -1
            if (last < 0) words.lastIndex else (last + 1).coerceAtMost(words.lastIndex)
        } else {
            val start = unitStart(index)
            if (start == index && index > 0) unitStart(index - 1) else start
        }
        seek(target, now)
    }
    fun speed(value: Int, now: Long) {
        val rate = ReadingSpeed.clamp(value)
        if (rate == wpm) return
        wpm = rate
        val current = frame ?: return
        val before = current.durationNanos
        val left = if (state == State.PLAYING) (deadline - now).coerceIn(0L, before) else remaining
        frame = if (presentation.mode == ReadingMode.CHARACTER) {
            presentation.character(current.word, current.cursor, ReadingSpeed.durationNanos(wpm),
                current.characterOffset, current.characterDivisor)
        } else presentation.frame(words, index, wpm)
        remaining = (left.toDouble() / before * frame!!.durationNanos).toLong()
        if (state == State.PLAYING) deadline = now + remaining
    }
}
