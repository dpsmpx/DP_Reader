// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Intent
import android.net.Uri

/** Extract only data. Never follow nested intents or coerce a URI to text. */
internal sealed class SharedInput {
    data class Text(val body: String, val markdown: Boolean) : SharedInput()
    data class File(val uri: Uri, val mime: String) : SharedInput()
    object Invalid : SharedInput()

    companion object {
        @Suppress("DEPRECATION")
        fun parse(intent: Intent): SharedInput = try {
            require(intent.action == Intent.ACTION_SEND)
            val mime = requireNotNull(intent.type).substringBefore(';').trim().lowercase(java.util.Locale.ROOT)
            val clip = intent.clipData
            require(clip == null || clip.itemCount == 1)
            val item = clip?.getItemAt(0)
            val stream = if (intent.hasExtra(Intent.EXTRA_STREAM))
                requireNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)) else null
            val uri = stream ?: item?.uri ?: intent.data
            if (uri != null) {
                require(uri.scheme == "content" && !uri.authority.isNullOrBlank())
                require(item?.uri == null || item.uri == uri)
                require(mime == "application/octet-stream" || ImportFormat.isText(mime))
                File(uri, mime)
            } else {
                val body = (intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: item?.text)?.toString().orEmpty()
                require(body.isNotBlank() && '\u0000' !in body)
                Text(body, ImportFormat.isMarkdown("", mime))
            }
        } catch (_: RuntimeException) {
            Invalid
        }

    }
}
