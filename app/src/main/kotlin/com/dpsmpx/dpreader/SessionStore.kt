// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Context
import android.util.AtomicFile
import com.dpsmpx.dpreader.text.TextInput
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/** One private last-read document, not a library or backup. No user text in preferences. */
class SessionStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "last-reader-v1"))
    data class Document(val text: String, val markdown: Boolean, val key: String)
    companion object {
        private val lock = Any()
        fun key(bytes: ByteArray, markdown: Boolean): String {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(if (markdown) 1.toByte() else 0.toByte())
            return md.digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        }
    }
    fun write(text: String, markdown: Boolean): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= TextInput.MAX_BYTES)
        val key = key(bytes, markdown)
        synchronized(lock) {
            if (Thread.currentThread().isInterrupted) throw CancellationException()
            val out = file.startWrite()
            try {
                out.write(if (markdown) 1 else 0)
                out.write(bytes)
                if (Thread.currentThread().isInterrupted) throw CancellationException()
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        }
        return key
    }
    fun read(): Document? = synchronized(lock) {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return@synchronized null
        file.openRead().use {
            val mode = it.read()
            if (mode !in 0..1) throw IOException("Unknown document format")
            val text = TextInput.readUtf8(it)
            Document(text, mode == 1, key(text.toByteArray(Charsets.UTF_8), mode == 1))
        }
    }
}
