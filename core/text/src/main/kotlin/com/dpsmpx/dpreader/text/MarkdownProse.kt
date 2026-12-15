// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

/**
 * Initial offset-preserving Markdown subset: fenced code, headings, lists,
 * emphasis markers and inline link destinations. Not a complete CommonMark parser.
 * Source text is never modified; masked positions are whitespace.
 */
object MarkdownProse {
    private val fence = Regex("^ {0,3}(\x60{3,}|~{3,})(.*)$")
    private val heading = Regex("^ {0,3}#{1,6}(?=\\s)")
    private val listMarker = Regex("^\\s*(?:[-+*]|\\d+[.)])(?=\\s)")
    private val link = Regex("!?\\[([^\\]\\n]+)]\\(([^)\\n]*)\\)")
    private val emphasis = Regex("(\\*{1,3}|_{1,3})(?=\\S)(.+?)(?<=\\S)\\1")
    fun mask(source: String): String {
        val chars = source.toCharArray()
        fun clear(start: Int, end: Int) {
            for (i in start until end) if (chars[i] != '\n' && chars[i] != '\r') chars[i] = ' '
        }
        var active: Pair<Char, Int>? = null
        var start = 0
        while (start < source.length) {
            val end = source.indexOf('\n', start).let { if (it < 0) source.length else it }
            val line = source.substring(start, end).removeSuffix("\r")
            val marker = fence.matchEntire(line)
            val open = active
            if (open != null) {
                clear(start, end)
                if (marker != null && marker.groupValues[1].first() == open.first &&
                    marker.groupValues[1].length >= open.second && marker.groupValues[2].isBlank()) active = null
            } else if (marker != null) {
                active = marker.groupValues[1].let { it.first() to it.length }
                clear(start, end)
            } else {
                heading.find(line)?.let { clear(start + it.range.first, start + it.range.last + 1) }
                listMarker.find(line)?.let { clear(start + it.range.first, start + it.range.last + 1) }
                for (m in link.findAll(line)) {
                    val label = m.groups[1] ?: continue
                    clear(start + m.range.first, start + label.range.first)
                    clear(start + label.range.last + 1, start + m.range.last + 1)
                }
                for (m in emphasis.findAll(line)) {
                    val content = m.groups[2] ?: continue
                    clear(start + m.range.first, start + content.range.first)
                    clear(start + content.range.last + 1, start + m.range.last + 1)
                }
            }
            start = end + 1
        }
        return chars.concatToString()
    }
}
