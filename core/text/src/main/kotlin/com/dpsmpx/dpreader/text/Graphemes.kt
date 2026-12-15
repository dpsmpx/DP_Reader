// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.SourceRange

/**
 * Portable grapheme boundary subset for RU/EN and emoji. Avoid Android API26's
 * older regex grapheme tables for modifiers, regional pairs and ZWJ emoji.
 * Offsets are UTF-16. Not a complete Unicode GraphemeBreakTest implementation.
 */
object Graphemes {
    internal fun mark(cp: Int): Boolean = when (Character.getType(cp)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }
    private fun regional(cp: Int) = cp in 0x1F1E6..0x1F1FF
    private fun extend(cp: Int) = mark(cp) || cp in 0x1F3FB..0x1F3FF ||
        cp in 0xFE00..0xFE0F || cp in 0xE0100..0xE01EF || cp in 0xE0020..0xE007F || cp == 0x200C
    internal fun symbol(cp: Int) = Character.getType(cp) == Character.OTHER_SYMBOL.toInt() ||
        cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF
    private fun control(cp: Int) = cp == 0x0D || cp == 0x0A ||
        Character.getType(cp) == Character.CONTROL.toInt()
    private fun hangul(cp: Int): Int = when {
        cp in 0x1100..0x115F || cp in 0xA960..0xA97C -> 1 // L
        cp in 0x1160..0x11A7 || cp in 0xD7B0..0xD7C6 -> 2 // V
        cp in 0x11A8..0x11FF || cp in 0xD7CB..0xD7FB -> 3 // T
        cp in 0xAC00..0xD7A3 -> if ((cp - 0xAC00) % 28 == 0) 4 else 5 // LV/LVT
        else -> 0
    }

    /** End of the cluster starting at a code-point boundary. */
    internal fun end(text: String, start: Int): Int {
        var previous = text.codePointAt(start)
        var i = start + Character.charCount(previous)
        if (previous == 0x0D && i < text.length && text[i] == '\n') return i + 1
        if (control(previous)) return i
        var emoji = symbol(previous)
        var ri = if (regional(previous)) 1 else 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val a = hangul(previous)
            val b = hangul(cp)
            val joinHangul = (a == 1 && (b == 1 || b == 2 || b == 4 || b == 5)) ||
                ((a == 2 || a == 4) && (b == 2 || b == 3)) || ((a == 3 || a == 5) && b == 3)
            val join = !control(cp) && (extend(cp) || cp == 0x200D ||
                (previous == 0x200D && emoji && symbol(cp)) || (regional(cp) && ri == 1) || joinHangul)
            if (!join) break
            if (regional(cp)) ri++ else if (!extend(cp)) ri = 0
            if (!extend(cp) && cp != 0x200D) emoji = symbol(cp)
            previous = cp
            i += Character.charCount(cp)
            if ((i and 4095) < 2 && Thread.currentThread().isInterrupted)
                throw java.util.concurrent.CancellationException()
        }
        return i
    }
    fun ranges(text: String): Sequence<SourceRange> = sequence {
        var start = 0
        while (start < text.length) {
            val end = end(text, start)
            yield(SourceRange(start, end))
            start = end
        }
    }
}
