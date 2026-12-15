// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import com.dpsmpx.dpreader.model.SourceRange

/** Extended grapheme clusters, using the platform regex Unicode data.
 * Offsets are UTF-16; segmentation of newer Unicode sequences depends on the runtime.
 */
object Graphemes {
    private val cluster = Regex("\\X")

    fun ranges(text: String): Sequence<SourceRange> = cluster.findAll(text).map {
        SourceRange(it.range.first, it.range.last + 1)
    }
}
