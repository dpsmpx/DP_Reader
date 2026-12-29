// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.rsvp

import com.dpsmpx.dpreader.model.*

/** Single-thread confined. Clock supplied by caller; no sleeps, threads or Android references. */
class Playback(private val words: List<Word>, initialWpm: Int = ReadingSpeed.DEFAULT) {
    enum class State { PAUSED, PLAYING, FINISHED }
    var state = if (words.isEmpty()) State.FINISHED else State.PAUSED
        private set
    var index = 0
        private set
    var wpm = ReadingSpeed.clamp(initialWpm)
        private set
    private var deadline = 0L
    private var remaining = ReadingSpeed.durationNanos(wpm)
    val size get() = words.size
    val frame: ReadingFrame? get() = words.getOrNull(index)?.let {
        ReadingFrame(it, ReadingCursor(index), ReadingSpeed.durationNanos(wpm))
    }
    fun play(now: Long) {
        if (state != State.PAUSED) return
        state = State.PLAYING
        deadline = now + remaining
    }
    fun pause(now: Long) {
        if (state != State.PLAYING) return
        remaining = (deadline - now).coerceIn(0L, ReadingSpeed.durationNanos(wpm))
        state = State.PAUSED
    }
    fun nextDelay(now: Long): Long? =
        if (state == State.PLAYING) (deadline - now).coerceAtLeast(0L) else null
    /** Advance at most one word. A late callback never skips unread words. */
    fun tick(now: Long): Boolean {
        if (state != State.PLAYING || now < deadline) return false
        if (index + 1 >= words.size) {
            state = State.FINISHED
            return true
        }
        index++
        remaining = ReadingSpeed.durationNanos(wpm)
        deadline = now + remaining
        return true
    }
    fun seek(target: Int, now: Long) {
        if (words.isEmpty()) return
        index = target.coerceIn(0, words.lastIndex)
        if (state == State.FINISHED) state = State.PAUSED
        remaining = ReadingSpeed.durationNanos(wpm)
        deadline = now + remaining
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
        val before = ReadingSpeed.durationNanos(wpm)
        val left = if (state == State.PLAYING) (deadline - now).coerceIn(0L, before) else remaining
        wpm = ReadingSpeed.clamp(value)
        remaining = (left.toDouble() / before * ReadingSpeed.durationNanos(wpm)).toLong()
        if (state == State.PLAYING) deadline = now + remaining
    }
}
