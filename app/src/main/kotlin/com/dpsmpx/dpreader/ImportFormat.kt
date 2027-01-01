// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

internal object ImportFormat {
    class Unsupported : IllegalArgumentException("Only TXT/Markdown are supported")
    private val markdown = setOf("text/markdown", "text/x-markdown")
    fun isText(mime: String) = mime == "text/plain" || mime in markdown
    fun isMarkdown(name: String, rawMime: String?): Boolean {
        val mime = rawMime?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)
        val plain = name.endsWith(".txt", true)
        val md = name.endsWith(".md", true) || name.endsWith(".markdown", true)
        if (mime != null && mime !in markdown && mime !in setOf("text/plain", "application/octet-stream"))
            throw Unsupported()
        if (md) return true
        if (plain) return false
        // Some providers report text/plain for HTML, source code and other formats.
        if (name.lastIndexOf('.') > 0) throw Unsupported()
        if (mime in markdown) return true
        if (mime == "text/plain") return false
        throw Unsupported()
    }
}
